package com.hifzpath.speech.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Hilt module for speech recognition.
 * QuranSpeechRecognizer is @Singleton with @Inject constructor,
 * so it's automatically provided. This module exists for future
 * bindings (e.g., test doubles).
 */
@Module
@InstallIn(SingletonComponent::class)
object SpeechModule
