package vex.sonance.app.utils

import timber.log.Timber

/** Optional hook for forwarding caught exceptions to external crash reporting. */
var exceptionReporter: ((Throwable) -> Unit)? = null

/** Logs [throwable] with Timber and forwards it to [exceptionReporter] when configured. */
fun reportException(throwable: Throwable) {
  Timber.e(throwable)
  exceptionReporter?.invoke(throwable)
}
