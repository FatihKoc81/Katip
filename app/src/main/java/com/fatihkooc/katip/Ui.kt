package com.fatihkooc.katip

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.IconButton
import android.app.DownloadManager
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF020A19)
private val Card1 = Color(0xFF0B1C35)
private val Card2 = Color(0xFF10294A)
private val Blue = Color(0xFF16BFFF)
private val Green = Color(0xFF42DDB5)
private val Red = Color(0xFFFF7185)
private val Amber = Color(0xFFFFC66D)
private val Muted = Color(0xFFB8C8E3)
private val Edge = Color(0xFF1D6AA3)
private val HeroBrush = Brush.linearGradient(listOf(Color(0xFF063B68), Color(0xFF09284C), Color(0xFF07162F)))
private val ScreenBrush = Brush.verticalGradient(listOf(Color(0xFF001024), Color(0xFF000815), Color(0xFF010E1F), Color(0xFF001331)))
private val Palette = listOf(
    Color(0xFF477BFF), Color(0xFF3DDC97), Color(0xFFFFC66D), Color(0xFFB66DFF), Color(0xFFFF6B6B),
    Color(0xFF4FD1E8), Color(0xFFFF9F5A), Color(0xFF9BE15D), Color(0xFF8A94A6)
)
private val TR = Locale("tr", "TR")

// Güncelleme bağlantıları (depo adı farklıysa yalnızca bunları değiştir)
private const val REPO_URL = "https://github.com/FatihKoc81/Katip"
private const val APK_URL = "$REPO_URL/releases/latest/download/Katip.apk"
private const val RELEASES_URL = "$REPO_URL/releases/latest"
private const val LATEST_RELEASE_API = "https://api.github.com/repos/FatihKoc81/Katip/releases/latest"

private fun appVersion(c: Context): String = try {
    c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?"
} catch (e: Exception) { "?" }

private fun openLink(c: Context, url: String): Boolean = try {
    c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: Exception) { false }

private data class UpdateInfo(val versionCode: Long, val apkUrl: String)

private fun checkLatestUpdate(): UpdateInfo? {
    // GitHub Actions releases may finish out of order. Never trust only
    // /releases/latest: scan the release list and choose the highest build tag.
    val connection = (URL("https://api.github.com/repos/FatihKoc81/Katip/releases?per_page=100").openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 15000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "Katip-Android")
    }
    return try {
        val releases = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        var bestCode = -1L
        var bestApk = ""
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue
            val code = release.optString("tag_name").removePrefix("v").toLongOrNull() ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            var apk = ""
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                if (asset.optString("name") == "Katip.apk") {
                    apk = asset.optString("browser_download_url")
                    break
                }
            }
            if (apk.isNotBlank() && code > bestCode) {
                bestCode = code
                bestApk = apk
            }
        }
        if (bestCode < 0L || bestApk.isBlank()) null else UpdateInfo(bestCode, bestApk)
    } finally {
        connection.disconnect()
    }
}

private fun downloadUpdate(context: Context, url: String) {
    val request = DownloadManager.Request(Uri.parse(url))
        .setTitle("Kâtip güncellemesi")
        .setDescription("Yeni sürüm indiriliyor. İndirme bitince bildirime dokunup kurulumu onayla.")
        .setMimeType("application/vnd.android.package-archive")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Katip-update.apk")
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    manager.enqueue(request)
}

private fun catColor(name: String): Color {
    val i = Categories.expense.indexOf(name)
    return if (i >= 0) Palette[i % Palette.size] else Palette[(name.hashCode() and 0x7fffffff) % Palette.size]
}

fun money(v: Double): String = NumberFormat.getCurrencyInstance(TR).format(v)

private fun fmtInput(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else String.format(TR, "%.2f", d)

private fun sourceTag(s: String): String = when (s) {
    "bildirim" -> " • Bildirim"
    "sms" -> " • SMS"
    "deneme" -> " • Deneme"
    else -> ""
}

private fun notifAccess(c: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

private fun smsGranted(c: Context): Boolean =
    ContextCompat.checkSelfPermission(c, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

data class Period(val start: Long, val end: Long, val label: String)

private fun period(mode: Int, offset: Int): Period {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    val e: Calendar
    val label: String
    when (mode) {
        0 -> {
            c.add(Calendar.DAY_OF_YEAR, offset)
            e = c.clone() as Calendar
            e.add(Calendar.DAY_OF_YEAR, 1)
            label = SimpleDateFormat("dd MMMM yyyy", TR).format(c.time)
        }
        1 -> {
            c.firstDayOfWeek = Calendar.MONDAY
            c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            c.add(Calendar.WEEK_OF_YEAR, offset)
            e = c.clone() as Calendar
            e.add(Calendar.DAY_OF_YEAR, 7)
            val last = e.clone() as Calendar
            last.add(Calendar.DAY_OF_YEAR, -1)
            label = SimpleDateFormat("dd MMM", TR).format(c.time) + " – " + SimpleDateFormat("dd MMM yyyy", TR).format(last.time)
        }
        else -> {
            c.set(Calendar.DAY_OF_MONTH, 1)
            c.add(Calendar.MONTH, offset)
            e = c.clone() as Calendar
            e.add(Calendar.MONTH, 1)
            label = SimpleDateFormat("MMMM yyyy", TR).format(c.time)
        }
    }
    return Period(c.timeInMillis, e.timeInMillis, label)
}

private fun List<Txn>.expenseByCategory(): List<Pair<String, Double>> =
    this.filterNot { it.isIncome }
        .groupBy { it.category }
        .map { it.key to it.value.sumOf { x -> x.amount } }
        .sortedByDescending { it.second }

// ---------------------------------------------------------------- THEME

// Onaylı tasarım Inter yazı tipiyle çizildi. Telefonun yazı tipi (ör. Samsung yazı
// stilleri) daha geniş olduğundan metinler kesiliyordu; uygulama kendi yazı tipini taşır.
private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

// Material'in sabit satır yüksekliği (ör. bodyLarge 24sp) 10–13sp yazılarda fazladan boşluk
// bırakıp kartları uzatıyordu; satır yüksekliği yazı boyutuna göre hesaplansın.
private fun TextStyle.inter() = copy(fontFamily = Inter, lineHeight = 1.2.em)

private val KatipTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.inter(), displayMedium = t.displayMedium.inter(), displaySmall = t.displaySmall.inter(),
        headlineLarge = t.headlineLarge.inter(), headlineMedium = t.headlineMedium.inter(), headlineSmall = t.headlineSmall.inter(),
        titleLarge = t.titleLarge.inter(), titleMedium = t.titleMedium.inter(), titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(), bodyMedium = t.bodyMedium.inter(), bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(), labelMedium = t.labelMedium.inter(), labelSmall = t.labelSmall.inter()
    )
}

@Composable
private fun KatipTheme(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    // Tasarım sabit ölçülerle hazırlandı; sistem yazı boyutu büyükse kartlar taşıyordu.
    // Yazı ölçeği en fazla %100 olacak şekilde sınırlanır (küçültme ayarı korunur).
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1f))) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Blue, background = Navy, surface = Card1,
                onBackground = Color.White, onSurface = Color.White
            ),
            typography = KatipTypography,
            content = content
        )
    }
}

// ---------------------------------------------------------------- ROOT

@Composable
fun KatipApp(resumeTick: Int) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var txns by remember { mutableStateOf(store.load()) }
    var pendingReviews by remember { mutableStateOf(store.pending()) }
    var pendingToEdit by remember { mutableStateOf<PendingReview?>(null) }
    var budget by remember { mutableDoubleStateOf(store.budget()) }
    var localTick by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var newTxnIncome by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    val tick = resumeTick + localTick

    DisposableEffect(Unit) {
        val l = store.listen { txns = store.load(); pendingReviews = store.pending() }
        onDispose { store.unlisten(l) }
    }

    val autoOk = remember(tick) { notifAccess(ctx) || smsGranted(ctx) }
    val tabs = listOf("Ana Sayfa" to "⌂", "İşlemler" to "≡", "Raporlar" to "◔", "Profil" to "⚙")

    KatipTheme {
        Scaffold(
            containerColor = Navy,
            bottomBar = {
                Box(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF020B1C))))
                        .navigationBarsPadding()
                ) {
                    // Alt menü ekranın altına sıfır oturur; yalnızca üst köşeler yuvarlak.
                    Row(
                        Modifier.fillMaxWidth().height(62.dp)
                            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF123B68), Color(0xFF092747), Color(0xFF04152B)))),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        BottomNavItem("⌂", "Ana Sayfa", tab == 0, Modifier.weight(1f)) { tab = 0 }
                        BottomNavItem("⇄", "İşlemler", tab == 1, Modifier.weight(1f)) { tab = 1 }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(54.dp).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFFB5FFFF), Color(0xFF28DFFF), Color(0xFF087DFF), Color(0xFF3436D9))))
                                    .clickable { editing = null; pendingToEdit = null; showDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(Modifier.matchParentSize()) {
                                    drawCircle(Color(0xFF22E9FF).copy(alpha = .48f), radius = size.minDimension * .49f, style = Stroke(3.dp.toPx()))
                                    drawCircle(Color.White.copy(alpha = .42f), radius = size.minDimension * .43f, style = Stroke(1.dp.toPx()))
                                    drawCircle(Color(0xFF142F8E).copy(alpha = .32f), radius = size.minDimension * .36f, style = Stroke(1.dp.toPx()))
                                }
                                Text("+", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
                            }
                        }
                        BottomNavItem("▥", "Raporlar", tab == 2, Modifier.weight(1f)) { tab = 2 }
                        BottomNavItem("♙", "Profil", tab == 3, Modifier.weight(1f)) { tab = 3 }
                    }
                    Canvas(Modifier.matchParentSize()) {
                        val r = 26.dp.toPx()
                        val edge = Path().apply {
                            moveTo(0f, size.height)
                            lineTo(0f, r)
                            arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
                            lineTo(size.width - r, 0f)
                            arcTo(androidx.compose.ui.geometry.Rect(size.width - 2 * r, 0f, size.width, 2 * r), 270f, 90f, false)
                            lineTo(size.width, size.height)
                        }
                        drawPath(
                            edge,
                            Brush.linearGradient(listOf(Color(0xFF54F3FF), Color(0xFF168BFF), Color(0xFFB34DFF), Color(0xFF35E8FF))),
                            style = Stroke(2.dp.toPx())
                        )
                        drawRoundRect(
                            Color.White.copy(alpha = .12f),
                            topLeft = Offset(8.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width - 16.dp.toPx(), 1.dp.toPx()),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize().background(ScreenBrush)) {
                when (tab) {
                    0 -> HomeScreen(
                        txns, budget, autoOk,
                        updateBusy = updateBusy,
                        updateMessage = updateMessage,
                        onCheckUpdate = {
                            if (!updateBusy) {
                                updateBusy = true
                                updateMessage = "Güncelleme kontrol ediliyor…"
                                updateScope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { checkLatestUpdate() }.getOrNull()
                                    }
                                    updateBusy = false
                                    if (result == null) {
                                        updateMessage = "Güncelleme kontrol edilemedi. İnternet bağlantını kontrol et."
                                    } else {
                                        val installed = try {
                                            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                                            if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
                                        } catch (_: Exception) { 0L }
                                        if (result.versionCode > installed) {
                                            downloadUpdate(ctx, result.apkUrl)
                                            updateMessage = "Yeni sürüm bulundu ve indiriliyor. İndirme bildirimi geldiğinde dokunup kurulumu onayla."
                                        } else {
                                            updateMessage = "Kâtip güncel. Yeni sürüm bulunamadı."
                                        }
                                    }
                                }
                            }
                        },
                        onSettings = { tab = 3 },
                        onSeeAll = { tab = 1 },
                        onEdit = { editing = it; pendingToEdit = null; showDialog = true },
                        onAddIncome = { newTxnIncome = true; editing = null; pendingToEdit = null; showDialog = true },
                        onAddExpense = { newTxnIncome = false; editing = null; pendingToEdit = null; showDialog = true },
                        onReports = { tab = 2 },
                        onBudget = { tab = 3 },
                        onTransfer = { tab = 1 }
                    )
                    1 -> TxnScreen(txns) { editing = it; pendingToEdit = null; showDialog = true }
                    2 -> ReportScreen(txns)
                    else -> SettingsScreen(
                        store, budget, tick,
                        updateBusy = updateBusy,
                        updateMessage = updateMessage,
                        onCheckUpdate = {
                            if (!updateBusy) {
                                updateBusy = true
                                updateMessage = "Güncellemeler denetleniyor…"
                                updateScope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { checkLatestUpdate() }.getOrNull()
                                    }
                                    updateBusy = false
                                    if (result == null) {
                                        updateMessage = "Sürüm bilgisi alınamadı. İnternet bağlantını kontrol et."
                                    } else {
                                        val installed = try {
                                            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                                            if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
                                        } catch (_: Exception) { 0L }
                                        if (result.versionCode > installed) {
                                            runCatching { downloadUpdate(ctx, result.apkUrl) }
                                                .onSuccess { updateMessage = "Yeni sürüm bulundu. APK indiriliyor; tamamlanınca bildirime dokunup kurulumu onayla." }
                                                .onFailure { updateMessage = "İndirme başlatılamadı: " + (it.message ?: "hata") }
                                        } else {
                                            updateMessage = "Kâtip güncel. Yeni sürüm bulunamadı."
                                        }
                                    }
                                }
                            }
                        },
                        onBump = { localTick++ },
                        onBudget = { store.setBudget(it); budget = it }
                    )
                }
            }
        }

        if (showDialog) {
            TxnDialog(
                initial = editing ?: pendingToEdit?.asTxn(),
                defaultIncome = newTxnIncome,
                onSave = { t ->
                    val review = pendingToEdit
                    if (review != null) {
                        store.add(t.copy(id = System.currentTimeMillis(), note = review.text, source = review.source))
                        store.removePending(review.id)
                        pendingToEdit = null
                    } else if (editing == null) store.add(t) else store.update(t)
                    showDialog = false
                },
                onDelete = editing?.let { e -> { store.delete(e.id); showDialog = false } },
                onDismiss = { showDialog = false; pendingToEdit = null }
            )
        }

        if (!showDialog && pendingReviews.isNotEmpty()) {
            val review = pendingReviews.first()
            PendingReviewDialog(
                item = review,
                onConfirm = { amount ->
                    val base = review.asTxn()
                    store.add(base.copy(id = System.currentTimeMillis(), amount = amount))
                    store.removePending(review.id)
                },
                onEdit = {
                    editing = null
                    pendingToEdit = review
                    showDialog = true
                },
                onSkip = { store.removePending(review.id) }
            )
        }
    }
}

// ---------------------------------------------------------------- COMPONENTS

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
private fun Donut(slices: List<Pair<String, Double>>, modifier: Modifier = Modifier.size(120.dp)) {
    val total = slices.sumOf { it.second }
    Canvas(modifier) {
        val stroke = 25.dp.toPx()
        val tl = Offset(stroke / 2, stroke / 2)
        val sz = Size(size.width - stroke, size.height - stroke)
        if (total <= 0.0) {
            drawArc(Color(0x33FFFFFF), 0f, 360f, false, tl, sz, style = Stroke(stroke))
        } else {
            var start = -90f
            slices.forEach { s ->
                val sweep = (s.second / total * 360.0).toFloat()
                val color = catColor(s.first)
                drawArc(color.copy(alpha = .18f), start, sweep, false, tl, sz, style = Stroke(stroke * 1.75f))
                drawArc(color, start, sweep, false, tl, sz, style = Stroke(stroke))
                start += sweep
            }
        }
    }
}

@Composable
private fun CategoryBlock(rows: List<Pair<String, Double>>, compact: Boolean = false, income: Double = 0.0, expense: Double = rows.sumOf { it.second }, maxRows: Int = if (compact) 2 else 4) {
    val total = rows.sumOf { it.second }
    val sorted = rows.sortedByDescending { it.second }
    Card(modifier = Modifier.neonGlow(26.dp, Color(0xFF1E9BFF)), shape = RoundedCornerShape(26.dp), border = BorderStroke(1.5.dp, Brush.verticalGradient(listOf(Color(0xFF2AA6F0), Color(0xFF1667B8), Color(0xFF2AA6F0)))), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF0A3158), Color(0xFF061D39), Color(0xFF06152B)))).padding(if (compact) 9.dp else 13.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF123A62)).border(1.dp, Color(0xFF2C6FA6), CircleShape), contentAlignment = Alignment.Center) {
                        BarsGlyph()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Harcama Dağılımı", fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 18.sp else 19.sp, color = Color(0xFFF2F8FF), maxLines = 1)
                        Text("Bu ayki harcamalarının kategori dağılımı", color = Color(0xFFD0E2F4), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF15365C)).border(1.dp, Color(0xFF2B5E8E), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 7.dp)) {
                    Text("Bu Ay  ⌄", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            if (rows.isEmpty() || total <= 0.0) {
                Box(Modifier.fillMaxWidth().height(if (compact) 60.dp else 145.dp), contentAlignment = Alignment.Center) { Text("Bu dönemde henüz harcama yok.", color = Muted, fontSize = 12.sp) }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val donutSize = if (compact) 142.dp else 148.dp
                    Box(Modifier.size(donutSize), contentAlignment = Alignment.Center) {
                        Donut(rows, Modifier.fillMaxSize())
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Toplam", color = Color(0xFFD9E8F7), fontSize = 11.sp)
                            Text(money(total), color = Color.White, fontSize = if (money(total).length > 11) 13.sp else 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                            CoinStackGlyph(Modifier.size(24.dp), gold = true)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sorted.take(maxRows).forEach { (cat, value) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF16395E), Color(0xFF0F2B4B))))
                                    .border(1.dp, Color(0xFF2A5884), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CategoryGlyph(cat, catColor(cat))
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(catColor(cat)))
                                }
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(cat, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(money(value), color = Color(0xFFD0E2F4), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("%" + String.format(TR, "%.1f", value / total * 100.0), color = Color(0xFFE6F2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (rows.size > maxRows) Text("+" + (rows.size - maxRows) + " kategori daha", color = Color(0xFFC8DBEE), fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
                    }
                }
                Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                Box(Modifier.fillMaxWidth().height(if (compact) 6.dp else 8.dp).clip(CircleShape).background(Color(0xFF294867))) {
                    Row(Modifier.fillMaxSize()) {
                        sorted.forEach { (cat, value) ->
                            Box(Modifier.weight((value / total).toFloat().coerceAtLeast(0.001f)).fillMaxHeight().background(catColor(cat)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0A5A4C), Color(0xFF0D3350), Color(0xFF142D52))))
                    .border(1.dp, Color(0xFF2A6C8C), RoundedCornerShape(18.dp))
                    .padding(vertical = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("↓ Gelir", color = Color(0xFF43E9B2), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(money(income), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }
                Box(Modifier.width(1.dp).height(if (compact) 26.dp else 36.dp).background(Color(0xFF3D6689)))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("↑ Gider", color = Color(0xFFFF8298), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(money(expense), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }
                Box(Modifier.width(1.dp).height(if (compact) 26.dp else 36.dp).background(Color(0xFF3D6689)))
                Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Σ Genel Durum", color = Color(0xFFE0ECF8), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(money(income - expense), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

// Tasarımdaki kartların dışındaki neon ışıltı (renkli gölge Android 9+ cihazlarda görünür).
private fun Modifier.neonGlow(radius: androidx.compose.ui.unit.Dp, color: Color) =
    this.shadow(14.dp, RoundedCornerShape(radius), clip = false, ambientColor = color, spotColor = color)

@Composable
private fun HeaderCircleButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(35.dp).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF0C2440), Color(0xFF061528))))
            .border(1.dp, Color(0xFF2A5E8E), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun AmountPill(arrow: String, label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.height(29.dp).clip(CircleShape)
            .background(Color(0xFF00162C).copy(alpha = .55f))
            .border(1.dp, accent.copy(alpha = .55f), CircleShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(arrow, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(7.dp))
        Text(label, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(14.dp))
        Text(value, color = accent, fontSize = if (value.length > 11) 11.sp else 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ClockGlyph() {
    Canvas(Modifier.size(24.dp)) {
        val c = Color(0xFF7FDBFF)
        val sw = 2.dp.toPx()
        drawCircle(c, radius = size.width * .42f, style = Stroke(sw))
        drawLine(c, center, Offset(center.x, size.height * .24f), sw, cap = StrokeCap.Round)
        drawLine(c, center, Offset(size.width * .68f, size.height * .62f), sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun SearchGlyph() {
    Canvas(Modifier.size(18.dp)) {
        val c = Color(0xFFE6F6FF)
        val sw = 2.2.dp.toPx()
        drawCircle(c, radius = size.width * .32f, center = Offset(size.width * .43f, size.height * .43f), style = Stroke(sw))
        drawLine(c, Offset(size.width * .67f, size.height * .67f), Offset(size.width * .90f, size.height * .90f), sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun WalletGlyph() {
    Canvas(Modifier.size(24.dp)) {
        val c = Color(0xFF3EC9FF)
        val sw = 1.9.dp.toPx()
        val r = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
        drawRoundRect(c, Offset(size.width * .08f, size.height * .24f), Size(size.width * .84f, size.height * .64f), r, style = Stroke(sw))
        drawLine(c, Offset(size.width * .18f, size.height * .24f), Offset(size.width * .62f, size.height * .08f), sw, cap = StrokeCap.Round)
        drawRoundRect(c, Offset(size.width * .58f, size.height * .45f), Size(size.width * .34f, size.height * .22f), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(sw))
    }
}

@Composable
private fun CoinStackGlyph(modifier: Modifier = Modifier.size(24.dp), gold: Boolean = false) {
    Canvas(modifier) {
        val sw = 1.8.dp.toPx()
        val w = size.width * .72f
        val h = size.height * .22f
        val x = (size.width - w) / 2
        listOf(.64f, .40f, .16f).forEach { top ->
            val tl = Offset(x, size.height * top)
            if (gold) {
                drawOval(Color(0xFFB7791F), Offset(tl.x, tl.y + h * .35f), Size(w, h))
                drawOval(Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF5B82E)), startY = tl.y, endY = tl.y + h), tl, Size(w, h))
            } else {
                drawOval(Color(0xFF3EC9FF), tl, Size(w, h), style = Stroke(sw))
                drawLine(Color(0xFF3EC9FF), Offset(x, tl.y + h / 2), Offset(x, tl.y + h / 2 + h * .9f), sw)
                drawLine(Color(0xFF3EC9FF), Offset(x + w, tl.y + h / 2), Offset(x + w, tl.y + h / 2 + h * .9f), sw)
            }
        }
    }
}

@Composable
private fun BarsGlyph() {
    Canvas(Modifier.size(24.dp)) {
        val brush = Brush.verticalGradient(listOf(Color(0xFF5BE6FF), Color(0xFF1A7CFF)))
        listOf(.12f to .52f, .42f to .30f, .72f to .08f).forEach { (x, top) ->
            drawRoundRect(brush, Offset(size.width * x, size.height * top), Size(size.width * .17f, size.height * (.92f - top)), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
        }
    }
}

@Composable
private fun CategoryGlyph(cat: String, tint: Color) {
    val shopping = cat.contains("alış", true) || cat.contains("market", true)
    Canvas(Modifier.size(24.dp)) {
        val sw = 1.9.dp.toPx()
        if (shopping) {
            val cart = Path().apply {
                moveTo(size.width * .04f, size.height * .14f)
                lineTo(size.width * .20f, size.height * .14f)
                lineTo(size.width * .32f, size.height * .64f)
                lineTo(size.width * .82f, size.height * .64f)
                lineTo(size.width * .94f, size.height * .28f)
                lineTo(size.width * .24f, size.height * .28f)
            }
            drawPath(cart, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(tint, radius = size.width * .07f, center = Offset(size.width * .38f, size.height * .84f))
            drawCircle(tint, radius = size.width * .07f, center = Offset(size.width * .76f, size.height * .84f))
        } else {
            val cell = size.width * .38f
            listOf(0f to 0f, .52f to 0f, 0f to .52f, .52f to .52f).forEach { (dx, dy) ->
                drawRoundRect(Color(0xFFD7E6F5), Offset(size.width * (.04f + dx), size.height * (.04f + dy)), Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), style = Stroke(sw))
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    glyph: String, label: String, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(
                if (selected) Brush.verticalGradient(listOf(Color(0xFF168EEB).copy(alpha = .95f), Color(0xFF0756A5).copy(alpha = .88f), Color(0xFF062E62).copy(alpha = .76f)))
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(if (selected) Modifier.padding(1.dp) else Modifier)
            .clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(Modifier.size(31.dp)) {
            val tint = if (selected) Color(0xFF28E4FF) else Color(0xFFB5CBE5)
            val sw = 2.1.dp.toPx()
            when (glyph) {
                "⌂" -> {
                    val p = Path().apply {
                        moveTo(size.width * .12f, size.height * .46f)
                        lineTo(size.width * .50f, size.height * .12f)
                        lineTo(size.width * .88f, size.height * .46f)
                        lineTo(size.width * .80f, size.height * .46f)
                        lineTo(size.width * .80f, size.height * .90f)
                        lineTo(size.width * .57f, size.height * .90f)
                        lineTo(size.width * .57f, size.height * .64f)
                        lineTo(size.width * .43f, size.height * .64f)
                        lineTo(size.width * .43f, size.height * .90f)
                        lineTo(size.width * .20f, size.height * .90f)
                        lineTo(size.width * .20f, size.height * .46f)
                        close()
                    }
                    drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                "⇄" -> {
                    drawLine(tint, Offset(size.width * .14f, size.height * .34f), Offset(size.width * .84f, size.height * .34f), sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * .68f, size.height * .17f), Offset(size.width * .84f, size.height * .34f), sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * .68f, size.height * .51f), Offset(size.width * .84f, size.height * .34f), sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * .86f, size.height * .67f), Offset(size.width * .16f, size.height * .67f), sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * .32f, size.height * .50f), Offset(size.width * .16f, size.height * .67f), sw, cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * .32f, size.height * .84f), Offset(size.width * .16f, size.height * .67f), sw, cap = StrokeCap.Round)
                }
                "▥" -> {
                    drawLine(tint, Offset(size.width * .12f, size.height * .88f), Offset(size.width * .90f, size.height * .88f), sw, cap = StrokeCap.Round)
                    listOf(.25f, .46f, .67f).forEachIndexed { i, x ->
                        val top = listOf(.56f, .34f, .13f)[i]
                        drawRoundRect(tint, Offset(size.width * x, size.height * top), Size(size.width * .13f, size.height * (.88f-top)), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                    }
                }
                else -> {
                    drawCircle(tint, radius = size.width * .18f, center = Offset(size.width * .50f, size.height * .27f), style = Stroke(sw))
                    drawArc(tint, 200f, 140f, false, Offset(size.width * .13f, size.height * .43f), Size(size.width * .74f, size.height * .52f), style = Stroke(sw, cap = StrokeCap.Round))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (selected) Color.White else Color(0xFFB5CBE5), fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun NotificationBell() {
    Canvas(Modifier.size(21.dp)) {
        val stroke = Stroke(2.dp.toPx())
        val color = Color(0xFFD6F0FF)
        drawArc(color, 180f, 180f, false, Offset(size.width * .25f, size.height * .13f), Size(size.width * .5f, size.height * .55f), style = stroke)
        drawLine(color, Offset(size.width * .25f, size.height * .42f), Offset(size.width * .25f, size.height * .70f), 2.dp.toPx())
        drawLine(color, Offset(size.width * .75f, size.height * .42f), Offset(size.width * .75f, size.height * .70f), 2.dp.toPx())
        drawLine(color, Offset(size.width * .16f, size.height * .72f), Offset(size.width * .84f, size.height * .72f), 2.dp.toPx())
        drawCircle(color, radius = size.width * .07f, center = Offset(size.width * .5f, size.height * .85f))
        drawCircle(Color(0xFFFF5B72), radius = size.width * .13f, center = Offset(size.width * .82f, size.height * .16f))
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Edge), colors = CardDefaults.cardColors(containerColor = Card1)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(value, color = color, fontSize = if (value.length > 11) 12.sp else 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TxnRow(t: Txn, compact: Boolean = false, onClick: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", TR) }
    val tint = if (t.isIncome) Color(0xFF00DFA8) else catColor(t.category)
    Card(border = BorderStroke(1.dp, Color(0xFF2A5884)), colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2A49)), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(if (compact) 7.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(if (compact) 32.dp else 46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(tint.copy(alpha = .95f), tint.copy(alpha = .28f)))), contentAlignment = Alignment.Center) {
                Text(if (t.isIncome) "↗" else if (t.category.contains("alış", true) || t.category.contains("market", true)) "🛍" else "▤", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = if (compact) 17.sp else 24.sp)
            }
            Spacer(Modifier.width(if (compact) 6.dp else 11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(t.title, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 12.sp else 15.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.category + "  •  " + fmt.format(Date(t.date)) + sourceTag(t.source), color = Color(0xFFC8DBEE), fontSize = if (compact) 8.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text((if (t.isIncome) "+" else "-") + money(t.amount), color = if (t.isIncome) Color(0xFF35E3B0) else Color(0xFFFF7794), fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 12.sp else 15.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.padding(start = 8.dp).widthIn(max = 130.dp))
        }
    }
}

// ---------------------------------------------------------------- SCREENS

@Composable
private fun HomeScreen(
    txns: List<Txn>, budget: Double, autoOk: Boolean,
    updateBusy: Boolean, updateMessage: String, onCheckUpdate: () -> Unit,
    onSettings: () -> Unit, onSeeAll: () -> Unit, onEdit: (Txn) -> Unit,
    onAddIncome: () -> Unit, onAddExpense: () -> Unit, onReports: () -> Unit,
    onBudget: () -> Unit, onTransfer: () -> Unit
) {
    var headerMenuExpanded by remember { mutableStateOf(false) }
    val p = remember(txns.size) { period(2, 0) }
    val month = txns.filter { it.date >= p.start && it.date < p.end }
    val inc = month.filter { it.isIncome }.sumOf { it.amount }
    val exp = month.filterNot { it.isIncome }.sumOf { it.amount }
    val balance = txns.sumOf { if (it.isIncome) it.amount else -it.amount }
    val ratio = if (budget > 0) (exp / budget).toFloat().coerceIn(0f, 1f) else 0f
    val recent = txns.take(3)
    // Ölçüler onaylı tasarım görselinden (1080×2400) alındı.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 11.dp, end = 11.dp, top = 0.dp, bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().height(63.dp), verticalAlignment = Alignment.CenterVertically) {
                // Logo, yazı ve ışık kuyruğu tasarım görselinin kendisinden kesildi.
                Image(
                    painterResource(R.drawable.katip_header_art),
                    contentDescription = "KÂTİP — Paranın kontrolü sende.",
                    modifier = Modifier.weight(1f).fillMaxHeight().offset(x = (-11).dp),
                    contentScale = ContentScale.FillHeight,
                    alignment = Alignment.CenterStart
                )
                HeaderCircleButton(onClick = onSeeAll) { SearchGlyph() }
                Spacer(Modifier.width(6.dp))
                HeaderCircleButton(onClick = onSeeAll) { NotificationBell() }
                Spacer(Modifier.width(6.dp))
                Box {
                    HeaderCircleButton(onClick = { headerMenuExpanded = true }) {
                        Text("⋮", color = Color(0xFFE6F6FF), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(
                        expanded = headerMenuExpanded,
                        onDismissRequest = { headerMenuExpanded = false },
                        modifier = Modifier.width(252.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF12345A), Color(0xFF071B35))))
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Text("⟳", color = Color(0xFF43E8C0), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        if (updateBusy) "Güncelleme denetleniyor…" else "Güncellemeyi denetle",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text("KÂTİP'in son sürümünü kontrol et", color = Color(0xFF9FC8E9), fontSize = 10.sp)
                                }
                            },
                            enabled = !updateBusy,
                            onClick = {
                                headerMenuExpanded = false
                                onCheckUpdate()
                            }
                        )
                        HorizontalDivider(color = Color(0xFF2C5A82).copy(alpha = .65f))
                        DropdownMenuItem(
                            leadingIcon = { Text("⚙", color = Color(0xFF62CFFF), fontSize = 22.sp) },
                            text = { Text("Ayarlar", color = Color.White, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                headerMenuExpanded = false
                                onSettings()
                            }
                        )
                    }
                }
            }
        }
        if (updateMessage.isNotBlank()) item { Text(updateMessage, color = if (updateMessage.contains("güncel", true)) Green else Color(0xFFB9CDEB), fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) }
        item {
            Card(
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(136.dp).neonGlow(26.dp, Color(0xFF3D7BFF)),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.6.dp, Brush.verticalGradient(listOf(Color(0xFF4AA3C6), Color(0xFF1E7FD8), Color(0xFF16B4E4), Color(0xFF8C5BFF)))),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF00335E), Color(0xFF00223F), Color(0xFF001632))))) {
                    // Sol tarafta "Kasım 2026" altındaki yumuşak dalga
                    Canvas(Modifier.matchParentSize()) {
                        val w = size.width * .50f
                        val y0 = 74.dp.toPx()
                        val wave = Path().apply {
                            moveTo(0f, y0 + 10.dp.toPx())
                            cubicTo(w * .20f, y0 - 6.dp.toPx(), w * .34f, y0 - 8.dp.toPx(), w * .52f, y0 + 4.dp.toPx())
                            cubicTo(w * .70f, y0 + 14.dp.toPx(), w * .86f, y0 + 6.dp.toPx(), w, y0 + 16.dp.toPx())
                        }
                        drawPath(wave, Color(0xFF2FA8FF).copy(alpha = .12f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(wave, Color(0xFF3FA9E8).copy(alpha = .55f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 15.dp).width(1.dp).height(66.dp).background(Color(0xFF3F7FB0).copy(alpha = .6f)))
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 13.dp, top = 13.dp)) {
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                WalletGlyph()
                                Text("Toplam Bakiye", color = Color(0xFFEAF4FF), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Spacer(Modifier.height(3.dp))
                            val bal = money(balance)
                            Text(bal, fontSize = if (bal.length > 12) 18.sp else 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false)
                            Spacer(Modifier.height(8.dp))
                            Text(p.label, color = Color(0xFFD5E3F2), fontSize = 10.5.sp)
                        }
                        Spacer(Modifier.width(34.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                CoinStackGlyph()
                                Text("Aylık Bütçe", color = Color(0xFFEAF4FF), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Spacer(Modifier.height(3.dp))
                            val bud = if (budget > 0) money(budget) else "Belirlenmedi"
                            Text(bud, fontSize = if (bud.length > 12) 18.sp else 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false)
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFF223F5E))) {
                                Box(Modifier.fillMaxWidth(1f - ratio).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF00E7A4), Color(0xFF14C4FF)))))
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 11.dp, end = 11.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        AmountPill("↓", "Gelir", money(inc), Color(0xFF3DE29F), Modifier.weight(1.04f))
                        AmountPill("↑", "Gider", money(exp), Color(0xFFFF6F8E), Modifier.weight(1f))
                    }
                }
            }
        }
        if (!autoOk) item {
            Card(Modifier.padding(top = 10.dp), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF33291F))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Otomatik takip kapalı", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Amber, fontSize = 10.sp)
                    TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Aç", fontSize = 10.sp) }
                }
            }
        }
        item { HomeCategoryCard(month.expenseByCategory(), inc, exp, Modifier.padding(top = 12.dp)) }
        item {
            Card(
                modifier = Modifier.padding(top = 13.dp).fillMaxWidth().neonGlow(24.dp, Color(0xFF1E9BFF)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.4.dp, Brush.verticalGradient(listOf(Color(0xFF3A8FC8), Color(0xFF1E86D0), Color(0xFF22B5EE)))),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF00284C), Color(0xFF001E3A), Color(0xFF00203F)))).padding(start = 11.dp, end = 11.dp, top = 11.dp, bottom = 14.dp)) {
                    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.padding(start = 3.dp).size(34.dp).clip(CircleShape).background(Color(0xFF0E3358)).border(1.dp, Color(0xFF25628F), CircleShape), contentAlignment = Alignment.Center) {
                            ClockGlyph()
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Son İşlemler", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            Text("En son hareketlerin", fontSize = 11.sp, color = Color(0xFFD5E3F2), maxLines = 1)
                        }
                        Text("Tümünü Gör", fontSize = 12.5.sp, color = Color(0xFFEAF4FF), fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onSeeAll))
                        Text("  ›", fontSize = 15.sp, color = Color(0xFF3FC4FF), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp).clickable(onClick = onSeeAll))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (recent.isEmpty()) Text("Henüz işlem yok. Ortadaki + düğmesiyle ekleyebilirsin.", color = Muted, fontSize = 11.sp)
                    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { recent.forEach { t -> HomeTxnRow(t) { onEdit(t) } } }
                }
            }
        }
    }
}

@Composable
private fun HomeTxnRow(t: Txn, onClick: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", TR) }
    val tint = if (t.isIncome) Color(0xFF19C98C) else catColor(t.category)
    Row(
        Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0A3559), Color(0xFF052847))))
            .border(1.dp, Color(0xFF235A86), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = 13.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(41.dp).clip(CircleShape).background(Brush.linearGradient(listOf(tint.copy(alpha = .95f), tint.copy(alpha = .55f)))), contentAlignment = Alignment.Center) {
            Text(if (t.isIncome) "↗" else "↘", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 21.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(t.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.category + "  •  " + fmt.format(Date(t.date)) + sourceTag(t.source).replace(" • ", "  •  "), color = Color(0xFFD5E3F2), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text((if (t.isIncome) "+" else "-") + money(t.amount), color = if (t.isIncome) Color(0xFF3DE29F) else Color(0xFFFF6F8E), fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun HomeCategoryCard(rows: List<Pair<String, Double>>, income: Double, expense: Double, modifier: Modifier = Modifier) {
    val total = rows.sumOf { it.second }
    val sorted = rows.sortedByDescending { it.second }
    Card(
        modifier = modifier.fillMaxWidth().neonGlow(26.dp, Color(0xFF1E9BFF)),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, Brush.verticalGradient(listOf(Color(0xFF3A8FC8), Color(0xFF1667B8), Color(0xFF22B5EE)))),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF002647), Color(0xFF00182E), Color(0xFF001A33)))).padding(start = 9.dp, end = 9.dp, top = 10.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().height(33.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(start = 3.dp).size(33.dp).clip(CircleShape).background(Color(0xFF0E3358)).border(1.dp, Color(0xFF25628F), CircleShape), contentAlignment = Alignment.Center) {
                    BarsGlyph()
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("Harcama Dağılımı", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, maxLines = 1)
                    Text("Bu ayki harcamalarının kategori dağılımı", color = Color(0xFFD5E3F2), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.width(71.dp).height(28.dp).clip(CircleShape).background(Color(0xFF0E3358)).border(1.dp, Color(0xFF25628F), CircleShape), contentAlignment = Alignment.Center) {
                    Text("Bu Ay  ⌄", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (rows.isEmpty() || total <= 0.0) {
                Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) { Text("Bu dönemde henüz harcama yok.", color = Muted, fontSize = 12.sp) }
            } else {
                Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                        Donut(rows, Modifier.fillMaxSize().padding(4.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Toplam", color = Color(0xFFEAF4FF), fontSize = 10.5.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(money(total), color = Color.White, fontSize = if (money(total).length > 11) 13.sp else 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                            Spacer(Modifier.height(3.dp))
                            Image(painterResource(R.drawable.katip_coins), contentDescription = null, modifier = Modifier.size(width = 25.dp, height = 28.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        sorted.take(2).forEach { (cat, value) ->
                            Row(
                                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF103A5E), Color(0xFF0B3251))))
                                    .border(1.dp, Color(0xFF245887), RoundedCornerShape(16.dp))
                                    .padding(start = 9.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.width(30.dp).fillMaxHeight()) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(top = 9.dp)) { CategoryGlyph(cat, if (cat.contains("alış", true) || cat.contains("market", true)) catColor(cat) else Color(0xFFD7E6F5)) }
                                    Box(Modifier.align(Alignment.BottomStart).padding(bottom = 10.dp).size(9.dp).clip(CircleShape).background(catColor(cat)))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(cat, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(money(value), color = Color(0xFFD5E3F2), fontSize = 10.5.sp, maxLines = 1)
                                }
                                Text("%" + String.format(TR, "%.1f", value / total * 100.0), color = Color(0xFFEAF4FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text(if (rows.size > 2) "+" + (rows.size - 2) + " kategori daha" else "", color = Color(0xFFD5E3F2), fontSize = 10.5.sp, modifier = Modifier.padding(start = 6.dp))
                    }
                }
                Spacer(Modifier.height(17.dp))
                Box(Modifier.padding(horizontal = 2.dp).fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFF294867))) {
                    Row(Modifier.fillMaxSize()) {
                        sorted.forEach { (cat, value) ->
                            Box(Modifier.weight((value / total).toFloat().coerceAtLeast(0.001f)).fillMaxHeight().background(catColor(cat)))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(59.dp).clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF075E4C), Color(0xFF0B3B4E), Color(0xFF122F4E), Color(0xFF16304F))))
                    .border(1.dp, Color(0xFF2A5E86), RoundedCornerShape(18.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SummaryCell("↓ Gelir", Color(0xFF3DE29F), money(income), Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(36.dp).background(Color(0xFF3D6689)))
                SummaryCell("↑ Gider", Color(0xFFFF6F8E), money(expense), Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(36.dp).background(Color(0xFF3D6689)))
                SummaryCell("Σ Genel Durum", Color(0xFFEAF4FF), money(income - expense), Modifier.weight(1.05f))
            }
        }
    }
}

@Composable
private fun SummaryCell(label: String, labelColor: Color, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = labelColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun QuickActionTile(
    icon: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    Card(
        modifier = modifier.height(if (compact) 61.dp else 82.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.4.dp, accent.copy(alpha = 0.95f)),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.12f), Color(0xFF07172E)))
            ).padding(horizontal = 2.dp, vertical = if (compact) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, color = accent, fontSize = if (compact) 23.sp else 31.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(if (compact) 1.dp else 4.dp))
            Text(label, color = Color(0xFFF4FAFF), fontSize = if (compact) 8.sp else 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun TxnScreen(txns: List<Txn>, onEdit: (Txn) -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val list = when (filter) {
        1 -> txns.filter { it.isIncome }
        2 -> txns.filterNot { it.isIncome }
        else -> txns
    }
    val dayFmt = remember { SimpleDateFormat("dd MMMM yyyy, EEEE", TR) }
    val grouped = list.groupBy { dayFmt.format(Date(it.date)) }

    Column(Modifier.fillMaxSize()) {
        Text("İşlemler", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp))
        Row(Modifier.padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Tümü", "Gelir", "Gider").forEachIndexed { i, label ->
                FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (list.isEmpty()) {
                item { Text("Kayıt yok.", color = Muted) }
            }
            for ((day, rows) in grouped) {
                item {
                    val dayExp = rows.filterNot { it.isIncome }.sumOf { it.amount }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(day, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (dayExp > 0) Text("-" + money(dayExp), color = Red, fontSize = 12.sp)
                    }
                }
                items(rows, key = { it.id }) { t -> TxnRow(t) { onEdit(t) } }
            }
        }
    }
}

@Composable
private fun ReportScreen(txns: List<Txn>) {
    var mode by remember { mutableIntStateOf(2) }
    var offset by remember { mutableIntStateOf(0) }
    val p = remember(mode, offset) { period(mode, offset) }
    val inRange = txns.filter { it.date >= p.start && it.date < p.end }
    val inc = inRange.filter { it.isIncome }.sumOf { it.amount }
    val exp = inRange.filterNot { it.isIncome }.sumOf { it.amount }
    val rows = inRange.expenseByCategory()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Raporlar", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Harcama özetlerin", fontSize = 12.sp, color = Muted)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Günlük", "Haftalık", "Aylık").forEachIndexed { i, label ->
                    FilterChip(selected = mode == i, onClick = { mode = i; offset = 0 }, label = { Text(label) })
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { offset-- }) { Text("‹", fontSize = 24.sp) }
                Text(p.label, fontWeight = FontWeight.Bold)
                TextButton(onClick = { offset++ }, enabled = offset < 0) { Text("›", fontSize = 24.sp) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("GELİR", money(inc), Green, Modifier.weight(1f))
                StatCard("GİDER", money(exp), Red, Modifier.weight(1f))
                StatCard("KALAN", money(inc - exp), if (inc - exp >= 0) Amber else Red, Modifier.weight(1f))
            }
        }
        item { CategoryBlock(rows) }
        item {
            val biggest = inRange.filterNot { it.isIncome }.maxByOrNull { it.amount }
            if (biggest != null) {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Card1)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("En yüksek harcama", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(biggest.title + " • " + money(biggest.amount), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    store: Store, budget: Double, tick: Int,
    updateBusy: Boolean, updateMessage: String, onCheckUpdate: () -> Unit,
    onBump: () -> Unit, onBudget: (Double) -> Unit
) {
    val ctx = LocalContext.current
    val notifOk = remember(tick) { notifAccess(ctx) }
    val smsOk = remember(tick) { smsGranted(ctx) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onBump() }
    var checkResult by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf(if (budget > 0) fmtInput(budget) else "") }
    var budgetMsg by remember { mutableStateOf("") }
    var sample by remember { mutableStateOf("") }
    var sampleResult by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Profil", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("Kâtip • Kişisel bütçe asistanın", fontSize = 12.sp, color = Muted)
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color(0xFF38577E)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF172B49))
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF294B78)), contentAlignment = Alignment.Center) {
                            Text("↻", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Kâtip güncellemesi", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                            Text("Yüklü sürüm: " + appVersion(ctx), fontSize = 11.sp, color = Muted)
                        }
                    }
                    Text("Tek dokunuşla yeni sürümü denetle. Yeni APK bulunursa indirme otomatik başlar.", fontSize = 12.sp, color = Muted)
                    Button(
                        onClick = onCheckUpdate,
                        enabled = !updateBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Text(if (updateBusy) "Denetleniyor…" else "GÜNCELLEMEYİ DENETLE", fontWeight = FontWeight.Bold)
                    }
                    if (updateMessage.isNotBlank()) {
                        Text(updateMessage, color = if (updateMessage.contains("güncel", true)) Green else Muted, fontSize = 12.sp)
                    }
                    Text("Android güvenliği nedeniyle kurulum aşamasında son onay telefonda istenir.", fontSize = 10.sp, color = Muted)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Edge), colors = CardDefaults.cardColors(containerColor = Card1)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("İşCep ekranından otomatik kayıt", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("İşCep bildirim göndermese bile, ödeme başlatıldı ekranındaki tutarı Kâtip okuyabilir. Erişilebilirlik izni yalnızca İşCep ekranı açıkken işlem metnini kontrol etmek için kullanılır.", fontSize = 12.sp, color = Muted)
                    OutlinedButton(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, modifier = Modifier.fillMaxWidth()) { Text("Kâtip ekran okuma iznini aç") }
                    Text("Android ayarlarında Kâtip hizmetini etkinleştirmen gerekir. İzin isteğe bağlıdır; istediğin zaman kapatabilirsin.", fontSize = 11.sp, color = Muted)
                }
            }
        }


        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Card1)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Otomatik takip izinleri", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Bildirim erişimi: " + if (notifOk) "AÇIK ✓" else "KAPALI", color = if (notifOk) Green else Red)
                    Button(onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }) { Text("Bildirim erişimini aç") }
                    Text("SMS izni: " + if (smsOk) "VERİLDİ ✓" else "YOK", color = if (smsOk) Green else Red)
                    Button(onClick = { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) }) { Text("SMS izni ver") }
                    OutlinedButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Uygulama ayarlarını aç") }
                    Text(
                        "Not: APK'yı kendin yüklediysen Android izinleri engelleyebilir. Uygulama ayarları → sağ üst ⋮ → " +
                            "\"Kısıtlı ayarlara izin ver\" seçeneğini aç, sonra izinleri tekrar dene.",
                        fontSize = 12.sp, color = Muted
                    )
                    Button(onClick = {
                        val n = notifAccess(ctx)
                        val s = smsGranted(ctx)
                        checkResult = when {
                            n && s -> "Tüm izinler tamam. Otomatik takip aktif."
                            n -> "Bildirim erişimi açık. SMS izni eksik."
                            s -> "SMS izni var. Bildirim erişimi eksik."
                            else -> "İki izin de eksik. Yukarıdaki butonlarla aç."
                        }
                        onBump()
                    }) { Text("İzinleri kontrol et") }
                    if (checkResult.isNotBlank()) Text(checkResult, fontSize = 13.sp)
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Card1)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aylık bütçe", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("Aylık harcama limiti (₺)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Button(onClick = {
                        val v = if (budgetText.isBlank()) 0.0 else BankParser.toDouble(budgetText)
                        if (v == null || v < 0) budgetMsg = "Geçerli bir tutar gir."
                        else { onBudget(v); budgetMsg = if (v == 0.0) "Bütçe kapatıldı." else "Bütçe kaydedildi." }
                    }) { Text("Bütçeyi kaydet") }
                    if (budgetMsg.isNotBlank()) Text(budgetMsg, fontSize = 13.sp, color = Muted)
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Card1)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mesaj deneme", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Bir banka SMS'ini yapıştır; Kâtip tutarı ve kategoriyi bulup ekler.", fontSize = 12.sp, color = Muted)
                    OutlinedTextField(value = sample, onValueChange = { sample = it }, minLines = 3, label = { Text("SMS / bildirim metni") })
                    Button(onClick = {
                        val r = BankParser.parse(sample)
                        val suggestion = r?.amount ?: BankParser.suggestForConfirmation(sample)
                        if (suggestion == null) sampleResult = "Bu metinde doğrulanabilecek bir tutar bulunamadı."
                        else {
                            val now = System.currentTimeMillis()
                            store.addPending(PendingReview(now, sample.trim().take(4000), suggestion, "deneme"))
                            sampleResult = "Tutar onayınıza sunuldu. Kaydetmek için açılan soruyu yanıtlayın."
                            sample = ""
                        }
                    }) { Text("Ayrıştır ve doğrula") }
                    if (sampleResult.isNotBlank()) Text(sampleResult, fontSize = 13.sp)
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Card1)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Veriler", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Tüm kayıtlar yalnızca bu telefonda saklanır. İnternete gönderilmez.", fontSize = 12.sp, color = Muted)
                    OutlinedButton(onClick = { confirmClear = true }) { Text("Tüm verileri sil", color = Red) }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Tüm veriler silinsin mi?") },
            text = { Text("Bu işlem geri alınamaz.") },
            confirmButton = { TextButton(onClick = { store.clear(); confirmClear = false }) { Text("Sil", color = Red) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("İptal") } }
        )
    }
}

// ---------------------------------------------------------------- DIALOG

@Composable
private fun PendingReviewDialog(
    item: PendingReview,
    onConfirm: (Double) -> Unit,
    onEdit: () -> Unit,
    onSkip: () -> Unit
) {
    var amount by remember(item.id) { mutableStateOf(fmtInput(item.suggestedAmount)) }
    var error by remember(item.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("İşlemi doğrulayalım") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bu mesajda şu tutarı buldum. Harcama/gelir tutarı bu mu?", color = Muted)
                Card(
                    border = BorderStroke(1.dp, Edge),
                    colors = CardDefaults.cardColors(containerColor = Card1)
                ) {
                    Text(item.text, Modifier.fillMaxWidth().padding(12.dp), fontSize = 12.sp, color = Muted)
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' }; error = "" },
                    label = { Text("Bulduğum tutar (₺)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (error.isNotBlank()) Text(error, color = Red, fontSize = 12.sp)
                Text("Yanlışsa “Düzelt” seçeneğiyle tutarı ve kategoriyi değiştirebilirsiniz.", fontSize = 12.sp, color = Muted)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = BankParser.toDouble(amount)
                if (value == null || value <= 0.0) error = "Geçerli bir tutar girin."
                else onConfirm(value)
            }) { Text("Evet, kaydet") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSkip) { Text("Atla") }
                TextButton(onClick = onEdit) { Text("Değil, düzelt") }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TxnDialog(initial: Txn?, defaultIncome: Boolean = false, onSave: (Txn) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var income by remember { mutableStateOf(initial?.isIncome ?: defaultIncome) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amount by remember { mutableStateOf(if (initial != null) fmtInput(initial.amount) else "") }
    var category by remember { mutableStateOf(initial?.category ?: "Market") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val cats = if (income) Categories.income else Categories.expense

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yeni işlem" else "İşlemi düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !income, onClick = { income = false; category = Categories.expense[0] }, label = { Text("Gider") })
                    FilterChip(selected = income, onClick = { income = true; category = Categories.income[0] }, label = { Text("Gelir") })
                }
                OutlinedTextField(value = title, onValueChange = { title = it; error = "" }, label = { Text("Ad") }, singleLine = true)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' }; error = "" },
                    label = { Text("Tutar (₺)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = category, onValueChange = {}, readOnly = true, label = { Text("Kategori") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        cats.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { category = c; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Not (isteğe bağlı)") }, minLines = 2)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Bu işlemi sil", color = Red) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = BankParser.toDouble(amount)
                if (title.isBlank()) error = "Adı yaz."
                else if (v == null || v <= 0.0) error = "Geçerli bir tutar gir."
                else {
                    val now = System.currentTimeMillis()
                    onSave(Txn(initial?.id ?: now, income, title.trim(), v, category, note.trim(), initial?.date ?: now, initial?.source ?: "manuel"))
                }
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}
