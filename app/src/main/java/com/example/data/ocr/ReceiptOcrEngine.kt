package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

data class ReceiptLineItem(
    val description: String,
    val amountSen: Long
)

data class ReceiptParseResult(
    val rawText: String,
    val merchant: String,
    val dateMillis: Long?,
    val totalSen: Long?,
    val lineItems: List<ReceiptLineItem>,
    val confidence: Float, // 0f..1f heuristic completeness & clarity
    val needsReview: Boolean,
    val warning: String?
)

object ReceiptOcrEngine {

    /**
     * Runs bundled on-device ML Kit Text Recognition (100% offline, never uploads images).
     */
    suspend fun recognizeFromUri(context: Context, uri: Uri): String {
        val image = InputImage.fromFilePath(context, uri)
        return recognizeImage(image)
    }

    suspend fun recognizeFromBitmap(bitmap: Bitmap): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognizeImage(image)
    }

    private suspend fun recognizeImage(image: InputImage): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    cont.resume(visionText.text)
                }
                .addOnFailureListener { e ->
                    cont.resumeWithException(e)
                }
                .addOnCompleteListener {
                    recognizer.close()
                }
        }
    }

    /**
     * Saves a receipt image securely inside the app's private filesDir/receipts directory.
     */
    fun saveReceiptImageLocally(context: Context, sourceUri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val dest = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteReceiptFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val f = File(path)
            if (f.exists()) f.delete()
        } catch (_: Exception) {
        }
    }

    /**
     * Pure-Kotlin deterministic receipt parser extracting merchant, date, total (exact sen),
     * and line items with transparent confidence scoring.
     */
    fun parseReceiptText(rawText: String): ReceiptParseResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return ReceiptParseResult(
                rawText = rawText,
                merchant = "",
                dateMillis = null,
                totalSen = null,
                lineItems = emptyList(),
                confidence = 0f,
                needsReview = true,
                warning = "No readable text detected. Please enter details manually."
            )
        }

        // 1. Merchant: first clean alphabetic heading line (skip receipt headers/numbers)
        val skipMerchantWords = listOf("tax invoice", "receipt", "official receipt", "cash bill", "sdn bhd", "tel:", "gst", "sst", "reg")
        val merchant = lines.take(6).firstOrNull { line ->
            val l = line.lowercase()
            line.length in 3..42 &&
                line.any { it.isLetter() } &&
                skipMerchantWords.none { l == it || l.startsWith("tel") || l.startsWith("date") } &&
                line.count { it.isDigit() } < line.length / 2
        } ?: lines.first().take(40)

        // 2. Date extraction
        val datePatterns = listOf(
            Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4})\b"""),
            Regex("""\b(\d{4}[/\-]\d{1,2}[/\-]\d{1,2})\b"""),
            Regex("""\b(\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{2,4})\b""", RegexOption.IGNORE_CASE)
        )
        var detectedDate: Long? = null
        for (line in lines) {
            for (regex in datePatterns) {
                val match = regex.find(line)?.groupValues?.getOrNull(1)
                if (match != null) {
                    val normalized = match.replace(Regex("""\b(\d{2})$""")) { "20${it.value}" }
                    val parsed = DateHelpers.parseFlexibleDate(match) ?: DateHelpers.parseFlexibleDate(normalized)
                    if (parsed != null) {
                        detectedDate = parsed
                        break
                    }
                }
            }
            if (detectedDate != null) break
        }

        // 3. Total amount (prefer explicit TOTAL/GRAND TOTAL/AMOUNT DUE lines, avoiding SUBTOTAL/CHANGE/CASH)
        val moneyRegex = Regex("""(?:RM|MYR|\$|€|£)?\s*(\d{1,3}(?:,\d{3})*\.\d{2})""", RegexOption.IGNORE_CASE)
        val totalKeywords = listOf("grand total", "total due", "amount due", "net total", "nett total", "total rm", "total", "jumlah")
        val excludeTotalKeywords = listOf("sub total", "subtotal", "sub-total", "cash", "change", "rounding", "discount", "tendered", "balance")

        var totalSen: Long? = null
        for (line in lines.asReversed()) {
            val l = line.lowercase()
            if (excludeTotalKeywords.any { l.contains(it) }) continue
            if (totalKeywords.any { l.contains(it) }) {
                val amtStr = moneyRegex.findAll(line).lastOrNull()?.groupValues?.getOrNull(1)
                val parsed = amtStr?.let { MoneyFormatter.parseToSen(it) }
                if (parsed != null && parsed > 0L) {
                    totalSen = parsed
                    break
                }
            }
        }

        // Fallback: largest plausible decimal money value on receipt (flagged for review!)
        var usedFallbackTotal = false
        if (totalSen == null) {
            val candidates = lines.flatMap { line ->
                val l = line.lowercase()
                if (excludeTotalKeywords.any { l.contains(it) }) emptyList()
                else moneyRegex.findAll(line).mapNotNull { MoneyFormatter.parseToSen(it.groupValues[1]) }.toList()
            }.filter { it in 10L..500_000_00L }
            if (candidates.isNotEmpty()) {
                totalSen = candidates.maxOrNull()
                usedFallbackTotal = true
            }
        }

        // 4. Individual line items (description followed by decimal price)
        val itemIgnore = listOf("total", "subtotal", "tax", "sst", "gst", "cash", "change", "visa", "master", "duitnow", "rounding", "balance", "jumlah")
        val lineItemRegex = Regex("""^(.{2,36}?)\s+(?:RM\s*)?(\d{1,3}(?:,\d{3})*\.\d{2})$""", RegexOption.IGNORE_CASE)
        val lineItems = lines.mapNotNull { line ->
            val l = line.lowercase()
            if (itemIgnore.any { l.contains(it) }) return@mapNotNull null
            val m = lineItemRegex.matchEntire(line) ?: return@mapNotNull null
            val desc = m.groupValues[1].trim()
            val price = MoneyFormatter.parseToSen(m.groupValues[2]) ?: return@mapNotNull null
            if (desc.any { it.isLetter() } && price > 0L && (totalSen == null || price <= totalSen)) {
                ReceiptLineItem(desc, price)
            } else null
        }.take(12)

        // 5. Confidence scoring
        var score = 0f
        if (merchant.isNotBlank()) score += 0.3f
        if (detectedDate != null) score += 0.25f
        if (totalSen != null) score += if (usedFallbackTotal) 0.2f else 0.45f
        val needsReview = usedFallbackTotal || totalSen == null || detectedDate == null || score < 0.8f

        val warning = when {
            totalSen == null -> "Could not detect total amount. Please verify and enter manually."
            usedFallbackTotal -> "Total was estimated from the largest amount found. Please confirm."
            detectedDate == null -> "Receipt date not detected — defaulting to today. Please review."
            else -> null
        }

        return ReceiptParseResult(
            rawText = rawText,
            merchant = merchant,
            dateMillis = detectedDate,
            totalSen = totalSen,
            lineItems = lineItems,
            confidence = score.coerceIn(0f, 1f),
            needsReview = needsReview,
            warning = warning
        )
    }
}
