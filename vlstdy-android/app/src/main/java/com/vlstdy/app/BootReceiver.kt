package com.vlstdy.app

import android.content.*
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Store.blocked(c).isNotEmpty())
            ContextCompat.startForegroundService(c, Intent(c, BlockService::class.java))
    }
}
