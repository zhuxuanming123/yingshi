package com.b8.movietracker.core.error

/**
 * 本地数据（Room / DataStore）异常。
 *
 * 与网络层 [com.b8.movietracker.data.remote.ApiException] 区分开，
 * 便于 UI 层给出「本地数据」而不是「网络」的提示。
 */
class LocalDataException(message: String, cause: Throwable? = null) : Exception(message, cause)