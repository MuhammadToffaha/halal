package com.toffaha.halal

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 📸 Photo check: for products that are not in any database.
 * The photo is read on the phone (ML Kit text recognition, works offline):
 *  - a barcode in the photo is looked up as usual
 *  - the ingredient list is cut out of the text and checked with data/rules.json
 *  - the product name is searched in Open Food Facts in the background (possible matches)
 */
object PhotoCheck {

    /** Where the camera app writes the photo (shared with it through the FileProvider). */
    fun newPhotoFile(ctx: Context): File =
        File(ctx.cacheDir, "photos").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            .let { File(it, "label-${System.currentTimeMillis()}.jpg") }

    data class Read(val text: String, val barcode: String?)

    suspend fun read(ctx: Context, uri: Uri): Read {
        val image = InputImage.fromFilePath(ctx, uri)          // handles EXIF rotation
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val scanner = BarcodeScanning.getClient()
        try {
            val text = recognizer.process(image).await().text
            val code = runCatching { scanner.process(image).await() }.getOrNull()
                ?.firstNotNullOfOrNull { b -> b.rawValue?.takeIf { v -> v.length >= 8 && v.all(Char::isDigit) } }
            return Read(text, code)
        } finally {
            recognizer.close(); scanner.close()
        }
    }

    // ---------- text → ingredients ----------
    private val start = Regex(
        "(zutaten|ingredients?|ingr[ée]dients?|ingredienti|ingredi[ëe]nten|ingredientes|sk[łl]adniki|zusammensetzung|inhaltsstoffe|ingredientai|složení|sastojci)\\s*[:：]?",
        RegexOption.IGNORE_CASE
    )
    private val stop = Regex(
        "(n[äa]hrwert|durchschnittliche|nutrition|valeurs? nutritionnelles|kann spuren|mindestens haltbar|zu verbrauchen|" +
            "hergestellt|vertrieb|vertrieben|gek[üu]hlt|lagern|aufbewahr|nettof[üu]llmenge|füllmenge|inverkehrbringer|allergiehinweis|" +
            "may contain|best before|store in|zubereitung|verwendung|hinweis:|warnhinweis)",
        RegexOption.IGNORE_CASE
    )

    /** Cuts the ingredient block out of the label text; falls back to the whole text. */
    fun ingredientsFrom(text: String): String {
        val flat = text.replace("\r", "").replace(Regex("-\\n(?=\\p{Ll})"), "").replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val m = start.find(flat) ?: return flat
        val rest = flat.substring(m.range.last + 1)
        val end = stop.find(rest)?.range?.first ?: rest.length
        val block = rest.substring(0, end).trim().trim(',', ';', '.')
        return if (block.length >= 15) block else flat
    }

    /** Words before "Zutaten" are usually the legal product name ("Vollmilchschokolade mit …"). */
    fun nameGuess(text: String): String {
        val flat = text.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val before = start.find(flat)?.let { flat.substring(0, it.range.first) } ?: flat.take(120)
        return before.split(Regex("[^\\p{L}\\d]+"))
            .filter { it.length >= 3 && !it.all(Char::isDigit) }
            .takeLast(6).joinToString(" ")
    }

    private val cosmeticWords = Regex("\\b(aqua|inci|parfum|glycerin|sodium laureth|cetearyl|tocopheryl acetate|phenoxyethanol)\\b", RegexOption.IGNORE_CASE)
    private val halalWord = Regex("(?<![\\p{L}])halal(?![\\p{L}])|حلال", RegexOption.IGNORE_CASE)
    private val notHalal = Regex("(nicht|not|kein|no)\\s+halal", RegexOption.IGNORE_CASE)

    /** Product built only from the photo text, ready for Analyzer.analyze */
    fun productFrom(code: String, text: String): Product {
        val ing = ingredientsFrom(text)
        val labels = if (halalWord.containsMatchIn(text) && !notHalal.containsMatchIn(text)) listOf("photo:halal") else emptyList()
        return Product(
            code = code, name = "", brand = "", quantity = "",
            ingredients = ing, labels = labels, additives = emptyList(), analysis = emptyList(), categories = emptyList(),
            cosmetic = cosmeticWords.containsMatchIn(ing),
        )
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
