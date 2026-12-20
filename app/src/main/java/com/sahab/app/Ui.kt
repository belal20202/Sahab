package com.sahab.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

val Purple = Color(0xFF8B5CF6)
val Cyan = Color(0xFF22D3EE)
val Brand = Brush.linearGradient(listOf(Purple, Cyan))

enum class Scr { Home, Downloads, Settings, Privacy }

/** حالة الشاشة الرئيسية (تبقى محفوظة عند التنقل بين الأقسام) */
class HomeVm {
    var url by mutableStateOf("")
    var meta by mutableStateOf<Meta?>(null)
    var loading by mutableStateOf(false)
    var audio by mutableStateOf(Prefs.audioDefault)
    var sel by mutableStateOf<QOpt?>(null)
    var msg by mutableStateOf("")
    var added by mutableStateOf(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun options(): List<QOpt> {
        val m = meta ?: return emptyList()
        val all = m.options
        if (Prefs.maxH == 0) return all
        val f = all.filter { it.q == 0 || it.q <= Prefs.maxH }
        return if (f.isNotEmpty()) f else listOf(all.last())
    }

    fun analyze() {
        if (url.isBlank() || loading) return
        scope.launch {
            loading = true
            meta = null
            msg = ""
            added = false
            try {
                val m = Engine.fetch(url.trim())
                meta = m
                audio = Prefs.audioDefault
                sel = options().firstOrNull()
            } catch (e: Exception) {
                msg = "تعذّر قراءة الرابط. تأكد منه أو حدّث المحرّك من الإعدادات."
            }
            loading = false
        }
    }

    fun start() {
        val m = meta ?: return
        Dl.add(m, url.trim(), audio, sel, Prefs.audioFmt)
        meta = null
        url = ""
        added = true
        msg = ""
    }
}

@Composable
fun Root() {
    val dark = Prefs.dark
    val scheme = if (dark) darkColorScheme(primary = Purple, background = Color(0xFF0B0B1A), surface = Color(0xFF16162B), onBackground = Color.White, onSurface = Color.White)
    else lightColorScheme(primary = Purple, background = Color(0xFFF6F5FF), surface = Color.White)
    var splash by remember { mutableStateOf(true) }
    var scr by remember { mutableStateOf(Scr.Home) }
    var showExit by remember { mutableStateOf(false) }
    val vm = remember { HomeVm() }
    val ctx = LocalContext.current
    val pending = MainActivity.pendingUrl

    LaunchedEffect(pending, SahabApp.ready, splash) {
        if (pending.isNotBlank() && SahabApp.ready && !splash) {
            vm.url = pending
            scr = Scr.Home
            MainActivity.pendingUrl = ""
            vm.analyze()
        }
    }

    // زر الرجوع: يرجع للشاشة السابقة، ومن الرئيسية يسأل قبل المغادرة
    BackHandler(enabled = !splash) {
        when {
            showExit -> showExit = false
            scr == Scr.Privacy -> scr = Scr.Settings
            scr != Scr.Home -> scr = Scr.Home
            else -> showExit = true
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Crossfade(splash, label = "splash") { isSplash ->
                    if (isSplash) {
                        Splash(SahabApp.ready) { splash = false }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) {
                                Crossfade(scr, label = "nav") { s ->
                                    when (s) {
                                        Scr.Home -> Home(vm) { scr = Scr.Downloads }
                                        Scr.Downloads -> DownloadsScreen()
                                        Scr.Settings -> SettingsScreen { scr = Scr.Privacy }
                                        Scr.Privacy -> PrivacyScreen { scr = Scr.Settings }
                                    }
                                }
                            }
                            if (scr != Scr.Privacy) AppBar(scr) { scr = it }
                        }
                    }
                }
                if (showExit) {
                    AlertDialog(
                        onDismissRequest = { showExit = false },
                        title = { Text("مغادرة التطبيق") },
                        text = {
                            Text(
                                if (Dl.hasActive()) "هل أنت متأكد من مغادرة التطبيق؟\nالتحميلات الجارية ستتوقف مؤقتاً وتكمل عند فتح التطبيق من جديد."
                                else "هل أنت متأكد من مغادرة التطبيق؟"
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                Dl.pauseAll()
                                showExit = false
                                (ctx as? Activity)?.finish()
                            }) { Text("مغادرة") }
                        },
                        dismissButton = { TextButton(onClick = { showExit = false }) { Text("البقاء") } }
                    )
                }
            }
        }
    }
}

@Composable
fun AppBar(cur: Scr, go: (Scr) -> Unit) {
    val active = Dl.items.count { it.state == St.RUNNING || it.state == St.QUEUED }
    val colors = NavigationBarItemDefaults.colors(
        indicatorColor = Purple.copy(alpha = 0.25f), selectedIconColor = Purple, selectedTextColor = Purple
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = cur == Scr.Home, onClick = { go(Scr.Home) }, colors = colors,
            icon = { Icon(Icons.Default.Download, null) }, label = { Text("تحميل") }
        )
        NavigationBarItem(
            selected = cur == Scr.Downloads, onClick = { go(Scr.Downloads) }, colors = colors,
            icon = {
                BadgedBox(badge = { if (active > 0) Badge { Text("" + active) } }) {
                    Icon(Icons.Default.FolderOpen, null)
                }
            },
            label = { Text("التحميلات") }
        )
        NavigationBarItem(
            selected = cur == Scr.Settings, onClick = { go(Scr.Settings) }, colors = colors,
            icon = { Icon(Icons.Default.Settings, null) }, label = { Text("الإعدادات") }
        )
    }
}

// ================= شعار صنع في العراق (ألوان متحركة بدون العلم) =================
@Composable
fun MadeInIraq(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "iq")
    val x by inf.animateFloat(0f, 500f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse), label = "x")
    val red = Color(0xFFE11D2E)
    val green = Color(0xFF16A34A)
    val textBrush = Brush.linearGradient(
        listOf(red, Color.White, green, Color.White, red),
        start = Offset(x, 0f), end = Offset(x + 260f, 0f), tileMode = TileMode.Mirror
    )
    val borderBrush = Brush.linearGradient(
        listOf(red, Color.White, Color(0xFF111111), green, Color.White, red),
        start = Offset(-x, 0f), end = Offset(-x + 420f, 0f), tileMode = TileMode.Mirror
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color(0x22000000))
                .border(1.5.dp, borderBrush, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("♥", style = TextStyle(brush = textBrush, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.width(8.dp))
            Text("صنع في العراق", style = TextStyle(brush = textBrush, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold))
        }
        Spacer(Modifier.height(4.dp))
        Text("MADE IN IRAQ", style = TextStyle(brush = textBrush, fontSize = 10.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Medium))
    }
}

// ================= صفحة الانتظار =================
private const val CLOUD = "M40,66 C32,66 27,60 27,54 C27,48 32,43 38,43 C40,35 47,30 54,30 C62,30 68,36 69,43 C76,43 81,48 81,55 C81,61 76,66 70,66 Z"
private const val ARROW = "M51,43 h6 v9 h5 l-8,9 l-8,-9 h5 z"

@Composable
fun Splash(ready: Boolean, onDone: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2200, easing = FastOutSlowInEasing)) }
    val done = t.value >= 1f
    LaunchedEffect(ready, done) { if (ready && done) { delay(400); onDone() } }
    val inf = rememberInfiniteTransition(label = "s")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "p")
    val bob by inf.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "b")
    val cloud = remember { PathParser().parsePathString(CLOUD).toPath() }
    val arrow = remember { PathParser().parsePathString(ARROW).toPath() }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0B1A), Color(0xFF1B1040), Color(0xFF0B1F2E)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(220.dp)) {
                val k = size.width / 108f
                drawCircle(Brush.radialGradient(listOf(Purple.copy(alpha = 0.55f * t.value), Color.Transparent)),
                    radius = size.width * (0.45f + 0.1f * pulse))
                for (i in 0..1) {
                    val p = ((pulse + i * 0.5f) % 1f)
                    drawCircle(Cyan.copy(alpha = (1f - p) * 0.35f * t.value), radius = size.width * (0.3f + 0.25f * p), style = Stroke(3f))
                }
                val s = k * (0.6f + 0.4f * t.value)
                val cx = size.width / 2
                val cy = size.height / 2
                withTransform({ translate(cx - 54 * s, cy - 54 * s); scale(s, s, pivot = Offset.Zero) }) {
                    drawPath(cloud, Color.White.copy(alpha = t.value))
                    withTransform({ translate(0f, 3f * sin(bob)) }) { drawPath(arrow, Purple.copy(alpha = t.value)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("سحاب", fontSize = 56.sp, fontWeight = FontWeight.ExtraBold,
                style = TextStyle(brush = Brand),
                modifier = Modifier.alpha(t.value).scale(0.7f + 0.3f * t.value))
            Text("SAHAB", color = Color.White.copy(alpha = 0.7f * t.value), fontSize = 16.sp,
                letterSpacing = (14 - 8 * t.value).sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(36.dp))
            LinearProgressIndicator(
                progress = { if (done && !ready) 0f else t.value }, color = Cyan,
                trackColor = Color.White.copy(0.1f), modifier = Modifier.width(160.dp).clip(CircleShape)
            )
            Spacer(Modifier.height(10.dp))
            Text(if (done && !ready) "جاري تجهيز المحرّك..." else "تحميل أي فيديو، بكل بساطة",
                color = Color.White.copy(0.55f), fontSize = 12.sp)
        }
        MadeInIraq(Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).alpha(t.value))
    }
}

// ================= الصفحة الرئيسية =================
@Composable
fun AnimatedTitle() {
    val inf = rememberInfiniteTransition(label = "t")
    val x by inf.animateFloat(0f, 600f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse), label = "x")
    val brush = Brush.linearGradient(listOf(Purple, Cyan, Color(0xFFF472B6), Purple),
        start = Offset(x, 0f), end = Offset(x + 300f, 100f), tileMode = TileMode.Mirror)
    Text("سحاب", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(brush = brush))
}

@Composable
fun Home(vm: HomeVm, goDownloads: () -> Unit) {
    val clip = LocalClipboardManager.current
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp).verticalScroll(rememberScrollState())) {
        AnimatedTitle()
        Text("يوتيوب • فيسبوك • انستغرام • تيك توك", fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(0.6f))
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = vm.url, onValueChange = { vm.url = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("الصق رابط الفيديو هنا") }, singleLine = true, shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            trailingIcon = { IconButton(onClick = { clip.getText()?.text?.let { vm.url = it } }) { Icon(Icons.Default.ContentPaste, null) } }
        )
        Spacer(Modifier.height(12.dp))
        GradientButton(if (vm.loading) "جاري التحليل..." else "تحليل الرابط", enabled = !vm.loading && SahabApp.ready) { vm.analyze() }
        if (vm.msg.isNotEmpty()) Text(vm.msg, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))

        if (vm.added) {
            Card(Modifier.padding(top = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = Cyan)
                    Spacer(Modifier.width(10.dp))
                    Text("أُضيف إلى التحميلات", Modifier.weight(1f))
                    TextButton(onClick = goDownloads) { Text("عرض") }
                }
            }
        }

        AnimatedVisibility(vm.meta != null, enter = fadeIn() + expandVertically()) {
            vm.meta?.let { m ->
                Column(Modifier.padding(top = 20.dp)) {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)) {
                        Column {
                            AsyncImage(m.thumb, null, Modifier.fillMaxWidth().height(190.dp), contentScale = ContentScale.Crop)
                            Column(Modifier.padding(14.dp)) {
                                Text(m.title, fontWeight = FontWeight.Bold, maxLines = 2)
                                Text("%d:%02d".format(m.duration / 60, m.duration % 60), fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!vm.audio, { vm.audio = false }, { Text("فيديو MP4") }, leadingIcon = { Icon(Icons.Default.Movie, null, Modifier.size(18.dp)) })
                        FilterChip(vm.audio, { vm.audio = true }, { Text("صوت " + Prefs.audioFmt.uppercase()) }, leadingIcon = { Icon(Icons.Default.MusicNote, null, Modifier.size(18.dp)) })
                    }
                    if (!vm.audio) {
                        Spacer(Modifier.height(10.dp))
                        Text("الجودات المتوفرة فعلاً في هذا الفيديو", fontSize = 12.sp, color = Color.Gray)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vm.options().forEach { o ->
                                FilterChip(vm.sel == o, { vm.sel = o }, { Text(if (o.q == 0) "أفضل جودة" else o.q.toString() + "p") })
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    GradientButton("تحميل") { vm.start() }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MadeInIraq() }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun GradientButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
            .background(if (enabled) Brand else Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)))
            .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}
