package com.sahab.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

val Purple = Color(0xFF8B5CF6)
val Cyan = Color(0xFF22D3EE)
val Brand = Brush.linearGradient(listOf(Purple, Cyan))

@Composable
fun Root(sharedUrl: String) {
    val dark = Prefs.dark
    val scheme = if (dark) darkColorScheme(primary = Purple, background = Color(0xFF0B0B1A), surface = Color(0xFF16162B), onBackground = Color.White, onSurface = Color.White)
    else lightColorScheme(primary = Purple, background = Color(0xFFF6F5FF), surface = Color.White)
    var splash by remember { mutableStateOf(true) }
    var settings by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Crossfade(if (splash) 0 else if (settings) 2 else 1, label = "nav") {
                    when (it) {
                        0 -> Splash(SahabApp.ready) { splash = false }
                        1 -> Home(sharedUrl) { settings = true }
                        else -> { SettingsScreen { settings = false } }
                    }
                }
            }
        }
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
fun Home(sharedUrl: String, openSettings: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var url by remember { mutableStateOf(sharedUrl) }
    var meta by remember { mutableStateOf<Meta?>(null) }
    var loading by remember { mutableStateOf(false) }
    var audio by remember { mutableStateOf(Prefs.audioDefault) }
    var height by remember { mutableStateOf(0) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var msg by remember { mutableStateOf("") }
    val saved = remember { mutableStateListOf<String>() }

    fun analyze() {
        if (url.isBlank()) return
        scope.launch {
            loading = true
            meta = null
            msg = ""
            try {
                val m = Engine.fetch(url.trim())
                meta = m
                val opts = m.heights.filter { Prefs.maxH == 0 || it <= Prefs.maxH }
                height = opts.firstOrNull() ?: 0
            } catch (e: Exception) {
                msg = "تعذّر قراءة الرابط. تأكد منه أو حدّث المحرّك من الإعدادات."
            }
            loading = false
        }
    }
    LaunchedEffect(SahabApp.ready) { if (SahabApp.ready && sharedUrl.isNotBlank()) analyze() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedTitle()
            Spacer(Modifier.weight(1f))
            IconButton(onClick = openSettings) { Icon(Icons.Default.Settings, null) }
        }
        Text("يوتيوب • فيسبوك • انستغرام • تيك توك", fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(0.6f))
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("الصق رابط الفيديو هنا") }, singleLine = true, shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            trailingIcon = { IconButton(onClick = { clip.getText()?.text?.let { url = it } }) { Icon(Icons.Default.ContentPaste, null) } }
        )
        Spacer(Modifier.height(12.dp))
        GradientButton(if (loading) "جاري التحليل..." else "تحليل الرابط", enabled = !loading && SahabApp.ready) { analyze() }
        if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))

        AnimatedVisibility(meta != null, enter = fadeIn() + expandVertically()) {
            meta?.let { m ->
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
                        FilterChip(!audio, { audio = false }, { Text("فيديو MP4") }, leadingIcon = { Icon(Icons.Default.Movie, null, Modifier.size(18.dp)) })
                        FilterChip(audio, { audio = true }, { Text("صوت ${Prefs.audioFmt.uppercase()}") }, leadingIcon = { Icon(Icons.Default.MusicNote, null, Modifier.size(18.dp)) })
                    }
                    if (!audio) {
                        val opts = m.heights.filter { Prefs.maxH == 0 || it <= Prefs.maxH }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            opts.forEach { h -> FilterChip(height == h, { height = h }, { Text("${h}p") }) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    GradientButton(if (progress != null) "جاري التحميل..." else "تحميل", enabled = progress == null) {
                        scope.launch {
                            progress = 0f
                            msg = ""
                            try {
                                val name = Engine.download(ctx, url.trim(), audio, height, Prefs.audioFmt) { progress = it }
                                saved.add(0, name)
                                msg = "تم الحفظ في التحميلات/Sahab ✓"
                            } catch (e: Exception) {
                                msg = "فشل التحميل: ${e.message?.take(120)}"
                            }
                            progress = null
                        }
                    }
                    progress?.let {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth().clip(CircleShape), color = Cyan)
                        Text("${(it * 100).toInt()}%", fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        if (saved.size > 0) {
            Spacer(Modifier.height(24.dp))
            Text("تم تحميلها", fontWeight = FontWeight.Bold)
            for (name in saved) {
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = Cyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(name, maxLines = 1, fontSize = 13.sp)
                }
            }
        }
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

// ================= الإعدادات =================
@Composable
fun SettingsScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Default.ArrowForward, null) }
            Text("الإعدادات", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Section("النوع الافتراضي") {
            FilterChip(!Prefs.audioDefault, { Prefs.audioDefault = false; Prefs.save() }, { Text("فيديو") })
            FilterChip(Prefs.audioDefault, { Prefs.audioDefault = true; Prefs.save() }, { Text("صوت") })
        }
        Section("صيغة الصوت") {
            listOf("mp3", "m4a").forEach { f -> FilterChip(Prefs.audioFmt == f, { Prefs.audioFmt = f; Prefs.save() }, { Text(f.uppercase()) }) }
        }
        Section("أقصى جودة فيديو") {
            listOf(0 to "الأعلى", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p").forEach { (h, l) ->
                FilterChip(Prefs.maxH == h, { Prefs.maxH = h; Prefs.save() }, { Text(l) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("الوضع الداكن", Modifier.weight(1f))
            Switch(Prefs.dark, { Prefs.dark = it; Prefs.save() })
        }
        Spacer(Modifier.height(8.dp))
        Text("مكان الحفظ: التحميلات ‹ Sahab", fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(20.dp))
        GradientButton("تحديث محرّك التحميل") {
            scope.launch {
                status = "جاري التحديث..."
                status = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        YoutubeDL.getInstance().updateYoutubeDL(ctx)
                    }
                    "تم التحديث ✓"
                } catch (e: Exception) {
                    "فشل التحديث، تحقق من الإنترنت"
                }
            }
        }
        if (status.isNotEmpty()) Text(status, Modifier.padding(top = 8.dp), fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        Text("سحاب • الإصدار 1.0\nللاستخدام الشخصي والمحتوى المسموح بتحميله فقط.", fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
private fun Section(title: String, content: @Composable RowScope.() -> Unit) {
    Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
