@file:OptIn(ExperimentalMaterial3Api::class)
package Com.Sahab.Belal

import android.content.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

class Video(val url: String, val title: String, val img: String, val qualities: List<Int>)

val A = Color(0xFF5B5BD6)
val B = Color(0xFF35B8A6)
val Night = Color(0xFF17183A)

class Main : ComponentActivity() {
    private var shared by mutableStateOf("")
    private val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.load(this)
        take(intent)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContent { App() }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); take(i) }
    private fun take(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) shared = i.getStringExtra(Intent.EXTRA_TEXT) ?: ""
    }

    @Composable fun App() {
        var lang by remember { mutableStateOf(prefs.getString("lang", "") ?: "") }
        var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
        var splash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) { delay(2600); splash = false }
        val font = remember {
            if (assets.list("")?.contains("font.ttf") == true) FontFamily(Font("font.ttf", assets)) else FontFamily.Default
        }
        val t = Typography()
        fun TextStyle.f() = copy(fontFamily = font)
        val type = Typography(headlineSmall = t.headlineSmall.f(), titleLarge = t.titleLarge.f(),
            titleMedium = t.titleMedium.f(), bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(),
            bodySmall = t.bodySmall.f(), labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(),
            displayMedium = t.displayMedium.f())
        val colors = if (dark) darkColorScheme(primary = Color(0xFF9D9DF5), secondary = B, background = Color(0xFF101126), surface = Color(0xFF101126))
            else lightColorScheme(primary = A, secondary = B, background = Color(0xFFF5F5FC), surface = Color(0xFFF5F5FC))
        MaterialTheme(colorScheme = colors, typography = type) {
            CompositionLocalProvider(LocalLayoutDirection provides if (lang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Surface(Modifier.fillMaxSize()) {
                    Crossfade(if (splash) 0 else if (lang == "") 1 else 2, animationSpec = tween(700), label = "") { s ->
                        when (s) {
                            0 -> Intro { CircularProgressIndicator(color = Color.White) }
                            1 -> Intro {
                                listOf("ar" to "العربية", "ku" to "کوردی", "en" to "English").forEach { (k, n) ->
                                    Button({ prefs.edit().putString("lang", k).apply(); lang = k },
                                        Modifier.width(240.dp).padding(6.dp),
                                        colors = ButtonDefaults.buttonColors(Color.White, Night)) { Text(n) }
                                }
                            }
                            else -> Home(lang, dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Intro(content: @Composable ColumnScope.() -> Unit) {
        val move = rememberInfiniteTransition(label = "")
        val y by move.animateFloat(-12f, 12f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "")
        val glow by move.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "")
        Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Night, A, B))),
            Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.offset(y = y.dp), Alignment.Center) {
                Box(Modifier.size(170.dp).scale(glow).background(Color.White.copy(.14f), CircleShape))
                Icon(Icons.Rounded.CloudDownload, null, Modifier.size(100.dp), Color.White)
            }
            Spacer(Modifier.height(24.dp))
            Text("سحاب", color = Color.White, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black)
            Text("S A H A B", color = Color.White.copy(.7f))
            Spacer(Modifier.height(32.dp))
            content()
        }
    }

    @Composable fun Home(lang: String, dark: Boolean, setDark: (Boolean) -> Unit) {
        fun tr(ar: String, ku: String, en: String) = when (lang) { "ku" -> ku; "en" -> en; else -> ar }
        var tab by remember { mutableIntStateOf(0) }
        var link by remember { mutableStateOf("") }
        var video by remember { mutableStateOf<Video?>(null) }
        var q by remember { mutableIntStateOf(720) }
        var busy by remember { mutableStateOf(false) }
        var msg by remember { mutableStateOf("") }
        var wifi by remember { mutableStateOf(prefs.getString("wifi", "") == "1") }
        var json by remember { mutableStateOf(Store.json()) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) { while (true) { json = Store.json(); delay(700) } }
        LaunchedEffect(shared) {
            if (shared != "") { link = Regex("https?://\\S+").find(shared)?.value ?: shared; tab = 0; shared = "" }
        }
        BackHandler(tab != 0) { tab = 0 }

        fun url(): String? {
            val u = Regex("https?://\\S+").find(link)?.value
            val h = u?.let { Uri.parse(it).host } ?: ""
            val ok = Regex("(^|\\.)(youtube\\.com|youtu\\.be|facebook\\.com|fb\\.watch|instagram\\.com|tiktok\\.com|x\\.com|twitter\\.com)$").containsMatchIn(h)
            msg = if (ok) "" else tr("الرابط غير مدعوم", "بەستەرەکە پشتگیری ناکرێت", "Unsupported link")
            return if (ok) u else null
        }
        fun fetch() {
            val u = url() ?: return
            busy = true; video = null
            scope.launch {
                try {
                    val v = withContext(Dispatchers.IO) { Engine.init(applicationContext); YoutubeDL.getInstance().getInfo(u) }
                    val all = v.formats.orEmpty().filter { it.vcodec != "none" && it.height > 0 }
                    val best = all.filter { it.vcodec?.startsWith("avc") != false }.ifEmpty { all }
                    val list = best.map { if (it.width > 0) minOf(it.width, it.height) else it.height }.distinct().sortedDescending()
                    video = Video(u, v.title ?: "", v.thumbnail ?: "", list)
                    q = list.firstOrNull { it <= 720 } ?: list.lastOrNull() ?: 1080
                } catch (e: Exception) {
                    msg = reason(Engine.reason(e), lang)
                }
                busy = false
            }
        }
        fun start(audio: Boolean) {
            val v = video ?: return
            send("add", Store.add(v.url, audio, q.toString()))
            video = null; link = ""; tab = 1
        }

        val names = listOf(tr("الرئيسية", "سەرەکی", "Home"), tr("التحميلات", "دابەزاندنەکان", "Downloads"),
            tr("الإعدادات", "ڕێکخستنەکان", "Settings"), tr("الخصوصية", "تایبەتێتی", "Privacy"))
        val icons = listOf(Icons.Rounded.Home, Icons.Rounded.Download, Icons.Rounded.Settings, Icons.Rounded.Shield)
        Scaffold(bottomBar = {
            NavigationBar {
                names.forEachIndexed { i, n ->
                    NavigationBarItem(tab == i, { tab = i }, { Icon(icons[i], n) }, label = { Text(n, maxLines = 1) })
                }
            }
        }) { pad ->
            AnimatedContent(tab, Modifier.padding(pad), transitionSpec = {
                (slideInVertically(tween(350)) { it / 10 } + fadeIn(tween(350))) togetherWith fadeOut(tween(150))
            }, label = "") { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(A, B))).padding(24.dp)) {
                        Text(if (page == 0) "☁ سحاب" else names[page], color = Color.White,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    when (page) {
                        0 -> {
                            Panel {
                                OutlinedTextField(link, { link = it; video = null }, Modifier.fillMaxWidth(),
                                    placeholder = { Text("https://") }, singleLine = true, shape = RoundedCornerShape(16.dp),
                                    textStyle = TextStyle(textDirection = TextDirection.Ltr),
                                    trailingIcon = {
                                        IconButton({
                                            link = getSystemService(ClipboardManager::class.java).primaryClip
                                                ?.getItemAt(0)?.text?.toString() ?: ""
                                            video = null
                                        }) { Icon(Icons.Rounded.ContentPaste, null) }
                                    })
                                Button({ fetch() }, Modifier.fillMaxWidth(), enabled = !busy) {
                                    Text(tr("جلب الفيديو", "ڤیدیۆکە بهێنە", "Fetch video"))
                                }
                                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                if (msg != "") Text(msg, color = MaterialTheme.colorScheme.error)
                                Text(tr("حمّل فقط ما تملكه أو لديك إذن به.", "تەنها ئەوە دابەزێنە کە مۆڵەتت هەیە.",
                                    "Only download what you have permission to save."), style = MaterialTheme.typography.bodySmall)
                            }
                            video?.let { v ->
                                Panel {
                                    AsyncImage(v.img, null, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)),
                                        contentScale = ContentScale.Crop)
                                    Text(v.title, style = MaterialTheme.typography.titleMedium)
                                    Text(tr("الجودات المتوفرة", "کوالێتییە بەردەستەکان", "Available qualities"))
                                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                                        v.qualities.forEach { h -> FilterChip(q == h, { q = h }, { Text("${h}p") }) }
                                        if (v.qualities.isEmpty()) Text(tr("أفضل جودة", "باشترین کوالێتی", "Best quality"))
                                    }
                                    Button({ start(false) }, Modifier.fillMaxWidth()) { Text(tr("تحميل فيديو", "دابەزاندنی ڤیدیۆ", "Download video")) }
                                    FilledTonalButton({ start(true) }, Modifier.fillMaxWidth()) { Text(tr("تحميل صوت MP3", "دابەزاندنی دەنگ MP3", "Download MP3")) }
                                }
                            }
                        }
                        1 -> {
                            val arr = JSONArray(json)
                            val items = (arr.length() - 1 downTo 0).map { arr.getJSONObject(it) }.filter { it.getString("state") != "cancel" }
                            if (items.isEmpty()) Text(tr("لا توجد تحميلات", "هیچ دابەزاندنێک نییە", "No downloads yet"))
                            items.forEach { Item(it, lang) { json = Store.json() } }
                        }
                        2 -> Panel {
                            Toggle(tr("الوضع الليلي", "دۆخی شەو", "Dark mode"), dark, setDark)
                            Toggle(tr("التحميل عبر Wi-Fi فقط", "تەنها بە Wi-Fi", "Wi-Fi only"), wifi) {
                                wifi = it; prefs.edit().putString("wifi", if (it) "1" else "0").apply()
                            }
                            OutlinedButton({ Store.clear() }, Modifier.fillMaxWidth()) { Text(tr("مسح السجل", "سڕینەوەی مێژوو", "Clear history")) }
                            Text("Sahab 1.3")
                        }
                        else -> listOf(
                            tr("بياناتك", "زانیارییەکانت", "Your data") to tr("لا نجمع أي بيانات شخصية. لا حساب ولا إعلانات ولا تتبع.", "هیچ زانیارییەکی کەسی کۆناکەینەوە. هەژمار و ڕیکلام و شوێنکەوتن نییە.", "We collect no personal data. No account, ads or tracking."),
                            tr("التخزين", "هەڵگرتن", "Storage") to tr("الروابط والسجل والإعدادات تبقى على جهازك، والملفات في Download/Sahab.", "بەستەر و مێژوو و ڕێکخستنەکان لەسەر ئامێرەکەتن، فایلەکانیش لە Download/Sahab.", "Links, history and settings stay on your device. Files are in Download/Sahab."),
                            tr("الاتصال", "پەیوەندی", "Connections") to tr("يتصل التطبيق بالمنصة التي تختارها للتحميل، وبخادم تحديث أداة التحميل. لكل منها سياستها.", "ئەپەکە پەیوەندی بەو سەکۆیەوە دەکات کە هەڵیدەبژێریت و بە ڕاژەی نوێکردنەوەی ئامرازەکە. هەریەکە سیاسەتی خۆی هەیە.", "The app connects to the platform you choose and to the download engine’s update server. Each has its own policy."),
                            tr("الأذونات", "مۆڵەتەکان", "Permissions") to tr("الإنترنت وحالة الشبكة والإشعارات والعمل في الخلفية لإكمال التحميل.", "ئینتەرنێت، باری تۆڕ، ئاگادارکردنەوە و کارکردن لە پاشبنەما.", "Internet, network state, notifications and background work to finish downloads."),
                            tr("مسؤوليتك", "بەرپرسیارێتی تۆ", "Your responsibility") to tr("احترم حقوق أصحاب المحتوى وشروط المنصات.", "ڕێز لە مافی خاوەن ناوەڕۆک و مەرجی سەکۆکان بگرە.", "Respect creators’ rights and platform terms.")
                        ).forEach { (h, body) -> Panel { Text(h, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(body) } }
                    }
                }
            }
        }
    }

    @Composable fun Panel(content: @Composable ColumnScope.() -> Unit) {
        ElevatedCard(Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), Arrangement.spacedBy(12.dp), content = content)
        }
    }

    @Composable fun Toggle(name: String, on: Boolean, change: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f)); Switch(on, change)
        }
    }

    @Composable fun Item(x: JSONObject, lang: String, refresh: () -> Unit) {
        fun tr(ar: String, ku: String, en: String) = when (lang) { "ku" -> ku; "en" -> en; else -> ar }
        val id = x.getString("id")
        val state = x.getString("state")
        val pct = x.getInt("pct")
        val p by animateFloatAsState(pct / 100f, label = "")
        Panel {
            Text((if (x.getBoolean("audio")) "🎵 " else "🎬 ") + x.getString("name"), maxLines = 2)
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(8.dp))
            Text(when (state) {
                "run" -> tr("جارٍ التحميل", "دادەبەزێت", "Downloading")
                "wait" -> tr("جارٍ التحضير", "ئامادە دەکرێت", "Preparing")
                "pause" -> tr("متوقف", "وەستاوە", "Paused")
                "done" -> tr("اكتمل", "تەواو بوو", "Done")
                else -> reason(x.optString("err"), lang)
            } + " · $pct%")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                val active = state == "run" || state == "wait"
                if (active) TextButton({ send("pause", id) }) { Text(tr("إيقاف", "وەستان", "Pause")) }
                if (state == "pause" || state == "error") TextButton({ send("resume", id) }) { Text(tr("استئناف", "بەردەوامبوون", "Resume")) }
                if (state != "done") TextButton({ send("cancel", id) }) { Text(tr("إلغاء", "هەڵوەشاندنەوە", "Cancel")) }
                if (state == "done") {
                    TextButton({ open(x, false) }) { Text(tr("فتح", "کردنەوە", "Open")) }
                    TextButton({ open(x, true) }) { Text(tr("مشاركة", "هاوبەشکردن", "Share")) }
                }
                if (!active) TextButton({ Store.remove(id); refresh() }) { Text(tr("حذف", "سڕینەوە", "Remove")) }
            }
        }
    }

    private fun reason(e: String, lang: String): String {
        val i = when (lang) { "ku" -> 1; "en" -> 2; else -> 0 }
        return when (e) {
            "private" -> listOf("المحتوى خاص أو يتطلب تسجيل دخول", "ناوەڕۆکەکە تایبەتە", "Private or login required")
            "net" -> listOf("تحقق من الإنترنت", "ئینتەرنێتەکەت بپشکنە", "Check your internet")
            "space" -> listOf("لا توجد مساحة كافية", "بۆشایی نییە", "Not enough space")
            "wifi" -> listOf("اتصل بشبكة Wi-Fi", "بە Wi-Fi پەیوەست بە", "Connect to Wi-Fi")
            else -> listOf("فشل التحميل", "سەرکەوتوو نەبوو", "Failed")
        }[i]
    }

    private fun send(a: String, id: String) {
        startForegroundService(Intent(this, Dl::class.java).setAction(a).putExtra("id", id))
    }

    private fun open(x: JSONObject, share: Boolean) {
        val u = Uri.parse(x.optString("uri"))
        val type = contentResolver.getType(u) ?: "*/*"
        val i = if (share) Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, u)
                else Intent(Intent.ACTION_VIEW).setDataAndType(u, type)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(Intent.createChooser(i, null)) } catch (_: Exception) {}
    }
}
