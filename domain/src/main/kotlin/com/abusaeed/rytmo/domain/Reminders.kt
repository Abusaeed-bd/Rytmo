package com.abusaeed.rytmo.domain

/** When a reminder is due. Times are minutes of the day. */
object Reminders {
    private const val DAY = 1440

    /** When to be asleep to get the sleep needed before the wake time. */
    fun bedtime(wakeAt: Int, needMin: Int): Int = (wakeAt - needMin).mod(DAY)

    /** From 45 minutes before bedtime until 30 minutes after it, also across midnight. */
    fun bedDue(now: Int, bedtime: Int): Boolean {
        val ahead = (bedtime - now).mod(DAY)
        return ahead <= 45 || ahead >= DAY - 30
    }

    fun morningDue(now: Int): Boolean = now in 6 * 60 until 12 * 60

    /**
     * A morning reminder to weigh, when a week has passed since both the last weighing and the last
     * reminder. Days are counted from a fixed point; null means never.
     */
    fun weighDue(now: Int, today: Long, lastWeighed: Long?, lastReminded: Long?): Boolean =
        morningDue(now) && (lastWeighed == null || today - lastWeighed >= 7) &&
            (lastReminded == null || today - lastReminded >= 7)
}
