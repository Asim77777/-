package com.avshishi.app.ui

import com.avshishi.core.prompt.PromptBuilder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Format {
    private val dm = DateTimeFormatter.ofPattern("dd/MM")
    private val hm = DateTimeFormatter.ofPattern("HH:mm")
    private val full = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    fun due(dt: LocalDateTime?): String {
        dt ?: return "ללא מועד"
        val today = LocalDate.now()
        val day = when (dt.toLocalDate()) {
            today -> "היום"
            today.plusDays(1) -> "מחר"
            else -> "${PromptBuilder.hebrewWeekday(dt.dayOfWeek)}, ${dt.format(dm)}"
        }
        return "$day ${dt.format(hm)}"
    }

    fun due(millis: Long?): String = due(millis?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) })

    fun stamp(millis: Long): String = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).format(full)

    fun bytes(b: Long): String = when {
        b >= 1L shl 30 -> "%.2f GB".format(b / (1L shl 30).toDouble())
        b >= 1L shl 20 -> "%.0f MB".format(b / (1L shl 20).toDouble())
        else -> "$b B"
    }
}
