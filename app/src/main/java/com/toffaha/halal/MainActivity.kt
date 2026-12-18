package com.toffaha.halal

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.init(this)
        UpdateWorker.schedule(this)
        setContent { HalalTheme { HalalApp() } }
    }

    override fun onStart() {
        super.onStart()
        AppPrefs.inForeground = true
    }

    override fun onStop() {
        super.onStop()
        AppPrefs.inForeground = false
        // 🤫 silent update right after leaving the app (at most once an hour), plus the daily check
        val p = getSharedPreferences("silent-update", MODE_PRIVATE)
        if (System.currentTimeMillis() - p.getLong("at", 0) > 3_600_000) {
            p.edit().putLong("at", System.currentTimeMillis()).apply()
            UpdateWorker.runSoon(this)
        }
    }
}

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(this, L("No app to open link", "Keine App zum Öffnen des Links"), Toast.LENGTH_SHORT).show()
    }
}

/** App-wide state: lookups, data and updates. */
class AppState(private val ctx: Context, private val scope: CoroutineScope) {
    val data = DataRepo(ctx)
    var result by mutableStateOf<ScanResult?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    /** bumps whenever the camera may start scanning again */
    var scanEpoch by mutableIntStateOf(0)

    var release by mutableStateOf<Updater.Release?>(null)
    var updateProgress by mutableStateOf<Float?>(null)
    var updateMsg by mutableStateOf<String?>(null)

    fun lookup(raw: String) {
        val code = raw.filter { it.isDigit() }
        if (code.length < 6) { error = L("Barcode looks invalid", "Barcode scheint ungültig"); return }
        val listed = data.find(code)
        if (listed != null) {
            // ⚡ instant answer from the on-phone list, then enrich with ingredients in the background
            error = null
            result = Analyzer.analyze(code, null, listed, data.rules)
            scope.launch {
                val product = runCatching { withContext(Dispatchers.IO) { OpenFoodFacts.product(code) } }.getOrNull()
                    ?: return@launch
                if (result?.barcode == code) result = Analyzer.analyze(code, product, listed, data.rules)
            }
            return
        }
        scope.launch {
            loading = true; error = null
            try {
                val product = withContext(Dispatchers.IO) { OpenFoodFacts.product(code) }
                result = Analyzer.analyze(code, product, listed, data.rules)
            } catch (e: Exception) {
                if (listed != null) result = Analyzer.analyze(code, null, listed, data.rules)
                else error = L("No connection to product database — try again", "Keine Verbindung zur Produktdatenbank — nochmal versuchen")
            } finally {
                loading = false
                if (result == null) scanEpoch++
            }
        }
    }

    /** 📸 check a product from a photo of its label (barcode = the one that was not found, if any) */
    fun photoCheck(uri: Uri, barcode: String = "") {
        scope.launch {
            loading = true; error = null; result = null
            try {
                val read = withContext(Dispatchers.IO) { PhotoCheck.read(ctx, uri) }
                if (read.text.isBlank() && read.barcode == null) {
                    error = L("Could not read text — take the photo closer, sharp and with good light", "Kein Text erkannt — näher, scharf und hell fotografieren")
                    return@launch
                }
                val code = read.barcode ?: barcode
                // a barcode in the photo that we know → normal answer, photo text as fallback ingredients
                val listed = if (code.isNotBlank()) data.find(code) else null
                val dbProduct = if (code.isNotBlank() && read.barcode != null && read.barcode != barcode)
                    runCatching { withContext(Dispatchers.IO) { OpenFoodFacts.product(code) } }.getOrNull() else null
                if (listed != null || (dbProduct != null && dbProduct.ingredients.isNotBlank())) {
                    result = Analyzer.analyze(code, dbProduct, listed, data.rules); return@launch
                }
                showPhoto(code, read.text)
                // 🔎 background: look for the product by the name on the label
                val q = PhotoCheck.nameGuess(read.text)
                if (q.length >= 4) {
                    val found = runCatching { withContext(Dispatchers.IO) { OpenFoodFacts.search(q) } }.getOrDefault(emptyList())
                        .filter { it.ingredients.isNotBlank() || it.labels.any { l -> l.contains("halal", true) } }.take(5)
                    if (found.isNotEmpty() && result?.photo == true) result = result?.copy(matches = found)
                }
            } catch (e: Exception) {
                error = L("Photo check failed: ", "Foto-Prüfung fehlgeschlagen: ") + (e.message ?: e.javaClass.simpleName)
            } finally {
                loading = false
                if (result == null) scanEpoch++
            }
        }
    }

    /** verdict from label text (also used after the user corrects the read text) */
    fun showPhoto(code: String, text: String) {
        val product = PhotoCheck.productFrom(code, text)
        val r = Analyzer.analyze(code.ifBlank { "📸" }, product, null, data.rules)
        val reasons = mutableListOf(L("📸 Checked from your photo of the label — check the read text below.", "📸 Aus deinem Foto der Packung geprüft — erkannten Text unten prüfen."))
        if (product.labels.isNotEmpty()) reasons += L("The word “halal” was read on the pack — confirm the certifier logo.", "Das Wort „Halal“ steht auf der Packung — Zertifizierer-Logo prüfen.")
        reasons += r.reasons.filterNot { it.startsWith(L("Label on pack: ", "Siegel auf Packung: ")) }
        result = r.copy(reasons = reasons, photo = true, photoText = text, matches = result?.matches ?: emptyList())
    }

    fun show(p: Product) {
        result = Analyzer.analyze(p.code, p, data.find(p.code), data.rules)
    }

    fun close() { result = null; error = null; scanEpoch++ }

    fun checkUpdate(manual: Boolean) {
        scope.launch {
            if (manual) updateMsg = L("Checking…", "Prüfe…")
            try {
                val r = withContext(Dispatchers.IO) { Updater.latest() }
                if (r != null && r.code > BuildConfig.VERSION_CODE) {
                    release = r; updateMsg = null
                } else if (manual) updateMsg = L("You have the latest version", "Du hast die neueste Version")
            } catch (e: Exception) {
                if (manual) updateMsg = L("Could not reach GitHub", "GitHub nicht erreichbar")
            }
        }
    }

    fun installUpdate() {
        val r = release ?: return
        if (updateProgress != null) return
        scope.launch {
            updateProgress = 0f; updateMsg = null
            try {
                val file = withContext(Dispatchers.IO) {
                    Updater.download(ctx, r.apkUrl) { p -> scope.launch { updateProgress = p } }
                }
                if (withContext(Dispatchers.IO) { Updater.install(ctx, file) }) updateMsg = L("Installing… app restarts by itself", "Installiere… App startet neu")
                else updateMsg = L("Allow installs from Halal, then tap Update again", "Installation für Halal erlauben, dann erneut auf Update tippen")
            } catch (e: Exception) {
                updateMsg = L("Download failed", "Download fehlgeschlagen")
            } finally {
                updateProgress = null
            }
        }
    }

    fun syncData() {
        scope.launch {
            val ok = data.refresh()
            Toast.makeText(ctx, if (ok) L("Data updated from GitHub", "Daten von GitHub aktualisiert") else L("Using offline data", "Offline-Daten werden genutzt"), Toast.LENGTH_SHORT).show()
        }
    }
}

enum class Tab(val icon: String, private val en: String, private val de: String) {
    SCAN("scan-barcode", "Scan", "Scannen"), SEARCH("search", "Search", "Suche"),
    SETTINGS("settings", "Settings", "Einstellungen");

    val label get() = L(en, de)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HalalApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AppState(ctx.applicationContext, scope) }
    var tab by remember { mutableStateOf(Tab.SCAN) }
    var showSources by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        state.data.loadLocal()
        state.checkUpdate(false)
        state.data.refresh()
    }
    BackHandler(enabled = state.result != null) { state.close() }
    BackHandler(enabled = state.result == null && showSources) { showSources = false }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { IslamicHeader() },
        bottomBar = {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t; showSources = false; state.close() },
                            icon = { LineIcon(t.icon, 22.dp) },
                            label = { Text(t.label, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            UpdateBanner(state)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val r = state.result
                when {
                    r != null -> ResultScreen(r, state)
                    tab == Tab.SCAN -> ScanScreen(state)
                    tab == Tab.SEARCH -> SearchScreen(state)
                    showSources -> SourcesScreen(state, onBack = { showSources = false })
                    else -> SettingsScreen(state, onSources = { showSources = true })
                }
            }
        }
    }

    // updates are silent: downloaded and installed in the background after you leave the app
}
