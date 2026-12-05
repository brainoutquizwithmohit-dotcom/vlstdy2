package com.vlstdy.app

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.*

/** Foreground service: backup detector (usage stats), goal unlocking, status notification. */
class BlockService : Service() {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var job: Job? = null
    private var current: String? = null
    private var lastText = ""

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("vlstdy", "vlstdy focus", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, note("vlstdy is protecting your focus"))
        if (job == null) job = scope.launch { while (isActive) { tick(); delay(500) } }
        return START_STICKY
    }

    private fun note(text: String) = Notification.Builder(this, "vlstdy").setContentTitle("vlstdy")
        .setContentText(text).setSmallIcon(R.drawable.ic_stat_lock).setOngoing(true).build()

    private fun tick() {
        val c: Context = this
        val goalSecs = Store.goalMin(c) * 60L
        if (Store.running(c) && Store.elapsed(c) >= goalSecs) {
            if (Store.timerMode(c)) { // TIMER mode: countdown hits 0 -> session ends by itself
                val up = Store.finish(c)
                if (up) { Fx.levelUp(c); Store.setBanner(c, "Level up! ${Store.title(Store.level(c))}") }
                else { Fx.goal(c); Store.setBanner(c, "Timer done. Apps unlocked") }
            } else if (Store.unlockedUntil(c) == 0L) { // STOPWATCH mode: keeps counting, apps unlock at the goal
                Store.unlockUntil(c, Long.MAX_VALUE); Fx.goal(c)
                Store.setBanner(c, "Goal reached. Apps unlocked")
            }
        }
        updateForeground()
        // The accessibility service is the primary blocker; this is only the fallback when it is off
        if (!BlockAccessibility.connected && Blocker.check(c, current)) current = packageName
        val text = when {
            !hasUsage(c) && Store.blocked(c).isNotEmpty() -> "Usage access is OFF, turn it on to keep locks working"
            Store.hasActiveLock(c) -> "${Store.blocked(c).size} apps blocked · ${Store.attempts(c)} attempts stopped"
            else -> "Apps unlocked"
        }
        if (text != lastText) { lastText = text; getSystemService(NotificationManager::class.java).notify(1, note(text)) }
    }

    private fun updateForeground() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val ev = usm.queryEvents(now - 5000, now); val e = UsageEvents.Event()
        while (ev.hasNextEvent()) { ev.getNextEvent(e); if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) current = e.packageName }
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
