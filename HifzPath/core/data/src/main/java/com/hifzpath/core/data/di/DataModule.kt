package com.hifzpath.core.data.di

import com.hifzpath.core.data.repository.LeaderboardRepository
import com.hifzpath.core.data.repository.MushafRepository
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.data.repository.impl.LeaderboardRepositoryImpl
import com.hifzpath.core.data.repository.impl.MushafRepositoryImpl
import com.hifzpath.core.data.repository.impl.ProgressRepositoryImpl
import com.hifzpath.core.data.repository.impl.QuranRepositoryImpl
import com.hifzpath.core.data.repository.impl.UserRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindQuranRepository(impl: QuranRepositoryImpl): QuranRepository

    @Binds
    @Singleton
    abstract fun bindProgressRepository(impl: ProgressRepositoryImpl): ProgressRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: UserRepositoryImpl): UserRepository

    @Binds
    @Singleton
    abstract fun bindLeaderboardRepository(impl: LeaderboardRepositoryImpl): LeaderboardRepository

    @Binds
    @Singleton
    abstract fun bindMushafRepository(impl: MushafRepositoryImpl): MushafRepository
}
