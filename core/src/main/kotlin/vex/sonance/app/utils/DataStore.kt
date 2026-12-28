package vex.sonance.app.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import kotlin.properties.ReadOnlyProperty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import vex.sonance.app.extensions.toEnum

/** Application-wide Jetpack Preferences DataStore instance. */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

operator fun <T> DataStore<Preferences>.get(key: Preferences.Key<T>): T? =
  runBlocking(Dispatchers.IO) { readPreferenceOrNull(key) }

fun <T> DataStore<Preferences>.get(
  key: Preferences.Key<T>,
  defaultValue: T,
): T = get(key) ?: defaultValue

fun <T> preference(
  context: Context,
  key: Preferences.Key<T>,
  defaultValue: T,
): ReadOnlyProperty<Any?, T> = ReadOnlyProperty { _, _ -> context.dataStore[key] ?: defaultValue }

inline fun <reified T : Enum<T>> enumPreference(
  context: Context,
  key: Preferences.Key<String>,
  defaultValue: T,
): ReadOnlyProperty<Any?, T> = ReadOnlyProperty { _, _ ->
  context.dataStore[key].toEnum(defaultValue)
}

private suspend fun <T> DataStore<Preferences>.readPreferenceOrNull(key: Preferences.Key<T>): T? =
  try {
    data.first()[key]
  } catch (_: Exception) {
    null
  }
