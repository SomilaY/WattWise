package com.wattwise.di

import com.wattwise.domain.engine.AlertEvaluator
import com.wattwise.domain.engine.EnergyEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    // The chef. One instance for the whole app is enough, since it holds no state.
    @Provides @Singleton
    fun provideEnergyEngine(): EnergyEngine = EnergyEngine()

    // The decision-maker for alerts. Stateless, so one instance is enough.
    @Provides @Singleton
    fun provideAlertEvaluator(): AlertEvaluator = AlertEvaluator()

    // The wall clock. Injecting it (instead of calling Instant.now() everywhere)
    // lets tests swap in a fake clock later.
    @Provides @Singleton
    fun provideClock(): Clock = Clock.systemUTC()
}