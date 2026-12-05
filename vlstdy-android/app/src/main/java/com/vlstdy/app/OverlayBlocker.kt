package com.vlstdy.app

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*

/** Real "display over other apps" overlay: appears instantly on top of everything, then fades after a few seconds. */
object OverlayBlocker {
    private val h = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var pulse: ObjectAnimator? = null
    private val autoHide = Runnable { view?.context?.let { hide(it) } }

    fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun show(c: Context, pkg: String) = h.post {
        val ctx = c.applicationContext
        hide(ctx)
        val d = ctx.resources.displayMetrics.density
        val left = ((Store.goalMin(ctx) * 60L - Store.elapsed(ctx)).coerceAtLeast(0) / 60)
        fun tv(t: String, size: Float, color: Int) = TextView(ctx).apply { text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER }
        val lock = tv("🔒", 72f, Color.WHITE)
        val iconView = ImageView(ctx).apply {
            try { setImageDrawable(ctx.packageManager.getApplicationIcon(pkg)) } catch (_: Exception) {}
            layoutParams = LinearLayout.LayoutParams((72 * d).toInt(), (72 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = (8 * d).toInt() }
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding((32 * d).toInt(), 0, (32 * d).toInt(), 0)
            addView(iconView)
            addView(lock)
            addView(tv("${Store.label(ctx, pkg)} is BLOCKED", 26f, Color.WHITE))
            addView(tv("Study $left more min to unlock · ${Store.attempts(ctx)} attempts stopped", 14f, 0xFFFFDAD6.toInt()))
            addView(Button(ctx).apply { text = "Open vlstdy"; setOnClickListener { Fx.click(ctx); hide(ctx)
                ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } })
            addView(Button(ctx).apply { text = "Go home"; setOnClickListener { Fx.click(ctx); hide(ctx); ctx.startActivity(homeIntent()) } })
        }
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(0xF2B3261E.toInt()); alpha = 0f
            addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT)
        try {
            ctx.getSystemService(WindowManager::class.java).addView(root, lp)
            view = root
            root.animate().alpha(1f).setDuration(200).start()
            ObjectAnimator.ofFloat(lock, "translationX", 0f, 24f, -24f, 16f, -16f, 0f).setDuration(400).start() // shake
            pulse = ObjectAnimator.ofPropertyValuesHolder(lock,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.18f), PropertyValuesHolder.ofFloat("scaleY", 1f, 1.18f)).apply {
                duration = 900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start() }
            h.postDelayed(autoHide, 4000)
        } catch (_: Exception) { view = null } // permission revoked mid-way: BlockActivity/Home still apply
    }

    fun hide(c: Context) {
        h.removeCallbacks(autoHide); pulse?.cancel(); pulse = null
        view?.let { try { c.applicationContext.getSystemService(WindowManager::class.java).removeView(it) } catch (_: Exception) {} }
        view = null
    }
}
