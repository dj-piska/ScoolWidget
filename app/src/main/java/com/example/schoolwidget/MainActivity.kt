package com.example.schoolwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

// --- ПРОВАЙДЕР ВИДЖЕТА ---
class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        scheduleNextMinuteTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
        for (id in ids) {
            updateAppWidget(context, manager, id)
        }
        scheduleNextMinuteTick(context)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = "com.example.schoolwidget.UPDATE_WIDGET"
            }
            context.sendBroadcast(intent)
        }

        private fun scheduleNextMinuteTick(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = "com.example.schoolwidget.UPDATE_WIDGET"
            }
            val pending = PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nextMinute = ((System.currentTimeMillis() / 60000L) + 1L) * 60000L
            alarmManager.set(AlarmManager.RTC, nextMinute, pending)
        }

        fun updateAppWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            val settings = ScheduleStorage.load(context)

            val cal = Calendar.getInstance()
            // Calendar: SUNDAY=1, MONDAY=2 ... SATURDAY=7 -> переводим в 1..7 (Пн..Вс)
            val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                else -> 7
            }
            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val lessons = settings.schedule[dow].orEmpty()

            var statusText = "УРОКОВ НЕТ"
            var leftText = "Отдых"
            var subjectText = "Свободное время"
            var rangeText = "Настрой уроки в приложении"
            var nextText = "Завтра новый день"
            var hintText = "✨ Хорошего отдыха!"
            var progress = 100
            var accentColor = ScheduleStorage.getColorForSubject("", settings)

            if (lessons.isNotEmpty()) {
                val firstStart = ScheduleStorage.timeToMinutes(lessons.first().startTime)
                val lastEnd = ScheduleStorage.timeToMinutes(lessons.last().endTime)

                if (nowMin < firstStart) {
                    val diff = firstStart - nowMin
                    statusText = "ДО 1 УРОКА"
                    leftText = "$diff мин"
                    subjectText = "Скоро начало"
                    rangeText = "Начало в ${lessons.first().startTime}"
                    nextText = "1 урок: ${lessons.first().subject}"
                    hintText = ScheduleStorage.getHintForSubject(lessons.first())
                    progress = ((60 - diff).coerceIn(0, 60) * 100) / 60
                    accentColor = ScheduleStorage.getColorForSubject(lessons.first().subject, settings)
                } else if (nowMin >= lastEnd) {
                    statusText = "УРОКИ ОКОНЧЕНЫ"
                    leftText = "Всё!"
                    subjectText = "Можно домой"
                    rangeText = "Закончились в ${lessons.last().endTime}"
                    nextText = "Отличная работа сегодня"
                    hintText = "🎉 Свободное время"
                    progress = 100
                } else {
                    for (i in lessons.indices) {
                        val cur = lessons[i]
                        val sMin = ScheduleStorage.timeToMinutes(cur.startTime)
                        val eMin = ScheduleStorage.timeToMinutes(cur.endTime)
                        val nextLesson = lessons.getOrNull(i + 1)

                        if (nowMin in sMin until eMin) {
                            val total = (eMin - sMin).coerceAtLeast(1)
                            val elapsed = nowMin - sMin
                            val left = eMin - nowMin
                            statusText = "ИДЁТ ${i + 1} УРОК"
                            leftText = "$left мин"
                            subjectText = cur.subject
                            rangeText = "${cur.startTime} – ${cur.endTime} • до ${cur.endTime}"
                            progress = (elapsed * 100) / total
                            accentColor = ScheduleStorage.getColorForSubject(cur.subject, settings)

                            if (nextLesson != null) {
                                nextText = "Далее: ${nextLesson.subject} (${nextLesson.startTime})"
                                hintText = ScheduleStorage.getHintForSubject(nextLesson)
                            } else {
                                nextText = "Это последний урок!"
                                hintText = "🏁 Финишная прямая"
                            }
                            break
                        } else if (nextLesson != null) {
                            val nextStart = ScheduleStorage.timeToMinutes(nextLesson.startTime)
                            if (nowMin in eMin until nextStart) {
                                val totalBreak = (nextStart - eMin).coerceAtLeast(1)
                                val elapsed = nowMin - eMin
                                val left = nextStart - nowMin
                                statusText = "ПЕРЕМЕНА"
                                leftText = "$left мин"
                                subjectText = "Перемена"
                                rangeText = "${cur.endTime} – ${nextLesson.startTime} • до ${nextLesson.startTime}"
                                nextText = "Далее (${i + 2} урок): ${nextLesson.subject}"
                                progress = (elapsed * 100) / totalBreak
                                accentColor = ScheduleStorage.getColorForSubject(nextLesson.subject, settings)

                                // Перемена после 3-го урока (индекс i == 2) -> Столовая!
                                hintText = if (i == 2) {
                                    "🍽️ Столовая — пора подкрепиться!"
                                } else {
                                    ScheduleStorage.getHintForSubject(nextLesson)
                                }
                                break
                            }
                        }
                    }
                }
            }

            views.setTextViewText(R.id.tv_status, statusText)
            views.setTextViewText(R.id.tv_left, leftText)
            views.setTextViewText(R.id.tv_subject, subjectText)
            views.setTextViewText(R.id.tv_time_range, rangeText)
            views.setTextViewText(R.id.tv_next, nextText)
            views.setTextViewText(R.id.tv_hint, hintText)
            views.setProgressBar(R.id.progress_bar, 100, progress, false)
            views.setColorStateList(R.id.progress_bar, "setProgressTintList", ColorStateList.valueOf(accentColor))

            val openAppIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context, 1, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            manager.updateAppWidget(widgetId, views)
        }
    }
}

// --- ЭКРАН НАСТРОЕК В ПРИЛОЖЕНИИ ---
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF12141C)) {
                    SettingsScreen()
                }
            }
        }
    }
) {
Text(
text = "${index + 1} урок" + if (index == 2) " (после него Столовая 🍽️)" else "",
fontSize = 12.sp,
color = Color(0xFFFFD166),
fontWeight = FontWeight.Bold
)
Text(
text = "Удалить",
fontSize = 12.sp,
color = Color(0xFFFB7185),
modifier = Modifier.clickable {
val updated = currentLessons.toMutableList().apply { removeAt(index) }
val newMap = settings.schedule.toMutableMap().apply { put(selectedDay, updated) }
settings = settings.copy(schedule = newMap)
savedBanner = false
}
)
}
Spacer(modifier = Modifier.height(6.dp))
OutlinedTextField(
value = lesson.subject,
onValueChange = { newVal ->
val updated = currentLessons.toMutableList().apply {
this[index] = lesson.copy(subject = newVal)
}
val newMap = settings.schedule.toMutableMap().apply { put(selectedDay, updated) }
settings = settings.copy(schedule = newMap)
savedBanner = false
},
label = { Text("Предмет") },
singleLine = true,
modifier = Modifier.fillMaxWidth()
)
Spacer(modifier = Modifier.height(6.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(
value = lesson.startTime,
onValueChange = { newVal ->
val updated = currentLessons.toMutableList().apply {
this[index] = lesson.copy(startTime = newVal)
}
val newMap = settings.schedule.toMutableMap().apply { put(selectedDay, updated) }
settings = settings.copy(schedule = newMap)
savedBanner = false
},
label = { Text("Начало (08:30)") },
singleLine = true,
modifier = Modifier.weight(1f)
)
OutlinedTextField(
value = lesson.endTime,
onValueChange = { newVal ->
val updated = currentLessons.toMutableList().apply {
this[index] = lesson.copy(endTime = newVal)
}
val newMap = settings.schedule.toMutableMap().apply { put(selectedDay, updated) }
settings = settings.copy(schedule = newMap)
savedBanner = false
},
label = { Text("Конец (09:15)") },
singleLine = true,
modifier = Modifier.weight(1f)
)
}
}
}
}
item {
OutlinedButton(
onClick = {
val updated = currentLessons + LessonItem("Новый урок", "13:20", "14:05")
val newMap = settings.schedule.toMutableMap().apply { put(selectedDay, updated) }
settings = settings.copy(schedule = newMap)
savedBanner = false
},
modifier = Modifier.fillMaxWidth()
) {
Text("+ Добавить урок")
}
}
}
Spacer(modifier = Modifier.height(10.dp))
Button(
onClick = {
ScheduleStorage.save(context, settings)
ScheduleWidgetProvider.updateAllWidgets(context)
savedBanner = true
},
colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4ADE80)),
modifier = Modifier
.fillMaxWidth()
.height(50.dp),
shape = RoundedCornerShape(14.dp)
) {
Text(
text = if (savedBanner) "✓ Сохранено и обновлено!" else "Сохранить и обновить виджет",
color = Color.Black,
fontWeight = FontWeight.Bold,
fontSize = 15.sp
)
}
}
}
