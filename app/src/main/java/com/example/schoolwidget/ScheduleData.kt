package com.example.schoolwidget

import android.content.Context
import android.graphics.Color
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class LessonItem(
    val subject: String,
    val startTime: String, // формат "08:30"
    val endTime: String,   // формат "09:15"
    val customHint: String = ""
)

data class AppSettings(
    val perSubjectColor: Boolean = true,
    val baseThemeHex: String = "#FF8A00", // Оранжевый по умолчанию
    val schedule: Map<Int, List<LessonItem>> = defaultSchedule()
)

object ScheduleStorage {
    private const val PREFS_NAME = "school_widget_prefs"
    private const val KEY_SETTINGS = "app_settings_json"
    private val gson = Gson()

    fun save(context: Context, settings: AppSettings) {
        val json = gson.toJson(settings)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SETTINGS, json)
            .apply()
    }

    fun load(context: Context): AppSettings {
        val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SETTINGS, null) ?: return AppSettings()
        return try {
            val type = object : TypeToken<AppSettings>() {}.type
            gson.fromJson(json, type) ?: AppSettings()
        } catch (e: Exception) {
            AppSettings()
        }
    }

    fun getColorForSubject(subject: String, settings: AppSettings): Int {
        if (!settings.perSubjectColor) {
            return try {
                Color.parseColor(settings.baseThemeHex)
            } catch (e: Exception) {
                Color.parseColor("#FF8A00")
            }
        }
        val s = subject.lowercase()
        val hex = when {
            "алгебр" in s || "матем" in s || "геометр" in s -> "#FF8A00" // Оранжевый
            "физик" in s -> "#38BDF8"                                   // Голубой
            "информат" in s -> "#4ADE80"                                // Зелёный
            "истор" in s || "общест" in s -> "#FACC15"                  // Жёлтый
            "русск" in s || "литерат" in s -> "#C084FC"                 // Сиреневый
            "англ" in s || "иностр" in s -> "#F472B6"                   // Розовый
            "хим" in s || "биолог" in s -> "#2DD4BF"                    // Бирюзовый
            "географ" in s -> "#A3E635"                                 // Лаймовый
            "физкул" in s -> "#FB7185"                                  // Коралловый
            else -> settings.baseThemeHex
        }
        return Color.parseColor(hex)
    }

    fun getHintForSubject(lesson: LessonItem): String {
        if (lesson.customHint.isNotBlank()) return "💡 ${lesson.customHint}"
        val s = lesson.subject.lowercase()
        return when {
            "физик" in s -> "💡 E = mc² • F = ma"
            "алгебр" in s -> "💡 (a+b)² = a² + 2ab + b²"
            "геометр" in s -> "💡 c² = a² + b² (Пифагор)"
            "информат" in s -> "💡 1 байт = 8 бит • 2¹⁰ = 1024"
            "русск" in s -> "💡 Жи-ши пиши с буквой И"
            "истор" in s -> "💡 Проверь даты и термины"
            "хим" in s -> "💡 H₂O • Проверь таблицу Менделеева"
            "англ" in s -> "💡 Не забудь про артикли a / the"
            "биолог" in s -> "💡 Митохондрия — энергостанция клетки"
            else -> "💡 Подготовь тетрадь и учебник"
        }
    }

    fun timeToMinutes(time: String): Int {
        val parts = time.trim().split(":")
        if (parts.size != 2) return 0
        val h = parts[0].toIntOrNull() ?: 0
        val m = parts[1].toIntOrNull() ?: 0
        return h * 60 + m
    }
}

fun defaultSchedule(): Map<Int, List<LessonItem>> {
    val sampleDay = listOf(
        LessonItem("Алгебра", "08:30", "09:15"),
        LessonItem("Физика", "09:25", "10:10"),
        LessonItem("Русский язык", "10:25", "11:10"),
        LessonItem("Информатика", "11:30", "12:15"),
        LessonItem("История", "12:25", "13:10")
    )
    return mapOf(
        1 to sampleDay, // Понедельник
        2 to sampleDay, // Вторник
        3 to sampleDay, // Среда
        4 to sampleDay, // Четверг
        5 to sampleDay, // Пятница
        6 to emptyList() // Суббота
    )
}

