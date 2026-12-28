@file:OptIn(ExperimentalMaterial3Api::class)
package Com.Dovnix.Belal

import android.content.*
import android.net.Uri
import android.os.*
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import org.json.*

class Video(val url: String, val title: String, val img: String, val qualities: List<Int>)
val Navy = Color(0xFF050A1F)
val Panel = Color(0xFF131A38)
val Blue = Color(0xFF1677FF)
val Cyan = Color(0xFF2FD4FF)
val Purple = Color(0xFFB34DFF)
val Grad = Brush.horizontalGradient(listOf(Cyan, Blue, Purple))

class Main : ComponentActivity() {
    private var shared by mutableStateOf("")
    private val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }
    private var lang by mutableStateOf("")
    private fun tr(ar: String, ku: String, en: String) = when (lang) { "ku" -> ku; "en" -> en; else -> ar }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.load(this)
        lang = prefs.getString("lang", "") ?: ""
        take(intent)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContent { App() }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); take(i) }
    private fun take(i: Intent?) { if (i?.action == Intent.ACTION_SEND) shared = i.getStringExtra(Intent.EXTRA_TEXT) ?: "" }

    @Composable fun App() {
        var splash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) { delay(3600); splash = false }
        val font = remember { if (assets.list("")?.contains("font.ttf") == true) FontFamily(Font("font.ttf", assets)) else FontFamily.Default }
        val t = Typography()
        fun TextStyle.f() = copy(fontFamily = font)
        val type = Typography(titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), bodyLarge = t.bodyLarge.f(),
            bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(), labelLarge = t.labelLarge.f(), labelSmall = t.labelSmall.f(), displayMedium = t.displayMedium.f())
        MaterialTheme(darkColorScheme(primary = Color(0xFF7C8CFF), background = Navy, surface = Panel), typography = type) {
            CompositionLocalProvider(LocalLayoutDirection provides if (lang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Box(Modifier.fillMaxSize().background(Navy)) {
                    Waves()
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        Crossfade(if (splash) 0 else if (lang == "") 1 else 2, animationSpec = tween(600), label = "") {
                            when (it) {
                                0 -> Splash()
                                1 -> Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                                    Brand(200)
                                    Spacer(Modifier.height(32.dp))
                                    listOf("ar" to "العربية", "ku" to "کوردی", "en" to "English").forEach { (k, n) ->
                                        Glow(n, null) { prefs.edit().putString("lang", k).apply(); lang = k }
                                    }
                                }
                                else -> Screens()
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Waves() {
        val move = rememberInfiniteTransition(label = "")
        val t by move.animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "")
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            listOf(Triple(Blue, .24f, 1f), Triple(Purple, .29f, -1f), Triple(Cyan, .33f, .6f)).forEach { (c, y, d) ->
                val s = d * (t - .5f) * h * .07f
                val p = Path().apply {
                    moveTo(0f, h * y)
                    cubicTo(w * .3f, h * (y - .08f) + s, w * .6f, h * (y + .1f) - s, w, h * (y - .05f))
                    lineTo(w, h * (y + .02f))
                    cubicTo(w * .6f, h * (y + .14f) - s, w * .3f, h * (y - .04f) + s, 0f, h * (y + .05f))
                    close()
                }
                drawPath(p, Brush.horizontalGradient(listOf(c.copy(.45f), c.copy(.05f))))
            }
        }
    }

    @Composable fun Brand(logo: Int) {
        val move = rememberInfiniteTransition(label = "")
        val y by move.animateFloat(-7f, 7f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "")
        Image(painterResource(R.drawable.logo), "Dovnix", Modifier.size(logo.dp).offset(y = y.dp))
        Text(buildAnnotatedString { append("DOVNI"); withStyle(SpanStyle(Purple)) { append("X") } },
            style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        Text("Download Beyond Limits", color = Color(0xFF9AA3D0))
    }

    @Composable fun Glow(text: String, icon: ImageVector?, click: () -> Unit) {
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val zoom by animateFloatAsState(if (pressed) .94f else 1f, label = "")
        val x by rememberInfiniteTransition(label = "").animateFloat(0f, 1400f,
            infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse), label = "")
        val shine = Brush.linearGradient(listOf(Cyan, Blue, Purple), androidx.compose.ui.geometry.Offset(x - 700f, 0f),
            androidx.compose.ui.geometry.Offset(x, 120f))
        Row(Modifier.padding(6.dp).scale(zoom).fillMaxWidth(.85f).shadow(18.dp, CircleShape, spotColor = Purple).clip(CircleShape)
            .background(shine).clickable(source, null, onClick = click).padding(16.dp), Arrangement.Center, Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (icon != null) { Spacer(Modifier.width(10.dp)); Icon(icon, null) }
        }
    }

    @Composable fun Box2(mod: Modifier = Modifier.fillMaxWidth(), click: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
        Column(mod.clip(RoundedCornerShape(22.dp)).background(Panel.copy(.92f)).border(1.dp, Color.White.copy(.14f), RoundedCornerShape(22.dp))
            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(14.dp).animateContentSize(),
            Arrangement.spacedBy(8.dp), content = content)
    }

    @Composable fun Screens() {
        var link by remember { mutableStateOf("") }
        var video by remember { mutableStateOf<Video?>(null) }
        var busy by remember { mutableStateOf(false) }
        var msg by remember { mutableStateOf("") }
        var json by remember { mutableStateOf(Store.json()) }
        var play by remember { mutableStateOf<Uri?>(null) }
        var wifi by remember { mutableStateOf(prefs.getBoolean("wifi", false)) }
        val scope = rememberCoroutineScope()
        val pager = rememberPagerState { 4 }
        fun go(i: Int) { scope.launch { pager.animateScrollToPage(i) } }
        LaunchedEffect(Unit) { while (true) { json = Store.json(); delay(700) } }
        LaunchedEffect(shared) { if (shared != "") { link = Regex("https?://\\S+").find(shared)?.value ?: shared; go(0); shared = "" } }
        BackHandler(pager.currentPage != 0) { go(0) }

        fun fetch() {
            val u = Regex("https?://\\S+").find(link)?.value
            val host = u?.let { Uri.parse(it).host } ?: ""
            if (u == null || !Regex("(^|\\.)(youtube\\.com|youtu\\.be|facebook\\.com|fb\\.watch|instagram\\.com|tiktok\\.com|x\\.com|twitter\\.com)$").containsMatchIn(host)) {
                msg = tr("أدخل رابطاً مدعوماً", "بەستەرێکی پشتگیریکراو دابنێ", "Enter a supported link"); return
            }
            busy = true; msg = ""
            scope.launch {
                try {
                    val v = withContext(Dispatchers.IO) { Engine.init(applicationContext); YoutubeDL.getInstance().getInfo(u) }
                    val all = v.formats.orEmpty().filter { it.vcodec != "none" && it.height > 0 }
                    val best = all.filter { it.vcodec?.startsWith("avc") != false }.ifEmpty { all }
                    val list = best.map { if (it.width > 0) minOf(it.width, it.height) else it.height }.distinct().sortedDescending()
                    video = Video(u, v.title ?: "", v.thumbnail ?: "", list)
                } catch (e: Exception) {
                    msg = tr("تعذر جلب الفيديو. تحقق من الرابط والإنترنت، وقد يكون خاصاً.", "نەتوانرا ڤیدیۆکە بهێنرێت.", "Could not fetch. Check the link and internet; it may be private.")
                }
                busy = false
            }
        }

        val tabs = listOf(
            Icons.Rounded.Home to tr("الرئيسية", "سەرەکی", "Home"),
            Icons.Rounded.Download to tr("التحميلات", "دابەزاندنەکان", "Downloads"),
            Icons.Rounded.Settings to tr("الإعدادات", "ڕێکخستن", "Settings"),
            Icons.Rounded.Shield to tr("الخصوصية", "تایبەتێتی", "Privacy"))
        Scaffold(containerColor = Color.Transparent, contentColor = Color.White, bottomBar = { Dock(tabs, pager.currentPage) { go(it) } }) { pad ->
            HorizontalPager(pager, Modifier.fillMaxSize().padding(pad)) { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            when (page) {
                0 -> {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) {
                        Icon(Icons.Rounded.Movie, null, Modifier.align(Alignment.CenterStart).size(90.dp).rotate(-15f), Color.White.copy(.07f))
                        Icon(Icons.Rounded.DownloadForOffline, null, Modifier.align(Alignment.CenterEnd).size(100.dp), Color.White.copy(.07f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Brand(150) }
                    }
                    Stats(json)
                    Text(tr("حمّل من كل المنصات بسهولة وسرعة", "لە هەموو سەکۆکان بە ئاسانی و خێرایی دابەزێنە", "Download from your platforms, fast and easy"), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    TextField(link, { link = it }, Modifier.fillMaxWidth().border(3.dp, spin(), CircleShape), singleLine = true, shape = CircleShape,
                        placeholder = { Text(tr("أدخل رابط الفيديو أو الصوت هنا...", "بەستەرەکە لێرە دابنێ...", "Paste video or audio link...")) },
                        leadingIcon = { Icon(Icons.Rounded.Link, null) },
                        trailingIcon = { IconButton({ link = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() ?: "" }) { Icon(Icons.Rounded.ContentPaste, "paste") } },
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color(0xFFE9EDFC), unfocusedContainerColor = Color(0xFFE9EDFC),
                            focusedTextColor = Navy, unfocusedTextColor = Navy, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedLeadingIconColor = Navy, unfocusedLeadingIconColor = Navy, focusedTrailingIconColor = Navy, unfocusedTrailingIconColor = Navy))
                    Glow(tr("تحميل الآن", "ئێستا دابەزێنە", "Download now"), Icons.Rounded.Download) { if (!busy) fetch() }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (msg != "") Text(msg, color = Color(0xFFFF8A9B), textAlign = TextAlign.Center)
                    Box2 {
                        Text(tr("المنصات المدعومة", "سەکۆ پشتگیریکراوەکان", "Supported platforms"), fontWeight = FontWeight.Bold)
                        val logos = remember { assets.list("logos").orEmpty() }
                        listOf(
                            Triple("youtube", tr("يوتيوب", "یوتیوب", "YouTube"), Color(0xFFFF4D4D)),
                            Triple("facebook", tr("فيسبوك", "فەیسبووک", "Facebook"), Color(0xFF4C9BFF)),
                            Triple("instagram", tr("انستغرام", "ئینستاگرام", "Instagram"), Color(0xFFF062A6)),
                            Triple("tiktok", tr("تيك توك", "تیکتۆک", "TikTok"), Color(0xFF2FF3E0)),
                            Triple("x", tr("إكس (تويتر)", "ئێکس (تویتەر)", "X (Twitter)"), Color.White)
                        ).chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                row.forEach { (file, name, color) ->
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(color.copy(.12f))
                                        .border(1.dp, color.copy(.5f), RoundedCornerShape(14.dp)).padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        if ("$file.png" in logos) AsyncImage("file:///android_asset/logos/$file.png", null, Modifier.size(34.dp))
                                        Text(name, color = color, fontWeight = FontWeight.Black, maxLines = 1,
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        listOf(Triple(Icons.Rounded.Bolt, tr("تحميل سريع", "خێرا", "Fast"), Color(0xFFFFC24B)),
                            Triple(Icons.Rounded.VerifiedUser, tr("آمن وخاص", "پارێزراو", "Private"), Color(0xFF22D3B6)),
                            Triple(Icons.Rounded.SmartDisplay, tr("مشغل مدمج", "لێدەر", "Player"), Color(0xFFB9C4FF))).forEach { (ic, n, c) ->
                            Box2(Modifier.weight(1f), if (ic == Icons.Rounded.SmartDisplay) ({ go(1) }) else null) {
                                Icon(ic, null, Modifier.align(Alignment.CenterHorizontally).size(34.dp), c)
                                Text(n, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Box2(click = { go(3) }) { Row { Icon(Icons.Rounded.Shield, null, tint = Cyan); Spacer(Modifier.width(12.dp))
                        Text(tr("سياسة الخصوصية", "سیاسەتی تایبەتێتی", "Privacy Policy")) } }
                }
                1 -> {
                    Text(tr("التحميلات", "دابەزاندنەکان", "Downloads"), style = MaterialTheme.typography.titleLarge)
                    val a = JSONArray(json)
                    val items = (a.length() - 1 downTo 0).map { a.getJSONObject(it) }.filter { it.getString("state") != "cancel" }
                    if (items.isEmpty()) Text(tr("لا توجد تحميلات بعد", "هێشتا هیچ نییە", "No downloads yet"))
                    items.forEach { x -> Item(x, { play = it }) { json = Store.json() } }
                }
                2 -> {
                    Text(tr("الإعدادات", "ڕێکخستنەکان", "Settings"), style = MaterialTheme.typography.titleLarge)
                    Box2 {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("التحميل عبر Wi-Fi فقط", "تەنها بە Wi-Fi", "Wi-Fi only"), Modifier.weight(1f))
                            Switch(wifi, { wifi = it; prefs.edit().putBoolean("wifi", it).apply() })
                        }
                        TextButton({ Store.clear(); json = Store.json() }) { Text(tr("مسح السجل", "سڕینەوەی مێژوو", "Clear history")) }
                        Text("Dovnix 1.3")
                    }
                }
                else -> Policy()
            }
                }
            }
        }

        video?.let { v ->
            Quality(v, { video = null }) { audio, q -> send("add", Store.add(v.url, audio, q)); video = null; link = ""; go(1) }
        }
        play?.let { u ->
            Dialog({ play = null }) {
                AndroidView({ c -> VideoView(c).apply {
                    setVideoURI(u); setMediaController(MediaController(c).also { it.setAnchorView(this) })
                    setOnPreparedListener { start() }
                } }, Modifier.fillMaxWidth().height(420.dp))
            }
        }
    }

    @Composable fun Item(x: JSONObject, play: (Uri) -> Unit, refresh: () -> Unit) {
        val id = x.getString("id")
        val state = x.getString("state")
        val pct = x.getInt("pct")
        val p by animateFloatAsState(pct / 100f, label = "")
        Box2 {
            Text((if (x.getBoolean("audio")) "🎵 " else "🎬 ") + x.getString("name"), maxLines = 2)
            LinearProgressIndicator({ p }, Modifier.fillMaxWidth().height(7.dp))
            Text(when (state) {
                "run" -> tr("جارٍ التحميل", "دادەبەزێت", "Downloading")
                "wait" -> tr("جارٍ التحضير", "ئامادە دەکرێت", "Preparing")
                "pause" -> tr("متوقف", "وەستاوە", "Paused")
                "done" -> tr("اكتمل", "تەواو بوو", "Done")
                else -> tr("فشل التحميل", "سەرکەوتوو نەبوو", "Failed")
            } + " · $pct%")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                @Composable fun b(t: String, f: () -> Unit) = TextButton(f) { Text(t) }
                val active = state == "run" || state == "wait"
                if (active) b(tr("إيقاف", "وەستان", "Pause")) { send("pause", id) }
                if (state == "pause" || state == "error") b(tr("استئناف", "بەردەوامبوون", "Resume")) { send("resume", id) }
                if (state != "done") b(tr("إلغاء", "هەڵوەشاندنەوە", "Cancel")) { send("cancel", id) }
                else {
                    b(tr("تشغيل", "لێدان", "Play")) { play(Uri.parse(x.getString("uri"))) }
                    b(tr("مشاركة", "هاوبەشکردن", "Share")) {
                        val u = Uri.parse(x.getString("uri"))
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(contentResolver.getType(u) ?: "*/*")
                            .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
                    }
                }
                if (!active) b(tr("حذف", "سڕینەوە", "Remove")) { Store.remove(id); refresh() }
            }
        }
    }

    @Composable fun Policy() {
        Text(tr("سياسة الخصوصية", "سیاسەتی تایبەتێتی", "Privacy Policy"), style = MaterialTheme.typography.titleLarge)
        Text(tr("تاريخ السريان: 27 كانون الأول 2026", "بەرواری کارپێکردن: 2026/12/27", "Effective: 27 December 2026"))
        listOf(
            tr("البيانات التي نجمعها", "ئەو زانیاریانەی کۆیان دەکەینەوە", "Data we collect") to tr("لا يجمع المطور أي بيانات شخصية. لا حسابات ولا إعلانات ولا أدوات تحليل أو تتبع.", "گەشەپێدەر هیچ زانیارییەکی کەسی کۆناکاتەوە. هەژمار و ڕیکلام و شوێنکەوتن نییە.", "The developer collects no personal data. No accounts, ads, analytics or tracking."),
            tr("البيانات على جهازك", "زانیاری سەر ئامێرەکەت", "Data on your device") to tr("الروابط وسجل التحميل واللغة والإعدادات تُحفظ محلياً. يمكنك مسح السجل من الإعدادات، وحذف التطبيق يمسحها.", "بەستەر و مێژوو و ڕێکخستنەکان تەنها لەسەر ئامێرەکەتن و دەتوانیت بیانسڕیتەوە.", "Links, history, language and settings are stored locally. Clear history in Settings; uninstalling removes them."),
            tr("خدمات الطرف الثالث", "خزمەتگوزاری لایەنی سێیەم", "Third parties") to tr("عند المعاينة أو التحميل يتصل جهازك مباشرة بالمنصة المختارة، التي قد تستلم عنوان IP وفق سياستها. ويتصل بخادم تحديث أداة التحميل.", "کاتی دابەزاندن ئامێرەکەت ڕاستەوخۆ پەیوەندی بە سەکۆکەوە دەکات، کە لەوانەیە ناونیشانی IP وەربگرێت. هەروەها بە ڕاژەی نوێکردنەوە.", "Previewing or downloading connects your device directly to that platform, which may receive your IP address under its own policy. The app also contacts the download engine’s update server."),
            tr("الأذونات", "مۆڵەتەکان", "Permissions") to tr("الإنترنت وحالة الشبكة للتحميل، والإشعارات لعرض التقدم، والخدمة الأمامية لإكمال التحميل. تُحفظ الملفات في Download/Dovnix.", "ئینتەرنێت و باری تۆڕ و ئاگادارکردنەوە و کارکردن لە پاشبنەما. فایلەکان لە Download/Dovnix.", "Internet and network state to download, notifications for progress, a foreground service to finish downloads. Files are saved in Download/Dovnix."),
            tr("الأطفال", "منداڵان", "Children") to tr("التطبيق غير موجه للأطفال دون 13 عاماً.", "ئەپەکە بۆ منداڵانی خوار ١٣ ساڵ نییە.", "The app is not directed to children under 13."),
            tr("حقوق المحتوى", "مافی ناوەڕۆک", "Content rights") to tr("حمّل فقط ما تملكه أو لديك إذن به، والتزم بشروط المنصات.", "تەنها ئەوە دابەزێنە کە مۆڵەتت هەیە.", "Only download content you own or have permission to save, and follow platform terms."),
            tr("التغييرات", "گۆڕانکاری", "Changes") to tr("أي تحديث لهذه السياسة يظهر في هذه الصفحة بتاريخ جديد.", "هەر نوێکردنەوەیەک لێرە دەردەکەوێت.", "Updates appear on this page with a new date.")
        ).forEach { (h, body) -> Box2 { Text(h, fontWeight = FontWeight.Bold, color = Cyan); Text(body) } }
    }

    @Composable fun spin(): Brush {
        val x by rememberInfiniteTransition(label = "").animateFloat(0f, 1200f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "")
        return Brush.linearGradient(listOf(Cyan, Purple, Blue, Cyan), Offset(x, 0f), Offset(x + 600f, 200f), TileMode.Mirror)
    }

    @Composable fun Splash() {
        val move = rememberInfiniteTransition(label = "")
        val angle by move.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "")
        val pulse by move.animateFloat(.9f, 1.1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "")
        val enter = remember { Animatable(0f) }
        val load = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = .45f, stiffness = 120f)) }
        LaunchedEffect(Unit) { load.animateTo(1f, tween(3300)) }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Box(Modifier.size(300.dp), Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Brush.radialGradient(listOf(Blue.copy(.55f), Color.Transparent)), size.minDimension / 2 * pulse)
                        listOf(Cyan, Purple, Blue).forEachIndexed { i, c ->
                            val inset = 14.dp.toPx() + i * 16.dp.toPx()
                            drawArc(c, angle * (if (i == 1) -1 else 1) + i * 120, 100f + i * 30, false, Offset(inset, inset),
                                androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                        }
                        for (i in 0 until 14) {
                            val a = Math.toRadians((angle + i * 360.0 / 14))
                            val r = size.minDimension * (.47f + (i % 3) * .04f)
                            drawCircle(Color.White.copy(.3f + (i % 3) * .2f), 2.5.dp.toPx(),
                                Offset(center.x + r * kotlin.math.cos(a).toFloat(), center.y + r * kotlin.math.sin(a).toFloat()))
                        }
                    }
                    Image(painterResource(R.drawable.logo), null, Modifier.size(170.dp).scale(enter.value))
                }
                Spacer(Modifier.height(20.dp))
                Text("دوفنكس", style = MaterialTheme.typography.displayMedium.copy(brush = spin()), fontWeight = FontWeight.Black)
                Text("حمّل بلا حدود", color = Color(0xFFB9C4FF))
                Spacer(Modifier.height(48.dp))
                Box(Modifier.width(230.dp).height(8.dp).clip(CircleShape).background(Color.White.copy(.1f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(load.value).clip(CircleShape).background(Grad))
                }
                Spacer(Modifier.height(10.dp))
                Text((if (load.value < .5f) "جارٍ تجهيز المحرك" else "لحظات ونبدأ") + " · ${(load.value * 100).toInt()}٪",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    @Composable fun Stats(json: String) {
        val a = JSONArray(json)
        val states = (0 until a.length()).map { a.getJSONObject(it).getString("state") }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            listOf(tr("قيد التحميل", "دادەبەزێت", "Active") to states.count { it == "run" || it == "wait" },
                tr("مكتملة", "تەواوبوو", "Completed") to states.count { it == "done" }).forEach { (name, n) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Blue.copy(.35f), Purple.copy(.2f))))
                    .padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(n, label = "") { Text("$it", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black) }
                    Text(name, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    @Composable fun Dock(tabs: List<Pair<ImageVector, String>>, selected: Int, pick: (Int) -> Unit) {
        Row(Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth().shadow(20.dp, CircleShape, spotColor = Blue)
            .clip(CircleShape).background(Panel).padding(6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            tabs.forEachIndexed { i, (icon, name) ->
                val on = i == selected
                val w by animateFloatAsState(if (on) 2.2f else 1f, spring(dampingRatio = .6f), label = "")
                Row(Modifier.weight(w).clip(CircleShape).background(if (on) Grad else SolidColor(Color.Transparent))
                    .clickable { pick(i) }.padding(vertical = 13.dp), Arrangement.Center, Alignment.CenterVertically) {
                    Icon(icon, name)
                    if (on) { Spacer(Modifier.width(6.dp)); Text(name, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }

    @Composable fun Quality(v: Video, close: () -> Unit, start: (Boolean, Int) -> Unit) {
        val list = v.qualities.ifEmpty { listOf(1080) }
        var audio by remember { mutableStateOf(false) }
        var q by remember { mutableIntStateOf(list.firstOrNull { it <= 720 } ?: list.last()) }
        ModalBottomSheet(close, containerColor = Navy, contentColor = Color.White) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp), Arrangement.spacedBy(10.dp)) {
                Box(Modifier.clip(RoundedCornerShape(22.dp))) {
                    AsyncImage(v.img, null, Modifier.fillMaxWidth().height(180.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Text(v.title, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Navy))).padding(14.dp), maxLines = 2, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(Panel).padding(4.dp)) {
                    listOf(false to tr("فيديو", "ڤیدیۆ", "Video"), true to tr("صوت MP3", "دەنگ MP3", "MP3 audio")).forEach { (a, n) ->
                        Text(n, Modifier.weight(1f).clip(CircleShape).background(if (audio == a) Grad else SolidColor(Color.Transparent))
                            .clickable { audio = a }.padding(12.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    }
                }
                AnimatedContent(audio, label = "") { isAudio ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isAudio) Box2 { Text("🎵 " + tr("أفضل صوت متوفر بصيغة MP3", "باشترین دەنگ بە MP3", "Best available audio as MP3")) }
                        else list.forEach { h ->
                            val on = q == h
                            val zoom by animateFloatAsState(if (on) 1f else .96f, label = "")
                            Row(Modifier.fillMaxWidth().scale(zoom).clip(RoundedCornerShape(20.dp))
                                .background(if (on) Blue.copy(.22f) else Panel)
                                .border(if (on) 2.dp else 1.dp, if (on) Grad else SolidColor(Color.White.copy(.1f)), RoundedCornerShape(20.dp))
                                .clickable { q = h }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (h >= 720) Icons.Rounded.Hd else Icons.Rounded.Sd, null, Modifier.size(30.dp), Cyan)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${h}p", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                                    Text(when {
                                        h >= 1080 -> tr("دقة عالية جداً · حجم أكبر", "کوالێتی زۆر بەرز", "Full HD · larger file")
                                        h >= 720 -> tr("دقة عالية · متوازنة", "کوالێتی بەرز", "HD · balanced")
                                        else -> tr("توفر الإنترنت", "کەمتر ئینتەرنێت", "Saves data")
                                    }, style = MaterialTheme.typography.bodySmall, color = Color(0xFF9AA3D0))
                                }
                                if (on) Icon(Icons.Rounded.CheckCircle, null, tint = Cyan)
                            }
                        }
                    }
                }
                Glow(tr("ابدأ التحميل", "دەست پێ بکە", "Start download"), Icons.Rounded.Download) { start(audio, q) }
            }
        }
    }

    private fun send(a: String, id: String) { startForegroundService(Intent(this, Dl::class.java).setAction(a).putExtra("id", id)) }
}
