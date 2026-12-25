package com.abusaeed.rytmo.domain

/** When a reminder is due. Times are minutes of the day. */
object Reminders {
    private const val DAY = 1440

    /** When to be asleep to get the sleep needed, plus the catch-up, before the wake time. */
    fun bedtime(wakeAt: Int, needMin: Int, catchUp: Int): Int = (wakeAt - needMin - catchUp).mod(DAY)

    /** From 45 minutes before bedtime until 30 minutes after it, also across midnight. */
    fun bedDue(now: Int, bedtime: Int): Boolean {
        val ahead = (bedtime - now).mod(DAY)
        return ahead <= 45 || ahead >= DAY - 30
    }

    fun morningDue(now: Int): Boolean = now in 6 * 60 until 12 * 60
}
