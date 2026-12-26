package Com.Sahab.Belal

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.sin

@Composable fun wave(ms: Int): State<Float> = rememberInfiniteTransition(label = "")
    .animateFloat(0f, 6.2832f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "")

@Composable fun Header(title: String) {
    val t by wave(3000)
    val x = t * 160f
    val brush = Brush.linearGradient(listOf(Color.White, Color(0xFFA8FFF0), Color.White),
        Offset(x, 0f), Offset(x + 500f, 0f), TileMode.Mirror)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(listOf(A, B))).padding(24.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CloudDownload, null, Modifier.offset(y = (sin(t) * 6).dp).size(48.dp), Color.White)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall.copy(brush = brush), fontWeight = FontWeight.Black)
    }
}

@Composable fun MadeInIraq(textColor: Color) {
    val t by wave(1600)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(90.dp, 54.dp)) {
            val strip = size.width / 45
            val h = size.height * .8f / 3
            for (i in 0 until 45) {
                val y = size.height * .1f + sin(i * .18f - t) * size.height * .09f * (i / 45f)
                listOf(Color(0xFFCE1126), Color.White, Color.Black).forEachIndexed { r, c ->
                    drawRect(c, Offset(i * strip, y + r * h), Size(strip + 1, h + 1))
                }
            }
        }
        Text("صنع في العراق", color = textColor, fontWeight = FontWeight.Bold)
    }
}

@Composable fun Platforms() {
    val t by wave(2400)
    val logos = LocalContext.current.assets.list("logos").orEmpty()
    val items = listOf("YouTube" to Icons.Rounded.PlayArrow, "Facebook" to Icons.Rounded.Group,
        "Instagram" to Icons.Rounded.Image, "TikTok" to Icons.Rounded.MusicNote, "X" to Icons.Rounded.Forum)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
        Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, (name, icon) ->
            ElevatedCard(Modifier.offset(y = (sin(t + i) * 4).dp), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.width(78.dp).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val file = name.lowercase() + ".png"
                    if (file in logos) AsyncImage("file:///android_asset/logos/$file", name, Modifier.size(32.dp))
                    else Icon(icon, null, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
                    Text(name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
