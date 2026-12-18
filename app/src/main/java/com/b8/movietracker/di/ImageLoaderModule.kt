package com.b8.movietracker.di

import android.content.Context
import coil.ImageLoader
import com.b8.movietracker.B8Application
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Coil 依赖注入。
 *
 * 直接把 [B8Application] 里的那一个 ImageLoader 暴露给 Hilt，
 * 而不是再 new 一个：海报取色、列表加载、分享卡片都走同一份内存/磁盘缓存，
 * 既不会重复占内存，也不会出现两个缓存目录互相淘汰。
 */
@Module
@InstallIn(SingletonComponent::class)
object ImageLoaderModule {

    @Provides
    @Singleton
    fun provideImageLoader(@ApplicationContext context: Context): ImageLoader =
        (context as B8Application).imageLoader
}