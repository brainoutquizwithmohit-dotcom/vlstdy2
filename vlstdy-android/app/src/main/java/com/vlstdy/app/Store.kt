package com.vlstdy.app

import android.content.Context

/** All state lives here so the UI and the background service always agree. */
object Store {
    private fun p(c: Context) = c.getSharedPreferences("vlstdy", Context.MODE_PRIVATE)
    val TITLES = listOf("Rookie", "Focused", "Scholar", "Master", "Sage", "Legend")
    fun title(level: Int) = TITLES[minOf(level - 1, TITLES.size - 1)]
    /** Level N needs 1h * 2^(N-1) of study inside that level. */
    fun need(level: Int) = 3600L * (1L shl minOf(level - 1, 30))

    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", emptySet())!!.toSet()
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", s).apply()

    fun level(c: Context) = p(c).getInt("level", 1)
    fun levelSecs(c: Context) = p(c).getLong("levelSecs", 0)
    fun total(c: Context) = p(c).getLong("total", 0)
    fun goalMin(c: Context) = p(c).getInt("goalMin", 25)
    fun setGoalMin(c: Context, m: Int) = p(c).edit().putInt("goalMin", m).apply()
    fun running(c: Context) = p(c).getBoolean("running", false)
    fun unlockedUntil(c: Context) = p(c).getLong("unlockedUntil", 0)
    fun unlockUntil(c: Context, t: Long) = p(c).edit().putLong("unlockedUntil", t).apply()

    /** Seconds studied in the current (unfinished) session. */
    fun elapsed(c: Context): Long {
        val sp = p(c)
        val base = sp.getLong("base", 0)
        return if (sp.getBoolean("running", false)) base + (System.currentTimeMillis() - sp.getLong("startTs", 0)) / 1000 else base
    }
    fun start(c: Context) = p(c).edit()
        .putLong("base", elapsed(c)).putLong("startTs", System.currentTimeMillis())
        .putBoolean("running", true).putLong("unlockedUntil", 0).apply() // new session = apps locked again
    fun pause(c: Context) = p(c).edit().putLong("base", elapsed(c)).putBoolean("running", false).apply()
    /** Ends the session. If the goal was met the apps unlock. Returns true if this caused a level-up. */
    fun finish(c: Context): Boolean {
        val e = elapsed(c)
        val before = level(c); var lv = before; var ls = levelSecs(c) + e
        while (ls >= need(lv)) { ls -= need(lv); lv++ }
        val ed = p(c).edit().putInt("level", lv).putLong("levelSecs", ls).putLong("total", total(c) + e)
            .putLong("base", 0).putBoolean("running", false)
        if (e >= goalMin(c) * 60L && unlockedUntil(c) == 0L) ed.putLong("unlockedUntil", Long.MAX_VALUE)
        ed.apply()
        return lv > before
    }
    fun timerMode(c: Context) = p(c).getBoolean("timerMode", false)
    fun setTimerMode(c: Context, v: Boolean) = p(c).edit().putBoolean("timerMode", v).apply()
    fun banner(c: Context) = p(c).getString("banner", "") ?: ""
    fun setBanner(c: Context, t: String) = p(c).edit().putString("banner", t).apply()
    fun attempts(c: Context) = p(c).getInt("attempts", 0)
    fun lastBlocked(c: Context) = p(c).getString("lastBlocked", "") ?: ""
    fun sound(c: Context) = p(c).getBoolean("sound", true)
    fun haptics(c: Context) = p(c).getBoolean("haptics", true)
    fun setSound(c: Context, v: Boolean) = p(c).edit().putBoolean("sound", v).apply()
    fun setHaptics(c: Context, v: Boolean) = p(c).edit().putBoolean("haptics", v).apply()
    fun label(c: Context, pkg: String): String = try {
        c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }
    fun alwaysLock(c: Context) = p(c).getBoolean("alwaysLock", false)
    fun setAlwaysLock(c: Context, v: Boolean) = p(c).edit().putBoolean("alwaysLock", v).apply()
    /** A session is in progress (running, or paused but not finished). */
    fun sessionActive(c: Context) = running(c) || elapsed(c) > 0
    /** Locks apply only during a session, unless "always lock" is on. Goal met / break = unlocked. */
    fun hasActiveLock(c: Context) = blocked(c).isNotEmpty() && System.currentTimeMillis() >= unlockedUntil(c) &&
        (alwaysLock(c) || sessionActive(c))
    fun isLocked(c: Context, pkg: String) = pkg != c.packageName && pkg in blocked(c) && hasActiveLock(c)
    fun recordBlock(c: Context, pkg: String) =
        p(c).edit().putInt("attempts", attempts(c) + 1).putString("lastBlocked", label(c, pkg)).apply()
}
