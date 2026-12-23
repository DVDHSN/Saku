package com.example.data.csv

import com.example.data.local.AccountEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import kotlin.math.abs

data class CsvColumnMapping(
    val dateCol: Int = 0,
    val merchantCol: Int = 1,
    val amountCol: Int = 2,
    val typeCol: Int = -1
)

data class CsvPreviewRow(
    val rowIndex: Int,
    val timestamp: Long?,
    val merchant: String,
    val amountSen: Long?,
    val type: String,
    val suggestedCategoryId: Long?,
    val suggestedCategoryName: String,
    val isDuplicate: Boolean,
    val error: String?,
    val includeDuplicate: Boolean = false
)

data class ParsedCsvDocument(
    val headers: List<String>,
    val rows: List<List<String>>,
    val mapping: CsvColumnMapping,
    val fileName: String,
    val sizeBytes: Long
)

object CsvEngine {

    fun parseCsvText(raw: String, fileName: String): ParsedCsvDocument {
        val allRows = mutableListOf<List<String>>()
        var curRow = mutableListOf<String>()
        val curField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < raw.length && raw[i + 1] == '"') {
                            curField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        curField.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    curRow.add(curField.toString().trim())
                    curField.clear()
                }
                ch == '\n' || ch == '\r' -> {
                    if (ch == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') i++
                    curRow.add(curField.toString().trim())
                    curField.clear()
                    if (curRow.any { it.isNotEmpty() }) {
                        allRows.add(curRow)
                    }
                    curRow = mutableListOf()
                }
                else -> curField.append(ch)
            }
            i++
        }
        curRow.add(curField.toString().trim())
        if (curRow.any { it.isNotEmpty() }) allRows.add(curRow)

        val headers = allRows.firstOrNull().orEmpty()
        val dataRows = if (allRows.size > 1) allRows.drop(1) else emptyList()
        val mapping = autoDetectMapping(headers)
        return ParsedCsvDocument(
            headers = headers,
            rows = dataRows,
            mapping = mapping,
            fileName = fileName,
            sizeBytes = raw.toByteArray(Charsets.UTF_8).size.toLong()
        )
    }

    fun autoDetectMapping(headers: List<String>): CsvColumnMapping {
        var dateCol = 0
        var merchantCol = if (headers.size > 1) 1 else 0
        var amountCol = if (headers.size > 2) 2 else 0
        var typeCol = -1

        headers.forEachIndexed { idx, h ->
            val lower = h.lowercase()
            when {
                lower.contains("date") || lower.contains("tarikh") -> dateCol = idx
                lower.contains("desc") || lower.contains("merchant") || lower.contains("payee") || lower.contains("narration") -> merchantCol = idx
                lower.contains("debit") || lower.contains("amount") || lower.contains("myr") || lower.contains("total") -> amountCol = idx
                lower.contains("type") || lower.contains("cr/dr") || lower.contains("direction") -> typeCol = idx
            }
        }
        return CsvColumnMapping(dateCol, merchantCol, amountCol, typeCol)
    }

    fun buildPreview(
        doc: ParsedCsvDocument,
        mapping: CsvColumnMapping,
        targetAccountId: Long,
        existingTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        autoCategorize: (String) -> Long?
    ): List<CsvPreviewRow> {
        val catMap = categories.associateBy { it.id }
        return doc.rows.mapIndexed { idx, cols ->
            val rawDate = cols.getOrNull(mapping.dateCol).orEmpty()
            val rawMerchant = cols.getOrNull(mapping.merchantCol).orEmpty().ifBlank { "Imported entry" }
            val rawAmount = cols.getOrNull(mapping.amountCol).orEmpty()
            val rawType = if (mapping.typeCol >= 0) cols.getOrNull(mapping.typeCol).orEmpty().lowercase() else ""

            val ts = DateHelpers.parseFlexibleDate(rawDate)
            val parsedSen = MoneyFormatter.parseToSen(rawAmount)

            val error = when {
                ts == null -> "Row ${idx + 2}: invalid date '$rawDate' (expected DD/MM/YYYY)"
                parsedSen == null || parsedSen == 0L -> "Row ${idx + 2}: invalid amount '$rawAmount'"
                else -> null
            }

            val type = when {
                rawType.contains("income") || rawType.contains("credit") || rawType == "cr" -> TransactionType.INCOME
                rawType.contains("expense") || rawType.contains("debit") || rawType == "dr" -> TransactionType.EXPENSE
                parsedSen != null && parsedSen > 0L && rawAmount.trim().startsWith("+") -> TransactionType.INCOME
                else -> TransactionType.EXPENSE
            }

            val absSen = parsedSen?.let { abs(it) }
            val isDup = if (ts != null && absSen != null) {
                val dk = DateHelpers.dayKey(ts)
                existingTransactions.any { ex ->
                    ex.accountId == targetAccountId &&
                        ex.amountSen == absSen &&
                        DateHelpers.dayKey(ex.timestamp) == dk
                }
            } else false

            val suggestedId = autoCategorize(rawMerchant)
            val suggestedName = suggestedId?.let { catMap[it]?.name } ?: "Uncategorised"

            CsvPreviewRow(
                rowIndex = idx + 2,
                timestamp = ts,
                merchant = rawMerchant,
                amountSen = absSen,
                type = type,
                suggestedCategoryId = suggestedId,
                suggestedCategoryName = suggestedName,
                isDuplicate = isDup,
                error = error
            )
        }
    }

    fun exportTransactionsCsv(
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>
    ): String {
        val acctMap = accounts.associateBy { it.id }
        val catMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("txn_date,type,merchant,category,account,to_account,amount,currency,tags,notes")
        for (tx in transactions.sortedByDescending { it.timestamp }) {
            val signedSen = if (tx.type == TransactionType.EXPENSE) -tx.amountSen else tx.amountSen
            val amtStr = "%.2f".format(java.util.Locale.US, signedSen / 100.0)
            val line = listOf(
                DateHelpers.formatCsvDate(tx.timestamp),
                tx.type,
                escapeCsv(tx.merchant),
                escapeCsv(catMap[tx.categoryId]?.name ?: ""),
                escapeCsv(acctMap[tx.accountId]?.name ?: ""),
                escapeCsv(acctMap[tx.toAccountId]?.name ?: ""),
                amtStr,
                tx.currency,
                escapeCsv(tx.tagsCsv),
                escapeCsv(tx.notes)
            ).joinToString(",")
            sb.appendLine(line)
        }
        return sb.toString()
    }

    private fun escapeCsv(v: String): String {
        return if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            "\"${v.replace("\"", "\"\"")}\""
        } else v
    }
}
