package vex.sonance.app.extensions

inline fun <T> tryOrNull(block: () -> T): T? =
  try {
    block()
  } catch (_: Exception) {
    null
  }
