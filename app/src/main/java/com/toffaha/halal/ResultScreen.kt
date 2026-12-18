package com.toffaha.halal

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ResultScreen(r: ScanResult, state: AppState) {
    val ctx = LocalContext.current
    val color = Color(r.verdict.color)
    var showIngredients by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Verdict card
        Card(
            colors = CardDefaults.cardColors(containerColor = color),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LineIcon(r.verdict.icon, 44.dp, Color.White)
                Text(r.verdict.titleL, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(r.verdict.subtitleL, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
                if (r.verdict == Verdict.HALAL_CERTIFIED || r.verdict == Verdict.HALAL_LISTED)
                    Text("حلال", color = Color.White.copy(alpha = 0.9f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            }
        }

        // Product
        val name = r.product?.name?.ifBlank { null } ?: r.listed?.name?.ifBlank { null } ?: L("Unknown product", "Unbekanntes Produkt")
        val brand = listOfNotNull(
            r.product?.brand?.ifBlank { null } ?: r.listed?.brand?.ifBlank { null },
            r.product?.quantity?.ifBlank { null }
        ).joinToString(" · ")
        Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp)) {
                Text("$name", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (brand.isNotBlank()) Text("$brand")
                Text(if (r.barcode == "📸") L("📸 From photo", "📸 Aus Foto") else "${r.barcode}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (r.reasons.isNotEmpty()) {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(L("Why", "Warum"), fontWeight = FontWeight.Bold)
                    r.reasons.forEach { Text(it) }
                    r.listed?.url?.takeIf { it.isNotBlank() }?.let { u ->
                        TextButton(onClick = { ctx.openUrl(u) }) { Text(L("Open certificate / source", "Zertifikat / Quelle öffnen")) }
                    }
                }
            }
        }

        if (r.findings.isNotEmpty()) {
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(L("Ingredients flagged", "Auffällige Zutaten"), fontWeight = FontWeight.Bold)
                    r.findings.forEach { f ->
                        Row {
                            Box(Modifier.padding(top = 7.dp, end = 10.dp).size(8.dp).background(if (f.level == Level.HARAM) Color(0xFFB3352B) else Color(0xFFA8650A), androidx.compose.foundation.shape.CircleShape))
                            Column {
                                Text("${f.label}  ·  “${f.matched}”", fontWeight = FontWeight.SemiBold)
                                if (f.note.isNotBlank()) Text(f.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (r.photo) PhotoDetails(r, state)
        else if (r.verdict == Verdict.NOT_FOUND || r.verdict == Verdict.UNKNOWN) PhotoInvite(state, r.barcode)

        if (!r.photo) r.product?.ingredients?.takeIf { it.isNotBlank() }?.let { ing ->
            Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp)) {
                    TextButton(onClick = { showIngredients = !showIngredients }) {
                        Text(if (showIngredients) L("Hide ingredients", "Zutaten ausblenden") else L("Show ingredients", "Zutaten anzeigen"))
                    }
                    if (showIngredients) Text(ing, fontSize = 13.sp)
                }
            }
        }

        Button(onClick = { state.close() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(L("Scan next product", "Nächstes Produkt scannen"), fontSize = 16.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (r.barcode != "📸") OutlinedButton(onClick = { ctx.openUrl(OpenFoodFacts.productUrl(r.barcode, r.product?.cosmetic == true)) }, modifier = Modifier.weight(1f)) {
                Text(if (r.product?.cosmetic == true) "Beauty Facts" else "Food Facts")
            }
            OutlinedButton(onClick = { ctx.openUrl(reportUrl(r)) }, modifier = Modifier.weight(1f)) {
                Text(L("Add / correct", "Hinzufügen / korrigieren"))
            }
        }

        Text(
            L(
                "Guidance only. Certified status comes from the certifier (logo on pack or your Halal database). " +
                    "Ingredient checks follow common European halal-certifier criteria; when in doubt, ask the certifier or a scholar.",
                "Nur zur Orientierung. Ein Zertifikat gibt nur der Zertifizierer (Logo auf der Packung oder deine Halal-Datenbank). " +
                    "Die Zutatenprüfung folgt gängigen Kriterien europäischer Halal-Zertifizierer; im Zweifel Zertifizierer oder Gelehrten fragen."
            ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** Opens a pre-filled GitHub issue so the product can be added to data/products.json */
fun reportUrl(r: ScanResult): String {
    val name = r.product?.name ?: r.listed?.name ?: ""
    val brand = r.product?.brand ?: r.listed?.brand ?: ""
    return "${Config.REPO_URL}/issues/new?template=product.yml" +
        "&title=${Net.enc("Product: $name ${r.barcode}".trim())}" +
        "&barcode=${Net.enc(r.barcode)}&name=${Net.enc(name)}&brand=${Net.enc(brand)}" +
        "&app_verdict=${Net.enc(r.verdict.title)}"
}
