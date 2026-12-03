package com.sonara.music.alarm

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.TimeZone

@Serializable
data class MusicAlarm(
    val id: String,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Set<Int> = emptySet(), // Calendar.SUNDAY..Calendar.SATURDAY; empty = one-shot
    val playlistId: String,
    val playlistName: String,
    val enabled: Boolean = true,
    val shuffle: Boolean = false
)

object MusicAlarmCalculator {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeList(alarms: List<MusicAlarm>): String = json.encodeToString(alarms)

    fun decodeList(raw: String): List<MusicAlarm> = runCatching {
        json.decodeFromString<List<MusicAlarm>>(raw)
    }.getOrDefault(emptyList())

    fun computeNextTriggerMillis(
        alarm: MusicAlarm,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (alarm.daysOfWeek.isEmpty()) {
            if (candidate.timeInMillis <= nowMillis) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        for (offset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = check.get(Calendar.DAY_OF_WEEK)
            if (dow in alarm.daysOfWeek && check.timeInMillis > nowMillis) {
                return check.timeInMillis
            }
        }
        candidate.add(Calendar.DAY_OF_YEAR, 1)
        return candidate.timeInMillis
    }
}
