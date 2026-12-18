package com.toffaha.halal

import org.json.JSONArray
import org.json.JSONObject

enum class Level { HARAM, DOUBTFUL }

/** One ingredient rule from data/rules.json */
data class Rule(
    val id: String,
    val level: Level,
    val label: String,
    val note: String,
    val match: List<String>,
    val except: List<String>,
    val veganOk: Boolean,
    /** level used for cosmetics (null = same as food); e.g. alcohol in cosmetics is only doubtful */
    val cosmeticLevel: Level? = null,
    val labelDe: String = "",
    val noteDe: String = "",
)

/** One verified entry from data/products.json */
data class Listed(
    val barcode: String,
    val name: String,
    val brand: String,
    val status: String,
    val source: String,
    val note: String,
    val url: String,
    val stores: String = "",
)

/** One source from data/resources.json */
data class Resource(
    val name: String,
    val country: String,
    val description: String,
    val url: String,
    val search: String,
)

/** Product data from Open Food Facts */
data class Product(
    val code: String,
    val name: String,
    val brand: String,
    val quantity: String,
    val ingredients: String,
    val labels: List<String>,
    val additives: List<String>,
    val analysis: List<String>,
    val categories: List<String>,
    val cosmetic: Boolean = false,
)

data class Finding(val level: Level, val label: String, val note: String, val matched: String)

enum class Verdict(
    val icon: String, val title: String, val subtitle: String, val color: Long,
    private val titleDe: String, private val subtitleDe: String,
) {
    HALAL_CERTIFIED("circle-check", "HALAL", "Halal certification label on product", 0xFF2F7A4B,
        "HALAL", "Halal-Siegel auf dem Produkt"),
    HALAL_LISTED("circle-check", "HALAL", "Confirmed in Halal database", 0xFF2F7A4B,
        "HALAL", "In der Halal-Datenbank bestätigt"),
    NO_HARAM_FOUND("check", "No haram ingredients found", "Not certified · based on ingredient check", 0xFF4E7A3A,
        "Keine Haram-Zutaten gefunden", "Nicht zertifiziert · basiert auf Zutatenprüfung"),
    DOUBTFUL("triangle-alert", "DOUBTFUL · Mashbooh", "Contains questionable ingredients", 0xFFA8650A,
        "ZWEIFELHAFT · Mashbooh", "Enthält fragliche Zutaten"),
    HARAM("octagon-x", "NOT HALAL", "Contains haram ingredients", 0xFFB3352B,
        "NICHT HALAL", "Enthält Haram-Zutaten"),
    UNKNOWN("circle-help", "Unknown", "No ingredient list available", 0xFF62645F,
        "Unbekannt", "Keine Zutatenliste vorhanden"),
    NOT_FOUND("circle-help", "Product not found", "Not in Open Food / Beauty Facts or Halal database", 0xFF62645F,
        "Produkt nicht gefunden", "Nicht in Open Food / Beauty Facts oder Halal-Datenbank");

    val titleL get() = L(title, titleDe)
    val subtitleL get() = L(subtitle, subtitleDe)
}

data class ScanResult(
    val barcode: String,
    val verdict: Verdict,
    val product: Product?,
    val listed: Listed?,
    val findings: List<Finding>,
    val reasons: List<String>,
    /** 📸 verdict made from a photo of the label (text read on the phone) */
    val photo: Boolean = false,
    val photoText: String = "",
    /** possible database matches found in the background from the name on the photo */
    val matches: List<Product> = emptyList(),
)

// ---------- JSON helpers ----------
fun JSONObject.str(k: String): String = if (!has(k) || isNull(k)) "" else optString(k, "").trim()

fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { optString(it, "") }.filter { it.isNotBlank() }

fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
