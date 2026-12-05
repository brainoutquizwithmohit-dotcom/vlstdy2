package com.vlstdy.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/** Instant detection (no polling delay) + kicks you to Home + guards vlstdy against being switched off mid-lock. */
class BlockAccessibility : AccessibilityService() {
    companion object { @Volatile var connected = false } // BlockService stands down while this is true

    override fun onServiceConnected() { connected = true }
    override fun onUnbind(intent: android.content.Intent?): Boolean { connected = false; return super.onUnbind(intent) }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (Blocker.check(this, pkg) { performGlobalAction(GLOBAL_ACTION_HOME) }) return
        // Anti-tamper: while apps are locked, keep Settings / installer away from vlstdy's own pages
        if (Store.hasActiveLock(this) && (pkg.contains("settings") || pkg.contains("packageinstaller"))) {
            val hit = rootInActiveWindow?.findAccessibilityNodeInfosByText("vlstdy")
            if (!hit.isNullOrEmpty()) { Fx.blocked(this); performGlobalAction(GLOBAL_ACTION_HOME) }
        }
    }
    override fun onInterrupt() {}
}
