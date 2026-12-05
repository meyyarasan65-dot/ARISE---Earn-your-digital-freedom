package com.arise.app.di

import com.arise.app.core.time.MonotonicClock
import com.arise.app.core.time.SystemMonotonicClock
import com.arise.app.domain.blocker.ForegroundAppDetector
import com.arise.app.service.detector.UsageStatsForegroundAppDetector
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BlockerModule {

    @Binds
    @Singleton
    abstract fun bindMonotonicClock(impl: SystemMonotonicClock): MonotonicClock

    @Binds
    @Singleton
    abstract fun bindForegroundAppDetector(
        impl: UsageStatsForegroundAppDetector
    ): ForegroundAppDetector
}
