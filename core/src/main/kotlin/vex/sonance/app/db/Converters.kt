package vex.sonance.app.db

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Room type converters for persisting UTC [LocalDateTime] timestamps as epoch milliseconds. */
class Converters {
  @TypeConverter
  fun fromTimestamp(value: Long?): LocalDateTime? = value?.let {
    LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneOffset.UTC)
  }

  @TypeConverter
  fun dateToTimestamp(date: LocalDateTime?): Long? =
    date?.atZone(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
}
