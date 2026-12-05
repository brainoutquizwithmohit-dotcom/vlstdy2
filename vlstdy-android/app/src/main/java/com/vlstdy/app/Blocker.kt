package com.vlstdy.app

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** One place that decides and enforces a block, shared by both detectors. */
object Blocker {
    private val lastByPkg = HashMap<String, Long>()

    @Synchronized
    fun check(c: Context, pkg: String?, goHome: (() -> Unit)? = null): Boolean {
        if (pkg == null || !Store.isLocked(c, pkg)) return false
        val now = System.currentTimeMillis()
        if (now - (lastByPkg[pkg] ?: 0L) < 3000) return true // already handled, don't count twice
        lastByPkg[pkg] = now
        Store.recordBlock(c, pkg); Fx.blocked(c)
        (goHome ?: { c.startActivity(OverlayBlocker.homeIntent()) })() // always push the app away
        if (Settings.canDrawOverlays(c)) OverlayBlocker.show(c, pkg)
        else c.startActivity(Intent(c, BlockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("pkg", pkg))
        return true
    }
}
