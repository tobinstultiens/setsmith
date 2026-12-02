package io.github.tobinstultiens.setsmith.core.domain.di

import javax.inject.Qualifier

/** Dispatcher for blocking work such as database and file access. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class IoDispatcher

/** Dispatcher for CPU-bound work. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class DefaultDispatcher
