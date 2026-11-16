package com.sincronia.app.core.network

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {
    /** Sprint 2: one HTTP client and token per account. */
    @Binds abstract fun apis(impl: PerAccountApis): GoogleApiProvider
}
