package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.csv.CsvColumnMapping
import com.example.data.csv.ParsedCsvDocument
import com.example.data.ocr.ReceiptOcrEngine
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Inflater

data class PdfExtractionOutcome(
    val document: ParsedCsvDocument?,
    val usedOcrFallback: Boolean = false,
    val extractedLineCount: Int = 0,
    val error: String? = null
)

/**
 * Local-only PDF bank statement parser.
 * 1. First extracts text from digital PDF content streams (including FlateDecode).
 * 2. If little text is found (scanned PDF), renders pages with Android PdfRenderer and runs on-device ML Kit OCR.
 * 3. Parses flexible multi-bank transaction rows (date, description, amount/debit/credit, optional balance).
 */
object PdfStatementEngine {

    suspend fun extractStatementFromUri(context: Context, uri: Uri, fileName: String): PdfExtractionOutcome {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return PdfExtractionOutcome(null, error = "Could not open the selected PDF file.")
        } catch (e: Exception) {
            return PdfExtractionOutcome(null, error = "Unable to read PDF: ${e.message}")
        }

        if (bytes.size < 8 || String(bytes.copyOfRange(0, 5), Charsets.ISO_8859_1) != "%PDF-") {
            return PdfExtractionOutcome(null, error = "This file is not a valid PDF document.")
        }

        val digitalText = extractDigitalPdfText(bytes)
        var parsedRows = parseStatementLines(digitalText)
        var usedOcr = false

        // Scanned PDF or unsupported font encoding fallback via local PdfRenderer + ML Kit OCR
        if (parsedRows.isEmpty()) {
            val ocrText = runLocalPdfOcr(context, bytes, maxPages = 6)
            if (ocrText.isNotBlank()) {
                usedOcr = true
                parsedRows = parseStatementLines(ocrText)
            }
        }

        if (parsedRows.isEmpty()) {
            return PdfExtractionOutcome(
                document = null,
                usedOcrFallback = usedOcr,
                error = "Could not detect transaction rows in this PDF statement format. Try exporting CSV from your bank or verify the PDF is not password-protected."
            )
        }

        val doc = ParsedCsvDocument(
            headers = listOf("Date", "Description", "Amount", "Type"),
            rows = parsedRows,
            mapping = CsvColumnMapping(dateCol = 0, merchantCol = 1, amountCol = 2, typeCol = 3),
            fileName = fileName,
            sizeBytes = bytes.size.toLong()
        )
        return PdfExtractionOutcome(
            document = doc,
            usedOcrFallback = usedOcr,
            extractedLineCount = parsedRows.size
        )
    }

    /**
     * Pure-Kotlin digital PDF content stream extractor (handles raw & FlateDecode streams).
     */
    fun extractDigitalPdfText(pdfBytes: ByteArray): String {
        val raw = String(pdfBytes, Charsets.ISO_8859_1)
        val out = StringBuilder()
        var searchIdx = 0

        while (searchIdx < raw.length) {
            val streamStart = raw.indexOf("stream", searchIdx)
            if (streamStart == -1) break

            // Make sure it's not "endstream"
            if (streamStart >= 3 && raw.substring(streamStart - 3, streamStart) == "end") {
                searchIdx = streamStart + 6
                continue
            }

            var dataStart = streamStart + 6
            if (dataStart < raw.length && raw[dataStart] == '\r') dataStart++
            if (dataStart < raw.length && raw[dataStart] == '\n') dataStart++

            val streamEnd = raw.indexOf("endstream", dataStart)
            if (streamEnd == -1) break

            var dataEnd = streamEnd
            while (dataEnd > dataStart && (raw[dataEnd - 1] == '\n' || raw[dataEnd - 1] == '\r')) {
                dataEnd--
            }

            val slice = pdfBytes.copyOfRange(dataStart, dataEnd)
            val content = tryInflate(slice) ?: String(slice, Charsets.ISO_8859_1)

            if (content.contains("BT") && content.contains("ET")) {
                out.append(extractTextOperators(content)).append('\n')
            }
            searchIdx = streamEnd + 9
        }
        return out.toString()
    }

    private fun tryInflate(data: ByteArray): String? {
        return try {
            val inflater = Inflater()
            inflater.setInput(data)
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                baos.write(buf, 0, count)
            }
            inflater.end()
            if (baos.size() > 0) baos.toString("ISO-8859-1") else null
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTextOperators(stream: String): String {
        val sb = StringBuilder()
        val btRegex = Regex("""BT\b(.*?)\bET""", setOf(RegexOption.DOT_MATCHES_ALL))
        val literalRegex = Regex("""\((?:\\.|[^\\)])*\)""")

        for (block in btRegex.findAll(stream)) {
            val text = block.groupValues[1]
            for (line in text.lines()) {
                if (line.contains("Td") || line.contains("TD") || line.contains("T*") || line.contains("Tm")) {
                    if (sb.isNotEmpty() && sb.last() != '\n') sb.append(' ')
                }
                val literals = literalRegex.findAll(line).map {
                    unescapePdfLiteral(it.value.substring(1, it.value.length - 1))
                }.toList()
                if (literals.isNotEmpty()) {
                    sb.append(literals.joinToString(""))
                    if (line.trim().endsWith("'") || line.trim().endsWith("\"") || line.trim().endsWith("Tj") || line.trim().endsWith("TJ")) {
                        sb.append('\n')
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun unescapePdfLiteral(s: String): String =
        s.replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
            .replace("\\n", " ")
            .replace("\\r", " ")
            .replace("\\t", " ")

    private suspend fun runLocalPdfOcr(context: Context, pdfBytes: ByteArray, maxPages: Int): String {
        val tempFile = File(context.cacheDir, "tmp_statement_${System.currentTimeMillis()}.pdf")
        return try {
            FileOutputStream(tempFile).use { it.write(pdfBytes) }
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val fullText = StringBuilder()
            val count = renderer.pageCount.coerceAtMost(maxPages)
            for (i in 0 until count) {
                val page = renderer.openPage(i)
                val scale = 2
                val bmp = Bitmap.createBitmap(
                    (page.width * scale).coerceAtMost(2000),
                    (page.height * scale).coerceAtMost(2800),
                    Bitmap.Config.ARGB_8888
                )
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                fullText.append(ReceiptOcrEngine.recognizeFromBitmap(bmp)).append('\n')
                bmp.recycle()
            }
            renderer.close()
            pfd.close()
            fullText.toString()
        } catch (_: Exception) {
            ""
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /**
     * Flexible multi-bank transaction line parser.
     * Supports:
     * - "12/06/2026 GRABFOOD KUALA LUMPUR -24.50 1,200.00"
     * - "12 Jun 2026  SALARY DEPOSIT  4,000.00 CR  5,200.00"
     * - "2026-06-12 | TNB ELECTRICITY | 128.40 DR"
     */
    fun parseStatementLines(rawText: String): List<List<String>> {
        val dateStartRegex = Regex(
            """^(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4}|\d{4}[/\-]\d{1,2}[/\-]\d{1,2}|\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*(?:\s+\d{2,4})?)\s+(.+)$""",
            RegexOption.IGNORE_CASE
        )
        val amountTokenRegex = Regex("""([+\-]?(?:RM\s*)?\d{1,3}(?:,\d{3})*\.\d{2})\s*(CR|DR)?""", RegexOption.IGNORE_CASE)
        val skipLines = listOf("opening balance", "closing balance", "balance b/f", "balance c/f", "total debit", "total credit", "statement date", "page ")

        val results = mutableListOf<List<String>>()
        for (rawLine in rawText.lines()) {
            val line = rawLine.trim().replace(Regex("""\s+"""), " ")
            if (line.length < 10) continue
            val lower = line.lowercase()
            if (skipLines.any { lower.contains(it) }) continue

            val match = dateStartRegex.matchEntire(line) ?: continue
            val dateStr = match.groupValues[1].trim()
            val rest = match.groupValues[2].trim()

            // Verify date parses (if year missing like "12 Jun", append current year)
            val parsedDate = DateHelpers.parseFlexibleDate(dateStr)
                ?: DateHelpers.parseFlexibleDate("$dateStr ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}")
                ?: continue

            val amountMatches = amountTokenRegex.findAll(rest).toList()
            if (amountMatches.isEmpty()) continue

            // If 2+ monetary columns exist, assume the last one is running Balance and the second-to-last is Transaction Amount
            val txMatch = if (amountMatches.size >= 2) amountMatches[amountMatches.size - 2] else amountMatches.last()
            val rawAmt = txMatch.groupValues[1].replace("RM", "", ignoreCase = true).replace(" ", "")
            val crDr = txMatch.groupValues[2].uppercase()

            val merchant = rest.substring(0, txMatch.range.first)
                .trim(' ', '-', '|', '\t', ':')
                .ifBlank { "Bank transaction" }

            val signedSen = MoneyFormatter.parseToSen(rawAmt.removePrefix("+").removePrefix("-")) ?: continue
            if (signedSen <= 0L) continue

            val type = when {
                crDr == "CR" || rawAmt.startsWith("+") || lower.contains("salary") || lower.contains("deposit") || lower.contains("dividend") || lower.contains("refund") -> "Income"
                crDr == "DR" || rawAmt.startsWith("-") -> "Expense"
                else -> "Expense"
            }

            val formattedDate = DateHelpers.formatCsvDate(parsedDate)
            val amountStr = MoneyFormatter.splitParts(signedSen).let { "${it.first.replace(",", "")}${it.second}" }
            results.add(listOf(formattedDate, merchant, amountStr, type))
        }
        return results
    }
}
