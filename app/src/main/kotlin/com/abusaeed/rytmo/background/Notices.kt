package com.abusaeed.rytmo.background

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import com.abusaeed.rytmo.Language
import com.abusaeed.rytmo.MainActivity
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.toDomain
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.HealthMonitor
import com.abusaeed.rytmo.domain.RawCodec
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import com.abusaeed.rytmo.domain.Reminders
import com.abusaeed.rytmo.domain.SleepPlan
import com.abusaeed.rytmo.domain.VitalStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

/**
 * The morning summary and the bedtime reminder. With app lock or screen hiding on, the summary
 * carries no numbers. Otherwise the phone's own lock screen setting decides what is shown.
 */
object Notices {
    private const val CHANNEL = "daily"
    private const val MORNING = 1
    private const val BED = 2
    private const val WEIGH = 3

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun check(context: Context) {
        val settings = Settings(context)
        if (!allowed(context) || (!settings.morningNotice && !settings.bedNotice && !settings.weighNotice)) return
        val days = RytmoDatabase.get(context).days().all().map { it.toDomain() }
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        if (settings.morningNotice && settings.morningSent != today.toString() && Reminders.morningDue(minute)) {
            morning(context, settings, days, today, minute, now)
        }
        if (settings.bedNotice) bed(context, settings, days, today, minute)
        if (settings.weighNotice) weigh(context, settings, today, minute)
    }

    /** Says only that it is time; no weight is ever written in a notification. */
    private suspend fun weigh(context: Context, settings: Settings, today: LocalDate, minute: Int) {
        val last = RytmoDatabase.get(context).notes().logs().filter { it.type == "weight" }.maxOfOrNull { it.time }
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
        val sent = settings.weighSent.takeIf { it >= 0 }
        if (!Reminders.weighDue(minute, today.toEpochDay(), last, sent)) return
        val words = Language.wrap(context)
        post(context, WEIGH, words.getString(R.string.weigh_title), words.getString(R.string.weigh_text))
        settings.weighSent = today.toEpochDay()
    }

    private fun morning(
        context: Context, settings: Settings, days: List<DaySummary>, today: LocalDate, minute: Int, now: ZonedDateTime,
    ) {
        val words = Language.wrap(context)
        val day = days.firstOrNull { it.date == today }
        val asleep = day?.asleepMin
        if (asleep == null) {
            // Nothing is made up: without last night's data it only says where to look.
            if (minute >= 10 * 60) {
                post(context, MORNING, words.getString(R.string.morning_title), words.getString(R.string.morning_no_data))
                settings.morningSent = today.toString()
            }
            return
        }
        // A sleep that ended moments ago may still be going on.
        val woke = day.wakeTime
        if (woke != null && Duration.between(woke, now.toInstant()).toMinutes() < 30) return

        val slept = words.getString(R.string.duration, (asleep / 60).toString(), (asleep % 60).toString())
        val lines = mutableListOf(
            when (val recovery = RecoveryScore.compute(today, days, settings.sleepNeedMin)) {
                is Recovery.Ready -> words.getString(R.string.morning_recovery, recovery.score, slept)
                is Recovery.Calibrating -> words.getString(R.string.morning_learning, slept, recovery.nights, recovery.required)
                is Recovery.Missing -> words.getString(R.string.morning_slept, slept)
            },
        )
        val outside = buildList {
            if (HealthMonitor.check(today, days, 2.0) { it.sleepHr }.status == VitalStatus.ABOVE) add(words.getString(R.string.sleep_hr))
            if (HealthMonitor.check(today, days, 3.0) { it.hrvMs }.status == VitalStatus.BELOW) add("HRV")
            if (HealthMonitor.check(today, days, 0.7) { it.spo2 }.status == VitalStatus.BELOW) add("SpO₂")
        }
        if (outside.isNotEmpty()) lines += words.getString(R.string.morning_outside, outside.joinToString())
        // Someone who locks the app does not want the numbers lying on the screen either.
        val text = if (settings.appLock || settings.hideScreen) words.getString(R.string.notice_hidden) else lines.joinToString("\n")
        post(context, MORNING, words.getString(R.string.morning_title), text)
        settings.morningSent = today.toString()
    }

    private suspend fun bed(context: Context, settings: Settings, days: List<DaySummary>, today: LocalDate, minute: Int) {
        // Named after the morning being slept towards, so one night is announced once.
        val night = (if (minute >= 12 * 60) today.plusDays(1) else today).toString()
        if (settings.bedSent == night) return
        // After midnight the day being planned from is still the one before.
        val ending = if (minute >= 12 * 60) today else today.minusDays(1)
        val saved = RytmoDatabase.get(context).days().raw(ending.toString())?.let { RawCodec.decode(it.data) }
        val plan = SleepPlan.forNight(ending, days, settings.sleepNeedMin, saved?.sleep.orEmpty(), ZoneId.systemDefault())
        val bedtime = Reminders.bedtime(settings.wakeAt, plan.total)
        if (!Reminders.bedDue(minute, bedtime)) return
        val words = Language.wrap(context)
        val at = ZonedDateTime.now().withHour(bedtime / 60).withMinute(bedtime % 60)
        val clock = DateFormat.getTimeFormat(words).format(Date.from(at.toInstant()))
        post(context, BED, words.getString(R.string.bed_title), words.getString(R.string.bed_text, clock))
        settings.bedSent = night
    }

    private fun post(context: Context, id: Int, title: String, text: String) {
        val words = Language.wrap(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, words.getString(R.string.channel_daily), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        fun base() = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(title)
            .setContentIntent(open)
            .setAutoCancel(true)
        val hidden = base().setContentText(words.getString(R.string.notice_hidden)).build()
        manager.notify(
            id,
            base().setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(hidden)
                .build(),
        )
    }
}
