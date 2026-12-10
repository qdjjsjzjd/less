package com.example.lessons

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.widget.RemoteViews
import java.time.*

// ===== НАСТРОЙКИ: меняй тут =====
val ACCENT = Color.parseColor("#FF2D55") // синий: #0A84FF, зелёный: #30D158

// начало и конец уроков, первая пара это нулевой урок
val TIMES = listOf(
    "13:00" to "13:45", "14:00" to "14:45", "14:50" to "15:35", "15:40" to "16:25",
    "16:35" to "17:20", "17:25" to "18:10", "18:15" to "19:00"
)

// по порядку с нулевого урока, "-" значит урока нет
val WEEK = mapOf(
    DayOfWeek.MONDAY to listOf("-", "Рус. яз", "География", "Англ. яз", "Матем", "Информатика", "Физ-ра"),
    DayOfWeek.TUESDAY to listOf("-", "Матем", "Чел. и общ.", "Рус. лит-ра", "Биология", "История", "Рус. яз"),
    DayOfWeek.WEDNESDAY to listOf("-", "Кырг. яз", "Ист. религий", "Физика", "География", "Англ. яз", "Рус. яз"),
    DayOfWeek.THURSDAY to listOf("Кл. час", "Физ-ра", "Матем", "Биология", "Информатика", "Химия", "Кырг. яз"),
    DayOfWeek.FRIDAY to listOf("-", "История", "Рус. лит-ра", "Матем", "Чел. и общ.", "Кырг. лит-ра", "Физика")
)
// ================================

class LessonWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = draw(c)

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == "TICK") draw(c)
    }

    private fun draw(c: Context) {
        val manager = AppWidgetManager.getInstance(c)
        val ids = manager.getAppWidgetIds(ComponentName(c, LessonWidget::class.java))
        if (ids.isEmpty()) return

        val now = LocalDateTime.now()
        // пара (номер урока, предмет)
        val lessons = WEEK[now.dayOfWeek].orEmpty()
            .mapIndexed { n, s -> n to s }.filter { it.second != "-" }
        val time = now.toLocalTime()
        // текущий или ближайший урок
        val cur = lessons.indices.firstOrNull { time < LocalTime.parse(TIMES[lessons[it].first].second) }

        val v = RemoteViews(c.packageName, R.layout.widget)
        v.setTextColor(R.id.header, ACCENT)
        v.setTextColor(R.id.timer, ACCENT)

        // когда перерисоваться в следующий раз (по умолчанию в полночь)
        var next = now.toLocalDate().plusDays(1).atStartOfDay()

        if (cur == null) {
            v.setTextViewText(R.id.header, "СЕГОДНЯ")
            v.setTextViewText(R.id.subject, "Уроков нет")
            v.setTextViewText(R.id.after, "Отдыхай")
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime(), null, false)
            v.setTextViewText(R.id.timer, "")
        } else {
            val (num, name) = lessons[cur]
            val start = LocalTime.parse(TIMES[num].first)
            val started = time >= start
            val target = now.toLocalDate().atTime(
                if (started) LocalTime.parse(TIMES[num].second) else start
            )
            next = target
            val left = Duration.between(now, target).toMillis()

            v.setTextViewText(R.id.header, "УРОК $num")
            v.setTextViewText(R.id.subject, name)
            v.setTextViewText(R.id.after,
                "Далее: " + (lessons.getOrNull(cur + 1)?.second ?: "домой"))
            v.setChronometerCountDown(R.id.timer, true)
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + left,
                if (started) "до конца %s" else "до начала %s", true)
        }

        val list = SpannableStringBuilder()
        lessons.forEachIndexed { i, (n, s) ->
            val from = list.length
            if (i > 0) list.append("\n")
            list.append("$n. $s")
            if (i == cur) list.setSpan(ForegroundColorSpan(ACCENT), from, list.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        v.setTextViewText(R.id.list, list)
        // мелкий шрифт, чтобы влезли все 7 строк
        v.setTextViewTextSize(R.id.list, TypedValue.COMPLEX_UNIT_SP, 10f)
        manager.updateAppWidget(ids, v)

        val pi = PendingIntent.getBroadcast(c, 0,
            Intent(c, LessonWidget::class.java).setAction("TICK"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val alarm = c.getSystemService(AlarmManager::class.java)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000
        if (Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms())
            alarm.setExact(AlarmManager.RTC, at, pi)
        else alarm.set(AlarmManager.RTC, at, pi)
    }
}
