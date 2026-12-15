package com.b8.movietracker.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局网络状态监听（边界场景：无网络 / 网络恢复）。
 *
 * 用 [ConnectivityManager.NetworkCallback] 而不是轮询：
 *   - 网络切换（飞行模式开关、Wi-Fi 断开）会立即回调；
 *   - 单例挂在应用级，各 ViewModel 共享同一份状态，避免重复注册。
 *
 * 注意：只判断 NET_CAPABILITY_INTERNET，不强制要求 VALIDATED ——
 * 模拟器/代理环境下 VALIDATED 探测可能失败，但请求实际能通，
 * 强制 VALIDATED 会把"能上网"误判成"断网"。
 */
@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val connectivityManager =
        context.getSystemService(ConnectivityManager::class.java)

    private val _isOnline = MutableStateFlow(checkOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    /** 网络可用性变化流：true 恢复、false 断开，已去重 */
    val onlineChanges: Flow<Boolean> = callbackFlow {
        _isOnline.value = checkOnline()
        trySend(_isOnline.value)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = true
                trySend(true)
            }

            override fun onLost(network: Network) {
                // 可能还有别的网络（例如 Wi-Fi 断开但蜂窝仍在），需要重新计算
                val online = checkOnline()
                _isOnline.value = online
                trySend(online)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                val online = networkCapabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_INTERNET,
                )
                _isOnline.value = online
                trySend(online)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { connectivityManager.registerNetworkCallback(request, callback) }

        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private fun checkOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}