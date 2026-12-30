package com.adminhub.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Panel(val id: String, val name: String, val url: String, val image: String?)

fun load(ctx: Context): List<Panel> {
    val s = ctx.getSharedPreferences("hub", 0).getString("panels", "[]") ?: "[]"
    val a = JSONArray(s)
    return (0 until a.length()).map {
        val o = a.getJSONObject(it)
        Panel(o.getString("id"), o.getString("name"), o.getString("url"), o.optString("image").ifEmpty { null })
    }
}

fun save(ctx: Context, list: List<Panel>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("image", it.image ?: "")) }
    ctx.getSharedPreferences("hub", 0).edit().putString("panels", a.toString()).apply()
}

fun copyImage(ctx: Context, uri: Uri): String? = try {
    val f = File(ctx.filesDir, "img_" + UUID.randomUUID() + ".jpg")
    ctx.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
    f.absolutePath
} catch (e: Exception) { null }

val Black = Color(0xFF000000)
val Panelbg = Color(0xFF050A06)
val Green = Color(0xFF00FF41)
val DimGreen = Color(0xFF0B5A1C)
val Muted = Color(0xFF3FAE5A)
val Red = Color(0xFFFF3B3B)
val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HackerTheme { App() } }
    }
}

@Composable
fun HackerTheme(content: @Composable () -> Unit) {
    val t = { s: Int -> TextStyle(fontFamily = Mono, fontSize = s.sp) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Green, onPrimary = Black, secondary = Green, background = Black,
            surface = Panelbg, onSurface = Green, onBackground = Green
        ),
        typography = Typography(
            headlineLarge = t(28), headlineMedium = t(24), titleLarge = t(20), titleMedium = t(16),
            titleSmall = t(14), bodyLarge = t(16), bodyMedium = t(14), bodySmall = t(12),
            labelLarge = t(14), labelMedium = t(12), labelSmall = t(11)
        ),
        content = content
    )
}

fun openLink(ctx: Context, url: String) {
    try {
        val tabs = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(
                CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(0xFF000000.toInt())
                    .setNavigationBarColor(0xFF000000.toInt())
                    .build()
            )
            .setShowTitle(true)
            .build()
        tabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        tabs.launchUrl(ctx, Uri.parse(url))
    } catch (e: Exception) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e2: Exception) {
            android.widget.Toast.makeText(ctx, "ERR: cannot open link", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun MatrixRain(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "rain")
        .animateFloat(0f, 1_000_000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t")
    val chars = "01ABCDEF<>/{}[]#\$%&*+=" 
    val paint = remember {
        Paint().apply { color = 0xFF00FF41.toInt(); textSize = 34f; typeface = Typeface.MONOSPACE; isAntiAlias = true }
    }
    Canvas(modifier) {
        val cw = 34f
        val cols = (size.width / cw).toInt()
        val sec = t.value / 1000f
        drawIntoCanvas { c ->
            for (col in 0 until cols) {
                val speed = 80f + (col * 37 % 140)
                val span = size.height + 500f
                val head = (sec * speed + col * 131f) % span
                for (j in 0..9) {
                    paint.alpha = (255 - j * 25).coerceAtLeast(0)
                    val idx = ((sec * 4).toInt() + col * 7 + j * 3) % chars.length
                    c.nativeCanvas.drawText(chars[idx].toString(), col * cw, head - j * cw, paint)
                }
            }
        }
    }
}

@Composable
fun Typed(text: String, size: Int = 22, color: Color = Green) {
    var n by remember(text) { mutableIntStateOf(0) }
    var cursor by remember { mutableStateOf(true) }
    LaunchedEffect(text) { n = 0; while (n < text.length) { delay(45); n++ } }
    LaunchedEffect(Unit) { while (true) { delay(500); cursor = !cursor } }
    Text(text.take(n) + if (cursor) "█" else " ", color = color, fontSize = size.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun App() {
    val ctx = LocalContext.current
    var panels by remember { mutableStateOf(load(ctx)) }
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Panel?>(null) }
    fun update(l: List<Panel>) { panels = l; save(ctx, l) }

    Scaffold(
        containerColor = Black,
        bottomBar = {
            NavigationBar(containerColor = Black, modifier = Modifier.border(1.dp, DimGreen)) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Green, selectedTextColor = Green, indicatorColor = DimGreen,
                    unselectedIconColor = Muted, unselectedTextColor = Muted
                )
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                    icon = { Text(">_", fontWeight = FontWeight.Bold) }, label = { Text("PANELS") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                    icon = { Text("#", fontWeight = FontWeight.Bold) }, label = { Text("CONFIG") })
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).background(Black)) {
            MatrixRain(Modifier.fillMaxSize().alpha(0.22f))
            if (tab == 0) HomeTab(panels) else SettingsTab(
                panels, editing,
                onEdit = { editing = it },
                onSave = { p ->
                    update(if (panels.any { it.id == p.id }) panels.map { if (it.id == p.id) p else it } else panels + p)
                    editing = null
                },
                onDelete = { p -> update(panels.filter { it.id != p.id }); if (editing?.id == p.id) editing = null }
            )
        }
    }
}

@Composable
fun Header(title: String, sub: String) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
        Typed(title)
        Spacer(Modifier.height(4.dp))
        Text(sub, color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun HomeTab(panels: List<Panel>) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var log by remember { mutableStateOf("") }
    Column {
        Header("root@moonwalker:~\$", "[${panels.size}] targets loaded")
        if (log.isNotEmpty()) Text(log, color = Green, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        if (panels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("> no targets found\n> open CONFIG to add one", color = Muted)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(panels, key = { it.id }) { p ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Panelbg.copy(alpha = 0.92f))
                            .border(1.dp, Green, RoundedCornerShape(6.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                log = "> access granted: ${p.name}"
                                openLink(ctx, p.url)
                            }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PanelImage(p.image, Modifier.size(80.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, DimGreen, RoundedCornerShape(4.dp)))
                        Spacer(Modifier.height(10.dp))
                        Text("[ ${p.name} ]", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, color = Green, fontSize = 14.sp)
                        Text("CONNECT", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Green, unfocusedBorderColor = DimGreen, cursorColor = Green,
    focusedTextColor = Green, unfocusedTextColor = Green,
    focusedLabelColor = Green, unfocusedLabelColor = Muted
)

@Composable
fun SettingsTab(panels: List<Panel>, editing: Panel?, onEdit: (Panel?) -> Unit, onSave: (Panel) -> Unit, onDelete: (Panel) -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var url by remember(editing) { mutableStateOf(editing?.url ?: "https://") }
    var img by remember(editing) { mutableStateOf(editing?.image) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) copyImage(ctx, u)?.let { img = it }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Header("config --add-target", if (editing == null) "register new panel" else "editing: ${editing.name}") }
        item {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .background(Panelbg.copy(alpha = 0.92f)).border(1.dp, Green, RoundedCornerShape(6.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp), colors = fieldColors())
                OutlinedTextField(url, { url = it }, label = { Text("admin_url") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(4.dp), colors = fieldColors())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PanelImage(img, Modifier.size(60.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, DimGreen, RoundedCornerShape(4.dp)))
                    Spacer(Modifier.width(14.dp))
                    OutlinedButton(onClick = { picker.launch("image/*") }, shape = RoundedCornerShape(4.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Green)) { Text("upload_icon") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (name.isNotBlank() && url.isNotBlank()) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val u = if (url.startsWith("http")) url.trim() else "https://" + url.trim()
                                onSave(Panel(editing?.id ?: UUID.randomUUID().toString(), name.trim(), u, img))
                                name = ""; url = "https://"; img = null
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Black)
                    ) { Text(if (editing == null) "./add" else "./save", fontWeight = FontWeight.Bold) }
                    if (editing != null) TextButton(onClick = { onEdit(null) }) { Text("cancel", color = Muted) }
                }
            }
        }
        item { Header("ls targets/", "tap edit or rm") }
        items(panels, key = { it.id }) { p ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                    .background(Panelbg.copy(alpha = 0.92f)).border(1.dp, DimGreen, RoundedCornerShape(6.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PanelImage(p.image, Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, fontWeight = FontWeight.Bold, color = Green, maxLines = 1)
                    Text(p.url, fontSize = 11.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { onEdit(p) }) { Text("edit") }
                TextButton(onClick = { onDelete(p) }) { Text("rm", color = Red) }
            }
        }
    }
}

@Composable
fun PanelImage(path: String?, modifier: Modifier) {
    val bmp = remember(path) { path?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() } }
    if (bmp != null) Image(bmp, null, modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(Color(0xFF031A0A)), contentAlignment = Alignment.Center) {
        Text(">_", color = Green, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}
