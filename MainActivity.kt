package com.glass768.os

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppItem(val label: String, val pkg: String)
class Theme(val name: String, val accent: Color, val top: Color, val bottom: Color)
class Wall(val name: String, val colors: List<Color>)

// Recreated palette: names match the old themes, exact colours could not be recovered.
val themes = listOf(
    Theme("Ruby", Color(0xFFFF4D6D), Color(0xFF2B0711), Color(0xFF0A0206)),
    Theme("Sapphire", Color(0xFF4D8DFF), Color(0xFF071A33), Color(0xFF02060F)),
    Theme("Emerald", Color(0xFF2EE6A6), Color(0xFF062A20), Color(0xFF020D0A)),
    Theme("Amethyst", Color(0xFFB36BFF), Color(0xFF1E0A33), Color(0xFF07020F)),
    Theme("Champagne", Color(0xFFF2D49B), Color(0xFF2A2112), Color(0xFF0C0904)),
    Theme("Graphite", Color(0xFFC9D1DB), Color(0xFF1B2028), Color(0xFF07090C))
)
val walls = listOf(
    Wall("Aurora", listOf(Color(0xFF0B3B3A), Color(0xFF123A6B), Color(0xFF1C0B3A))),
    Wall("Midnight", listOf(Color(0xFF05070F), Color(0xFF0B1330))),
    Wall("Dusk", listOf(Color(0xFF3A1230), Color(0xFF14091F))),
    Wall("Ocean", listOf(Color(0xFF05324A), Color(0xFF02101C))),
    Wall("Obsidian", listOf(Color(0xFF1A1C20), Color(0xFF050506)))
)

class Store(c: Context) {
    private val p = c.getSharedPreferences("glass768", Context.MODE_PRIVATE)
    val theme = mutableIntStateOf(p.getInt("theme", 0))
    val style = mutableIntStateOf(p.getInt("style", 1))
    val size = mutableFloatStateOf(p.getFloat("size", 56f))
    val glass = mutableFloatStateOf(p.getFloat("glass", 0.14f))
    val h24 = mutableStateOf(p.getBoolean("h24", false))
    val secs = mutableStateOf(p.getBoolean("secs", false))
    val wall = mutableIntStateOf(p.getInt("wall", -1))
    val folders = mutableStateOf(readFolders(p.getString("folders", "{}") ?: "{}"))
    val recents = mutableStateOf((p.getString("recents", "") ?: "").split(",").filter { it.isNotBlank() })

    fun save() {
        val o = JSONObject()
        folders.value.forEach { (k, v) -> o.put(k, JSONArray(v)) }
        p.edit().putInt("theme", theme.intValue).putInt("style", style.intValue)
            .putFloat("size", size.floatValue).putFloat("glass", glass.floatValue)
            .putBoolean("h24", h24.value).putBoolean("secs", secs.value)
            .putInt("wall", wall.intValue).putString("folders", o.toString())
            .putString("recents", recents.value.joinToString(",")).apply()
    }
}

private fun readFolders(s: String): Map<String, List<String>> = runCatching {
    val o = JSONObject(s)
    o.keys().asSequence().associateWith { k ->
        val a = o.getJSONArray(k)
        List(a.length()) { a.getString(it) }
    }
}.getOrDefault(emptyMap())

fun Store.addTo(name: String, pkg: String) {
    val m = folders.value.mapValues { (_, v) -> v - pkg }.toMutableMap()
    m[name] = (m[name] ?: emptyList()) + pkg
    folders.value = m.filterValues { it.isNotEmpty() }
    save()
}

fun Store.removeFrom(pkg: String) {
    folders.value = folders.value.mapValues { (_, v) -> v - pkg }.filterValues { it.isNotEmpty() }
    save()
}

fun launchApp(c: Context, pkg: String, st: Store) {
    c.packageManager.getLaunchIntentForPackage(pkg)?.let {
        runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        st.recents.value = (listOf(pkg) + st.recents.value.filter { x -> x != pkg }).take(6)
        st.save()
    }
}

fun Modifier.glass(a: Float, r: Dp = 22.dp): Modifier = this
    .clip(RoundedCornerShape(r))
    .background(Brush.linearGradient(listOf(Color.White.copy(a + 0.10f), Color.White.copy(a * 0.5f))))
    .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(0.45f), Color.White.copy(0.05f))), RoundedCornerShape(r))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Launcher() }
    }
}

@Composable
fun Launcher() {
    val ctx = LocalContext.current
    val st = remember { Store(ctx) }
    val th = themes[st.theme.intValue]
    var apps by remember { mutableStateOf(emptyList<AppItem>()) }
    val icons = remember { mutableStateMapOf<String, ImageBitmap>() }
    var screen by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<AppItem?>(null) }
    var folder by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                .distinctBy { it.pkg }.filter { it.pkg != ctx.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }
    LaunchedEffect(apps) {
        withContext(Dispatchers.Default) {
            val pm = ctx.packageManager
            apps.forEach { a ->
                if (!icons.containsKey(a.pkg)) runCatching {
                    icons[a.pkg] = pm.getApplicationIcon(a.pkg).toBitmap(112, 112).asImageBitmap()
                }
            }
        }
    }
    BackHandler(enabled = screen != 0) { screen = if (screen == 3) 2 else 0 }

    val open: (AppItem) -> Unit = { a -> query = ""; launchApp(ctx, a.pkg, st) }
    val longp: (AppItem) -> Unit = { a -> menu = a }

    MaterialTheme(colorScheme = darkColorScheme(primary = th.accent)) {
        Box(Modifier.fillMaxSize()) {
            val colors = if (st.wall.intValue in walls.indices) walls[st.wall.intValue].colors else listOf(th.top, th.bottom)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(th.accent.copy(0.22f), Color.Transparent), center = Offset(300f, 300f), radius = 900f)))
            AnimatedContent(
                targetState = screen,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220))) togetherWith fadeOut(tween(120)) },
                label = "nav"
            ) { s ->
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                    when (s) {
                        0 -> HomeScreen(st, th, apps, icons, { screen = it }, open, longp)
                        1 -> DrawerScreen(st, th, apps, icons, query, { query = it }, open, longp) { folder = it }
                        2 -> SettingsScreen(st, th) { screen = it }
                        3 -> WallpaperScreen(st, th)
                        else -> ClockScreen(st, th) { screen = 0 }
                    }
                }
            }
        }
        menu?.let { a ->
            var newName by remember(a) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { menu = null },
                confirmButton = { TextButton(onClick = { menu = null }) { Text("Close") } },
                title = { Text(a.label) },
                text = {
                    Column {
                        st.folders.value.keys.forEach { n -> TextButton(onClick = { st.addTo(n, a.pkg); menu = null }) { Text("Add to $n") } }
                        OutlinedTextField(newName, { newName = it }, singleLine = true, label = { Text("New folder name") })
                        TextButton(onClick = { if (newName.isNotBlank()) { st.addTo(newName.trim(), a.pkg); menu = null } }) { Text("Create folder") }
                        if (st.folders.value.values.any { a.pkg in it }) TextButton(onClick = { st.removeFrom(a.pkg); menu = null }) { Text("Remove from folder") }
                    }
                }
            )
        }
        folder?.let { n ->
            val list = (st.folders.value[n] ?: emptyList()).mapNotNull { p -> apps.firstOrNull { it.pkg == p } }
            AlertDialog(
                onDismissRequest = { folder = null },
                confirmButton = { TextButton(onClick = { folder = null }) { Text("Close") } },
                title = { Text(n) },
                text = {
                    LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 320.dp)) {
                        items(list, key = { it.pkg }) { a ->
                            AppCell(a, icons, st, th, Modifier.fillMaxWidth(), { folder = null; launchApp(ctx, a.pkg, st) }, { menu = a; folder = null })
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun ClockText(st: Store, size: TextUnit, color: Color) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val secs = st.secs.value
    LaunchedEffect(secs) { while (true) { now = System.currentTimeMillis(); delay(if (secs) 1000L else 10_000L) } }
    val f = (if (st.h24.value) "HH:mm" else "h:mm") + (if (secs) ":ss" else "")
    Text(SimpleDateFormat(f, Locale.getDefault()).format(Date(now)), color = color, fontSize = size, fontWeight = FontWeight.Light)
}

@Composable
fun HomeScreen(st: Store, th: Theme, apps: List<AppItem>, icons: Map<String, ImageBitmap>, go: (Int) -> Unit, open: (AppItem) -> Unit, longp: (AppItem) -> Unit) {
    val hr = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greet = if (hr < 12) "Good morning" else if (hr < 18) "Good afternoon" else "Good evening"
    val recents = st.recents.value.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }
    Column(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { go(4) }, onLongPress = { go(2) }) }
            .pointerInput(Unit) {
                var d = 0f
                detectVerticalDragGestures(onDragStart = { d = 0f }, onDragEnd = { if (d < -80f) go(1) }, onVerticalDrag = { _, dy -> d += dy })
            }
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(36.dp))
        Text(greet, color = th.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.clickable { go(4) }) { ClockText(st, 64.sp, Color.White) }
        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), color = Color.White.copy(0.7f), fontSize = 16.sp)
        Spacer(Modifier.height(28.dp))
        Row(Modifier.fillMaxWidth().glass(st.glass.floatValue).clickable { go(1) }.padding(16.dp)) {
            Text("⌕  Search apps", color = Color.White.copy(0.7f))
        }
        Spacer(Modifier.height(24.dp))
        if (recents.isNotEmpty()) {
            Text("RECENT", color = th.accent, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LazyRow(Modifier.glass(st.glass.floatValue).padding(8.dp)) {
                items(recents, key = { it.pkg }) { a -> AppCell(a, icons, st, th, Modifier.width(78.dp), { open(a) }, { longp(a) }) }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            Chip("All apps", false, th) { go(1) }
            Chip("Settings", false, th) { go(2) }
        }
        Spacer(Modifier.height(8.dp))
        Text("Swipe up for all apps", color = Color.White.copy(0.4f), fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
fun DrawerScreen(
    st: Store, th: Theme, apps: List<AppItem>, icons: Map<String, ImageBitmap>, query: String, setQuery: (String) -> Unit,
    open: (AppItem) -> Unit, longp: (AppItem) -> Unit, openFolder: (String) -> Unit
) {
    val inFolders = st.folders.value.values.flatten().toSet()
    val shown = if (query.isBlank()) apps.filter { it.pkg !in inFolders } else apps.filter { it.label.contains(query.trim(), true) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        TextField(
            query, setQuery, Modifier.fillMaxWidth().glass(st.glass.floatValue), singleLine = true,
            placeholder = { Text("Search apps", color = Color.White.copy(0.5f)) },
            trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { setQuery("") }) { Text("✕", color = Color.White) } },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = th.accent
            )
        )
        if (query.isBlank() && st.folders.value.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(st.folders.value.keys.toList()) { n -> Chip("$n (${st.folders.value[n]?.size ?: 0})", false, th) { openFolder(n) } }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(GridCells.Adaptive((st.size.floatValue + 28f).dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(shown, key = { it.pkg }) { a -> AppCell(a, icons, st, th, Modifier.fillMaxWidth(), { open(a) }, { longp(a) }) }
        }
    }
}

@Composable
fun SettingsScreen(st: Store, th: Theme, go: (Int) -> Unit) {
    val sliderColors = SliderDefaults.colors(thumbColor = th.accent, activeTrackColor = th.accent)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Settings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Label("THEME", th)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(themes.size) { i -> Chip(themes[i].name, st.theme.intValue == i, th) { st.theme.intValue = i; st.save() } }
        }
        Label("ICON STYLE", th)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Original", "Glass Tint", "Mono").forEachIndexed { i, n -> Chip(n, st.style.intValue == i, th) { st.style.intValue = i; st.save() } }
        }
        Label("ICON SIZE  ${st.size.floatValue.toInt()}dp", th)
        Slider(st.size.floatValue, { st.size.floatValue = it }, valueRange = 40f..72f, onValueChangeFinished = { st.save() }, colors = sliderColors)
        Label("GLASS TRANSPARENCY", th)
        Slider(st.glass.floatValue, { st.glass.floatValue = it }, valueRange = 0.04f..0.35f, onValueChangeFinished = { st.save() }, colors = sliderColors)
        Label("CLOCK", th)
        SwitchRow("24-hour time", st.h24.value, th) { st.h24.value = it; st.save() }
        SwitchRow("Show seconds", st.secs.value, th) { st.secs.value = it; st.save() }
        Spacer(Modifier.height(16.dp))
        Chip("Open Wallpaper Studio", false, th) { go(3) }
    }
}

@Composable
fun WallpaperScreen(st: Store, th: Theme) {
    val names = listOf("Match theme") + walls.map { it.name }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Wallpaper Studio", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(names.size) { i ->
                val idx = i - 1
                val colors = if (idx < 0) listOf(th.top, th.bottom) else walls[idx].colors
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(colors))
                        .border(2.dp, if (st.wall.intValue == idx) th.accent else Color.White.copy(0.2f), RoundedCornerShape(20.dp))
                        .clickable { st.wall.intValue = idx; st.save() },
                    contentAlignment = Alignment.BottomStart
                ) { Text(names[i], Modifier.padding(12.dp), color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun ClockScreen(st: Store, th: Theme, close: () -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ClockText(st, 96.sp, th.accent)
            Text(SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date()), color = Color.White.copy(0.8f), fontSize = 18.sp)
            Spacer(Modifier.height(24.dp))
            Text("Tap to close", color = Color.White.copy(0.4f), fontSize = 12.sp)
        }
    }
}

@Composable
fun Label(text: String, th: Theme) {
    Text(text, color = th.accent, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
}

@Composable
fun SwitchRow(text: String, on: Boolean, th: Theme, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, modifier = Modifier.weight(1f))
        Switch(on, set, colors = SwitchDefaults.colors(checkedTrackColor = th.accent))
    }
}

@Composable
fun Chip(text: String, on: Boolean, th: Theme, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (on) th.accent.copy(0.35f) else Color.White.copy(0.08f))
            .border(1.dp, if (on) th.accent else Color.White.copy(0.2f), RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp)
    ) { Text(text, color = Color.White, fontSize = 13.sp) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tile(modifier: Modifier = Modifier, onClick: () -> Unit, onLong: () -> Unit, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) 0.92f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "press")
    Box(modifier.scale(s).combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)) { content() }
}

@Composable
fun AppCell(app: AppItem, icons: Map<String, ImageBitmap>, st: Store, th: Theme, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val sz = st.size.floatValue.dp
    val bmp = icons[app.pkg]
    val style = st.style.intValue
    Tile(modifier, onClick, onLong) {
        Column(Modifier.padding(6.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val box = if (style == 1) Modifier.size(sz).clip(CircleShape).background(th.accent.copy(0.18f)).border(1.dp, Color.White.copy(0.25f), CircleShape).padding(sz / 9) else Modifier.size(sz)
            Box(box, contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), colorFilter = if (style == 2) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null)
            }
            Spacer(Modifier.height(6.dp))
            Text(app.label, color = Color.White.copy(0.9f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
