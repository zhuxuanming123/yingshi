package com.b8.movietracker.core.error

/**
 * 把异常翻译成用户能看懂的一句话（边界场景：断网/接口异常提示统一）。
 *
 * 优先判断是否离线：离线时不存在"服务器开小差"这种误导性文案。
 */
fun Throwable.userMessage(isOnline: Boolean = true): String {
    if (!isOnline) return "网络未连接，请检查网络后重试"
    return message?.takeIf { it.isNotBlank() } ?: "加载失败，请稍后重试"
}