package com.vlstdy.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

class BlockActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val name = Store.label(this, intent.getStringExtra("pkg") ?: "")
        val icon = runCatching { packageManager.getApplicationIcon(intent.getStringExtra("pkg") ?: "").toBitmap(160, 160).asImageBitmap() }.getOrNull()
        setContent {
            val pulse by rememberInfiniteTransition(label = "p").animateFloat(1f, 1.18f,
                infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
            val shake = remember { Animatable(0f) }
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                shown = true
                repeat(4) { shake.animateTo(16f, tween(50)); shake.animateTo(-16f, tween(50)) }
                shake.animateTo(0f, tween(60))
            }
            val left = (Store.goalMin(this) * 60L - Store.elapsed(this)).coerceAtLeast(0) / 60
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF04200F), Color(0xFFB3261E)))),
                contentAlignment = Alignment.Center) {
                AnimatedVisibility(shown, enter = fadeIn(tween(400)) + scaleIn(initialScale = .8f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        icon?.let { Image(it, null, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))) }
                        Text("🔒", fontSize = 72.sp, modifier = Modifier.graphicsLayer {
                            scaleX = pulse; scaleY = pulse; translationX = shake.value })
                        Text("$name is BLOCKED", fontSize = 28.sp, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text("Study $left more min to unlock", color = Color(0xFFFFDAD6))
                        Text("Attempts stopped: ${Store.attempts(this@BlockActivity)}", color = Color(0xFFFFDAD6), fontSize = 12.sp)
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = { Fx.click(this@BlockActivity); startActivity(Intent(this@BlockActivity, MainActivity::class.java)); finish() }) { Text("Open vlstdy") }
                        TextButton(onClick = { goHome() }) { Text("Go home", color = Color.White) }
                    }
                }
            }
        }
    }
    @Deprecated("Back goes home so the locked app can't be re-entered")
    override fun onBackPressed() = goHome()
    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
