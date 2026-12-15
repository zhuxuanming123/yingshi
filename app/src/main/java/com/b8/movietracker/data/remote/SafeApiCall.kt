package com.b8.movietracker.data.remote

import com.b8.movietracker.core.ui.AppEvents
import com.google.gson.JsonSyntaxException
import retrofit2.HttpException
import java.io.IOException

/**
 * 网络层统一异常（任务2：统一异常捕获）。
 * 所有网络错误都会被 safeApiCall 转成 ApiException，携带友好中文提示。
 *
 * @param code HTTP 状态码（如 404、401），非 HTTP 错误时为 null
 */
class ApiException(message: String, val code: Int? = null) : Exception(message)

/**
 * 网络请求安全包装器（任务2 + 约束3：协程处理、不阻塞主线程）。
 *
 * 作用：统一捕获四类异常，转成用户能看懂的 ApiException：
 *   1. HttpException    —— HTTP 层错误（404 资源不存在、401 API Key 无效、429 限流、5xx 服务器错误）
 *   2. IOException      —— 网络层错误（无连接、超时、DNS 解析失败）
 *   3. JsonSyntaxException —— 服务端返回了非法 JSON（数据异常兜底）
 *   4. 其它异常          —— 反序列化失败等意外情况
 *
 * 限流（429）与服务端错误（5xx）额外通过 [AppEvents] 发一条全局吐司：
 * 这类错误往往是"整个 App 都受影响"的临时故障，只弹一次比每个页面各弹一次更克制。
 */
suspend fun <T> safeApiCall(block: suspend () -> T): T {
    return try {
        block()
    } catch (e: HttpException) {
        val message = handleHttpError(e)
        if (e.code() == 429 || e.code() in 500..599) {
            AppEvents.toast(message)
        }
        throw ApiException(message, e.code())
    } catch (e: IOException) {
        throw ApiException("网络连接失败，请检查网络后重试")
    } catch (e: JsonSyntaxException) {
        throw ApiException("数据解析失败，请稍后重试")
    } catch (e: Exception) {
        throw ApiException(e.message ?: "请求失败，请稍后重试")
    }
}

/** 把 HTTP 状态码翻译成友好提示（任务2：token 错误、404 等） */
private fun handleHttpError(e: HttpException): String {
    return when (e.code()) {
        401 -> "API Key 无效或已过期，请检查 local.properties 配置"
        403 -> "无权访问该资源"
        404 -> "请求的资源不存在"
        429 -> "请求过于频繁，请稍后重试"
        in 500..599 -> "服务器开小差了，请稍后重试"
        else -> "请求失败（HTTP ${e.code()}）"
    }
}