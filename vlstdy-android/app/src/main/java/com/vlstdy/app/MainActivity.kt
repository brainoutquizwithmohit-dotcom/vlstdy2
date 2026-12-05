package com.vlstdy.app

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.app.usage.UsageStatsManager
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*

data class AppItem(val label: String, val pkg: String, val icon: ImageBitmap?, val usageMin: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent { Screen() }
    }
    override fun onResume() {
        super.onResume()
        if (hasUsage(this)) ContextCompat.startForegroundService(this, Intent(this, BlockService::class.java))
    }
}

fun hasUsage(c: Context): Boolean {
    val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
}
fun hasA11y(c: Context): Boolean =
    (Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains(c.packageName)
/** Every launchable app on the phone, with its real icon and today's screen time (needs Usage access). */
fun loadApps(c: Context): List<AppItem> {
    val pm = c.packageManager
    val usage: Map<String, Long> = if (hasUsage(c)) {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
        (c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
            .queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
            .mapValues { it.value.totalTimeInForeground / 60000 }
    } else emptyMap()
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName,
            runCatching { it.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
            usage[it.activityInfo.packageName] ?: 0L) }
        .filter { it.pkg != c.packageName }.distinctBy { it.pkg }.sortedByDescending { it.usageMin }
}
fun fmt(s: Long) = "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)

@Composable
fun Glass(color: Color = Color.White.copy(alpha = .22f), content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().padding(vertical = 6.dp).animateContentSize()
        .background(color, RoundedCornerShape(24.dp)).padding(18.dp), content = content)

@Composable
fun Screen() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var timerMode by remember { mutableStateOf(Store.timerMode(c)) }
    var blocked by remember { mutableStateOf(Store.blocked(c)) }
    var apps by remember { mutableStateOf(listOf<AppItem>()) }
    var sound by remember { mutableStateOf(Store.sound(c)) }
    var haptics by remember { mutableStateOf(Store.haptics(c)) }
    var always by remember { mutableStateOf(Store.alwaysLock(c)) }
    var query by remember { mutableStateOf("") }
    var onlyBlocked by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        shown = true
        apps = withContext(Dispatchers.IO) { loadApps(c) }
        var n = 0
        while (true) {
            now = System.currentTimeMillis()
            Store.banner(c).let { if (it.isNotEmpty()) { banner = it; Store.setBanner(c, "") } } // set by the service
            if (++n % 120 == 0) apps = withContext(Dispatchers.IO) { loadApps(c) } // refresh screen-time minutes
            delay(500)
        }
    }
    LaunchedEffect(banner) { if (banner.isNotEmpty()) { delay(2500); banner = "" } }
    BackHandler { shown = false; scope.launch { delay(350); (c as ComponentActivity).finish() } } // exit animation

    val level = Store.level(c); val goal = Store.goalMin(c) * 60L
    val el = Store.elapsed(c); val running = Store.running(c)
    val lvlPct by animateFloatAsState(((Store.levelSecs(c) + el).toFloat() / Store.need(level)).coerceIn(0f, 1f), tween(600), label = "lv")
    val unlockLeft = (Store.unlockedUntil(c) - now) / 1000
    val selected = blocked.size
    val shownApps = apps.filter { (!onlyBlocked || it.pkg in blocked) && it.label.contains(query, ignoreCase = true) }
    val locked = Store.hasActiveLock(c)
    val statusColor by animateColorAsState(
        if (selected == 0) Color.White.copy(alpha = .22f) else if (locked) Color(0x99D32F2F) else Color(0x9912B34B), tween(500), label = "st")
    val glow by rememberInfiniteTransition(label = "g").animateFloat(.7f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "a")

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFD6F5E0), Color(0xFF6FDC8C), Color(0xFF14A44D))))) {
        AnimatedVisibility(shown, enter = fadeIn(tween(700)) + scaleIn(initialScale = .94f), exit = fadeOut(tween(300)) + scaleOut(targetScale = .92f)) {
            LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
                item { Text("vlstdy", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF053D1C)) }
                item {
                    AnimatedVisibility(banner.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        Glass(Color(0xCCFFC107)) { Text("🏆 $banner", fontWeight = FontWeight.ExtraBold) }
                    }
                }
                if (!hasUsage(c) || !Settings.canDrawOverlays(c) || !hasA11y(c)) item {
                    Glass {
                        Text("Turn on all three so locks can't be bypassed", fontWeight = FontWeight.Bold)
                        if (!hasUsage(c)) Button(onClick = { Fx.click(c); c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("1. Usage access") }
                        if (!Settings.canDrawOverlays(c)) Button(onClick = { Fx.click(c); c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))) }) { Text("2. Display over other apps") }
                        if (!hasA11y(c)) Button(onClick = { Fx.click(c); c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("3. Accessibility: instant blocking") }
                    }
                }
                item {
                    Glass(statusColor) {
                        Text(if (selected == 0) "Pick apps to lock below" else if (locked) "🔒 $selected apps BLOCKED" else if (unlockLeft <= 0) "🔓 Apps free. They lock when you press Start" else "🔓 Apps unlocked",
                            fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text("Attempts stopped: ${Store.attempts(c)}" + Store.lastBlocked(c).let { if (it.isNotEmpty()) " · last: $it" else "" }, fontSize = 12.sp)
                    }
                }
                item {
                    Glass {
                        Text("Level $level · ${Store.title(level)}", fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(progress = { lvlPct }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        Text("${(Store.levelSecs(c) + el) / 60} / ${Store.need(level) / 60} min to next level", fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (timerMode) fmt((goal - el).coerceAtLeast(0)) else fmt(el), fontSize = 48.sp, fontWeight = FontWeight.ExtraBold,
                            color = Color.Black.copy(alpha = if (running) glow else 1f), modifier = Modifier.align(Alignment.CenterHorizontally))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(!timerMode, { Fx.tick(c); if (!running && el == 0L) { timerMode = false; Store.setTimerMode(c, false) } }, { Text("Stopwatch") })
                            FilterChip(timerMode, { Fx.tick(c); if (!running && el == 0L) { timerMode = true; Store.setTimerMode(c, true) } }, { Text("Timer") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 25, 45, 60).forEach { m -> FilterChip(Store.goalMin(c) == m, { Fx.tick(c); Store.setGoalMin(c, m) }, { Text("${m}m") }) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { if (running) { Fx.click(c); Store.pause(c) } else { Fx.start(c); Store.start(c) } }) {
                                Text(if (running) "Pause" else if (el > 0) "Resume" else "Start studying") }
                            OutlinedButton(onClick = {
                                val met = el >= goal
                                val up = Store.finish(c)
                                if (up) { Fx.levelUp(c); banner = "Level up! ${Store.title(Store.level(c))}" }
                                else if (met) { Fx.goal(c); banner = "Goal met. Apps unlocked" } else Fx.click(c)
                            }) { Text("Finish") }
                            OutlinedButton(onClick = { Fx.click(c); Store.unlockUntil(c, System.currentTimeMillis() + 5 * 60_000) }) { Text("5 min break") }
                        }
                        Text(if (unlockLeft in 1..99999) "Break: apps open for ${fmt(unlockLeft)}"
                             else if (unlockLeft >= 100000) "Goal reached. Apps unlocked" else "Locked apps stay locked until ${Store.goalMin(c)} min", fontSize = 12.sp)
                    }
                }
                item {
                    Glass {
                        Row(verticalAlignment = Alignment.CenterVertically) { Switch(sound, { sound = it; Store.setSound(c, it) }); Text("  Sounds") }
                        Row(verticalAlignment = Alignment.CenterVertically) { Switch(haptics, { haptics = it; Store.setHaptics(c, it); Fx.click(c) }); Text("  Haptics") }
                        Row(verticalAlignment = Alignment.CenterVertically) { Switch(always, { always = it; Store.setAlwaysLock(c, it); Fx.click(c) }); Text("  Always lock until goal (even before Start)") }
                    }
                }
                item {
                    Glass {
                        val tm = apps.sumOf { it.usageMin }
                        Text("Screen time today: ${tm / 60}h ${tm % 60}m", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text("${apps.size} apps found on this phone · ${blocked.size} selected to lock", fontSize = 12.sp)
                        if (!hasUsage(c)) Text("Turn on Usage access to see time per app", fontSize = 12.sp)
                    }
                }
                item {
                    Column {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search apps") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            FilterChip(!onlyBlocked, { Fx.tick(c); onlyBlocked = false }, { Text("All apps") })
                            FilterChip(onlyBlocked, { Fx.tick(c); onlyBlocked = true }, { Text("Locked only") })
                        }
                    }
                }
                itemsIndexed(shownApps) { i, a ->
                    var vis by remember(a.pkg) { mutableStateOf(false) }
                    LaunchedEffect(a.pkg) { delay(i.coerceAtMost(10) * 35L); vis = true }
                    AnimatedVisibility(vis, enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }) {
                        Glass {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                a.icon?.let { Image(it, null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))) } ?: Box(Modifier.size(44.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(a.label, fontWeight = FontWeight.SemiBold)
                                    Text((if (a.pkg in blocked) (if (locked) "🔒 BLOCKED · " else "🔓 OPEN · ") else "") + "${a.usageMin}m today", fontSize = 12.sp)
                                }
                                Switch(a.pkg in blocked, { on ->
                                    Fx.tick(c)
                                    blocked = if (on) blocked + a.pkg else blocked - a.pkg
                                    Store.setBlocked(c, blocked)
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}
