package com.b8.movietracker.data.remote

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 轻量重试拦截器：对幂等的 GET 请求在出现 IO 异常时重试。
 *
 * 为什么需要它：移动网络下 SSL 握手被中间设备中断、DNS 抖动这类瞬时错误很常见，
 * 用户看到的就是「加载失败」整页错误，再点一次「重试」往往就好了。
 * 与其让用户手动重试，不如在传输层自动补一两次。
 *
 * 只对 GET 重试：POST/PATCH 不保证幂等，重放可能造成重复写入。
 * 不重试 HTTP 错误码：4xx/5xx 是服务端明确答复，重试无意义。
 */
class RetryInterceptor(
    private val maxRetries: Int = 2,
    private val baseDelayMillis: Long = 300L,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" || maxRetries <= 0) {
            return chain.proceed(request)
        }

        var attempt = 0
        while (true) {
            try {
                return chain.proceed(request)
            } catch (error: IOException) {
                // 已经重试到上限，或者调用方主动取消了这次请求：直接抛出，不要吞掉。
                if (attempt >= maxRetries || chain.call().isCanceled()) throw error
                attempt++
                // 线性退避：300ms、600ms。量级足够小，不会让用户明显感到卡顿。
                Thread.sleep(baseDelayMillis * attempt)
            }
        }
    }
}