package com.toffaha.halal

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider

/** 📸 "Take photo" + 🖼️ "From gallery" buttons → AppState.photoCheck */
@Composable
fun PhotoButtons(state: AppState, barcode: String = "", big: Boolean = false) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending; if (ok && u != null) state.photoCheck(u, barcode)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) state.photoCheck(u, barcode)
    }
    val take = {
        val f = PhotoCheck.newPhotoFile(ctx)
        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        pending = u
        runCatching { camera.launch(u) }.onFailure { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        Unit
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(onClick = take, modifier = Modifier.weight(2f).heightIn(min = if (big) 52.dp else 44.dp)) {
            LineIcon("camera", 18.dp); Spacer(Modifier.width(8.dp)); Text(L("Photo of ingredients", "Zutaten fotografieren"), fontSize = if (big) 16.sp else 14.sp)
        }
        OutlinedButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.weight(1f).heightIn(min = if (big) 52.dp else 44.dp)) {
            LineIcon("image", 18.dp); Spacer(Modifier.width(6.dp)); Text(L("Gallery", "Galerie"), fontSize = 14.sp)
        }
    }
}

/** Shown on "not found" / "unknown" results */
@Composable
fun PhotoInvite(state: AppState, barcode: String) {
    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L("📸 Check it from a photo", "📸 Per Foto prüfen"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(L("Take a sharp photo of the ingredient list (Zutaten) on the back. The app reads it, checks every ingredient and searches the product in the background.",
                "Fotografiere die Zutatenliste auf der Rückseite scharf. Die App liest sie, prüft jede Zutat und sucht das Produkt im Hintergrund."),
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PhotoButtons(state, barcode, big = true)
        }
    }
}

/** On photo results: the read text (editable → re-check) and possible matches from the database */
@Composable
fun PhotoDetails(r: ScanResult, state: AppState) {
    var text by remember(r.photoText) { mutableStateOf(PhotoCheck.ingredientsFrom(r.photoText)) }
    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L("Ingredients read from photo", "Aus dem Foto gelesene Zutaten"), fontWeight = FontWeight.Bold)
            Text(L("Fix any misread word, then check again.", "Falsch gelesene Wörter korrigieren, dann erneut prüfen."), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), textStyle = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { state.showPhoto(r.barcode.takeIf { it != "📸" } ?: "", "Zutaten: $text") }, modifier = Modifier.weight(1f)) {
                    Text(L("Check again", "Erneut prüfen"))
                }
            }
            PhotoButtons(state, r.barcode.takeIf { it != "📸" } ?: "")
        }
    }
    if (r.matches.isNotEmpty()) {
        Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(L("🔎 Maybe it is one of these?", "🔎 Ist es vielleicht eins davon?"), fontWeight = FontWeight.Bold)
                r.matches.forEach { p ->
                    val halal = p.labels.any { it.contains("halal", true) }
                    Row(Modifier.fillMaxWidth().clickable { state.show(p) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name.ifBlank { p.code }, fontWeight = FontWeight.SemiBold)
                            Text(listOf(p.brand, p.quantity).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (halal) Text("✅ Halal", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFF2F7A4B))
                        Spacer(Modifier.width(6.dp)); Text("›", fontSize = 22.sp)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(2.dp))
}
