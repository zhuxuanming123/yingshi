package com.b8.movietracker.core.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 全局一次性提示总线（边界场景：限流/服务端错误统一吐司）。
 *
 * 为什么不让数据层直接 Toast：
 *   - 数据层拿不到 Activity/Context，硬塞会引入泄漏风险；
 *   - 同一条错误可能被多个页面同时订阅，统一入口可避免重复提示。
 *
 * 用法：数据层 `AppEvents.toast("...")`，根界面（AppNavHost）统一 collect 并 Toast。
 * tryEmit + extraBufferCapacity=8：UI 未 attach 时不丢消息、也不阻塞调用方。
 */
object AppEvents {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun toast(message: String) {
        if (message.isNotBlank()) _messages.tryEmit(message)
    }
}