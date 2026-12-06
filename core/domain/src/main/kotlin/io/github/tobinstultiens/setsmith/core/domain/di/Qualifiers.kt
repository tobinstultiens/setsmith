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

/**
 * A scope that lives as long as the process, for short work that must outlast the screen that started it (EFF-04: the
 * rest timer held for planned drops starts when the screen is left).
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
