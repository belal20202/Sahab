package com.sahab.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ================= قسم التحميلات =================
@Composable
fun DownloadsScreen() {
    val doneCount = Dl.items.count { it.state == St.DONE }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("التحميلات", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (doneCount > 0) TextButton(onClick = { Dl.clearDone() }) { Text("مسح المكتملة") }
        }
        Spacer(Modifier.height(8.dp))
        if (Dl.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, null, Modifier.size(64.dp), tint = Color.Gray)
                    Spacer(Modifier.height(10.dp))
                    Text("لا توجد تحميلات بعد", color = Color.Gray)
                    Text("الملفات تُحفظ في التحميلات ‹ Sahab", color = Color.Gray, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(Dl.items, key = { it.id }) { d -> DlCard(d) }
            }
        }
    }
}

private fun openFile(ctx: Context, d: DlItem) {
    val u = d.uri ?: return
    try {
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(u), if (d.audio) "audio/*" else "video/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    } catch (e: Exception) {
        Toast.makeText(ctx, "تعذّر فتح الملف", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun DlCard(d: DlItem) {
    val ctx = LocalContext.current
    val pct = (d.progress * 100).toInt()
    val tag = if (d.audio) d.audioFmt.uppercase() else if (d.quality > 0) "MP4 • " + d.quality + "p" else "MP4"
    val stateText = when (d.state) {
        St.QUEUED -> "في الانتظار"
        St.RUNNING -> if (d.progress >= 0.99f) "جاري المعالجة..." else pct.toString() + "%"
        St.PAUSED -> "متوقف مؤقتاً • " + pct + "%"
        St.DONE -> "تم التحميل ✓"
        St.FAILED -> "فشل التحميل"
    }
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(d.thumb, null, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.title, maxLines = 2, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(tag + " • " + stateText, fontSize = 12.sp, color = if (d.state == St.FAILED) MaterialTheme.colorScheme.error else Color.Gray)
                }
            }
            if (d.state == St.RUNNING || d.state == St.PAUSED || d.state == St.QUEUED) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { d.progress }, color = Cyan, modifier = Modifier.fillMaxWidth().clip(CircleShape))
            }
            if (d.state == St.FAILED && d.error.isNotEmpty()) {
                Text(d.error, fontSize = 11.sp, color = Color.Gray, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (d.state) {
                    St.RUNNING, St.QUEUED -> {
                        IconButton(onClick = { Dl.pause(d) }) { Icon(Icons.Default.Pause, null) }
                        IconButton(onClick = { Dl.remove(d) }) { Icon(Icons.Default.Close, null) }
                    }
                    St.PAUSED, St.FAILED -> {
                        IconButton(onClick = { Dl.resume(d) }) { Icon(Icons.Default.PlayArrow, null, tint = Cyan) }
                        IconButton(onClick = { Dl.remove(d) }) { Icon(Icons.Default.Delete, null) }
                    }
                    St.DONE -> {
                        if (d.uri != null) IconButton(onClick = { openFile(ctx, d) }) { Icon(Icons.Default.PlayCircle, null, tint = Cyan) }
                        IconButton(onClick = { Dl.remove(d) }) { Icon(Icons.Default.Delete, null) }
                    }
                }
            }
        }
    }
}

// ================= الإعدادات =================
@Composable
fun SettingsScreen(openPrivacy: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp).verticalScroll(rememberScrollState())) {
        Text("الإعدادات", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(12.dp))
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
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("صوت عند اكتمال التحميل", Modifier.weight(1f))
            Switch(Prefs.sound, { Prefs.sound = it; Prefs.save(); if (it) Chime.play() })
        }
        Spacer(Modifier.height(4.dp))
        Text("مكان الحفظ: التحميلات ‹ Sahab", fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = openPrivacy).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, null, tint = Purple)
            Spacer(Modifier.width(12.dp))
            Text("سياسة الخصوصية", Modifier.weight(1f))
            Icon(Icons.Default.KeyboardArrowLeft, null)
        }
        Spacer(Modifier.height(12.dp))
        GradientButton("تحديث محرّك التحميل") {
            scope.launch {
                status = "جاري التحديث..."
                status = try {
                    withContext(Dispatchers.IO) { YoutubeDL.getInstance().updateYoutubeDL(ctx) }
                    "تم التحديث ✓"
                } catch (e: Exception) {
                    "فشل التحديث، تحقق من الإنترنت"
                }
            }
        }
        if (status.isNotEmpty()) Text(status, Modifier.padding(top = 8.dp), fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MadeInIraq() }
        Spacer(Modifier.height(12.dp))
        Text(
            "سحاب • الإصدار 1.1\nللاستخدام الشخصي والمحتوى المسموح بتحميله فقط.",
            fontSize = 12.sp, color = Color.Gray, modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Section(title: String, content: @Composable RowScope.() -> Unit) {
    Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

// ================= سياسة الخصوصية =================
private val POLICY = listOf(
    "مقدمة" to "تطبيق «سحاب» أداة مجانية لتحميل الفيديو والصوت من المنصات العامة. تشرح هذه السياسة بوضوح كيف يتعامل التطبيق مع بياناتك. باختصار: التطبيق لا يجمع أي بيانات عنك، ولا يرسل أي شيء إلى المطور أو إلى أي جهة أخرى.",
    "ما الذي لا نجمعه" to "• لا توجد حسابات ولا تسجيل دخول.\n• لا نطلب ولا نخزّن اسمك أو بريدك أو رقم هاتفك.\n• لا نجمع موقعك الجغرافي ولا معرّفات جهازك.\n• لا توجد إعلانات ولا أدوات تحليلات أو تتبع.\n• لا نشارك أو نبيع أي معلومات لأي طرف ثالث.",
    "ما الذي يُخزَّن على جهازك فقط" to "• إعداداتك داخل التطبيق (النوع الافتراضي، صيغة الصوت، أقصى جودة، الوضع الداكن، صوت الإنتهاء).\n• قائمة التحميلات (عنوان الفيديو والرابط وحالة التحميل) لتتمكن من استئناف التحميلات المتوقفة.\n• ملفات تحميل مؤقتة لحين اكتمال التحميل.\nكل هذه البيانات تبقى على هاتفك ولا تغادره، وتُحذف عند حذف التطبيق أو مسح بياناته أو حذف العنصر من قسم التحميلات.",
    "الاتصال بالإنترنت" to "• عند لصق رابط وتحليله، يتصل جهازك مباشرة بالمنصة صاحبة الرابط (مثل يوتيوب أو فيسبوك أو انستغرام أو تيك توك) لقراءة معلومات الفيديو وتنزيله. لا يمر ذلك عبر أي خادم تابع للتطبيق، إذ لا توجد لدينا خوادم أصلاً.\n• قد تسجّل تلك المنصات عنوان الـIP كما في أي زيارة عادية، وتخضع لسياساتها الخاصة.\n• عند الضغط على «تحديث محرّك التحميل» يتصل التطبيق بمصدر تحديثات المحرّك مفتوح المصدر لتنزيل نسخة أحدث، دون إرسال أي بيانات شخصية.",
    "الأذونات التي يطلبها التطبيق" to "• الإنترنت: لتحليل الروابط وتنزيل الملفات.\n• الإشعارات: لإظهار تقدّم التحميل واكتماله أعلى الشاشة.\n• خدمة التحميل في المقدّمة: لاستمرار التحميل عند مغادرة التطبيق مؤقتاً.\n• التخزين: يُطلب على أندرويد 9 وما دونه فقط لحفظ الملفات في مجلد التحميلات.\nلا يطلب التطبيق الكاميرا ولا الميكروفون ولا الموقع ولا جهات الاتصال ولا الرسائل.",
    "مكان حفظ الملفات" to "تُحفظ جميع الملفات في مجلد التحميلات على هاتفك داخل مجلد باسم Sahab، وتتحكم أنت بها بالكامل: يمكنك فتحها أو نقلها أو حذفها في أي وقت.",
    "التحميل المتوقف" to "عند إغلاق التطبيق أثناء التحميل يتوقف التحميل مؤقتاً ويُحفظ ما تم تنزيله على جهازك لتتمكن من استئنافه لاحقاً من قسم التحميلات.",
    "المكونات مفتوحة المصدر" to "يعتمد التطبيق على مكتبات مفتوحة المصدر مثل yt-dlp وFFmpeg، وتعمل بالكامل على جهازك لمعالجة الروابط والملفات.",
    "حقوق الملكية والمسؤولية" to "• حمّل فقط المحتوى الذي تملكه أو الذي يُسمح لك بتنزيله.\n• احترم شروط استخدام المنصات وحقوق المؤلفين والقوانين المعمول بها في بلدك.\n• المستخدم وحده مسؤول عن استخدامه للتطبيق وعن المحتوى الذي يحمّله.\n• التطبيق غير تابع لأي منصة ولا مرتبط بها.",
    "الأطفال" to "لا يجمع التطبيق بيانات من أي مستخدم، بمن فيهم الأطفال.",
    "الأمان" to "بما أن بياناتك لا تغادر جهازك عبر التطبيق، فلا توجد قاعدة بيانات لدينا يمكن اختراقها. ننصحك بتنزيل التطبيق من مصدر موثوق فقط.",
    "التغييرات على هذه السياسة" to "إذا تغيّرت هذه السياسة فسيظهر النص المحدّث داخل هذه الصفحة في الإصدارات الجديدة من التطبيق، وتاريخ آخر تحديث مذكور في أعلاها.",
    "موافقتك" to "باستخدامك التطبيق فإنك توافق على هذه السياسة."
)

@Composable
fun PrivacyScreen(back: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Default.ArrowForward, null) }
            Text("سياسة الخصوصية", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("آخر تحديث: ديسمبر 2026", fontSize = 12.sp, color = Color.Gray)
            for ((title, body) in POLICY) {
                Spacer(Modifier.height(18.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Purple)
                Spacer(Modifier.height(6.dp))
                Text(body, fontSize = 14.sp, lineHeight = 24.sp)
            }
            Spacer(Modifier.height(28.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MadeInIraq() }
            Spacer(Modifier.height(24.dp))
        }
    }
}
