package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.local.AccountEntity
import com.example.data.local.BalanceHistoryEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.GoalContributionEntity
import com.example.data.local.ImportHistoryEntity
import com.example.data.local.ManualAssetEntity
import com.example.data.local.ManualLiabilityEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.RecurringBillEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.TagEntity
import com.example.data.local.TransactionEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LedgerSnapshot(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val tags: List<TagEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val contributions: List<GoalContributionEntity>,
    val history: List<ImportHistoryEntity>,
    val rules: List<MerchantRuleEntity>,
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val bills: List<RecurringBillEntity> = emptyList(),
    val assets: List<ManualAssetEntity> = emptyList(),
    val liabilities: List<ManualLiabilityEntity> = emptyList(),
    val balanceHistory: List<BalanceHistoryEntity> = emptyList(),
    val exportedAt: Long = System.currentTimeMillis()
)

object BackupCrypto {
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEYSTORE_ALIAS = "saku_local_vault_master"

    /**
     * Ensures an Android Keystore AES-256-GCM key exists for local cryptographic integrity checks.
     */
    fun ensureKeystoreVaultKey(): Boolean {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!ks.containsAlias(KEYSTORE_ALIAS)) {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                val spec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun hashPin(pin: String): String {
        val salt = "saku_vault_pin_salt_v1".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hash = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return true
        return MessageDigest.isEqual(
            hashPin(pin).toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    /**
     * Encrypts plaintext JSON snapshot using PBKDF2-HMAC-SHA256 + AES-256-GCM authenticated encryption.
     */
    fun encryptSnapshot(snapshot: LedgerSnapshot, password: String): String {
        require(password.length >= 6) { "Backup password must be at least 6 characters." }
        val json = serializeSnapshot(snapshot).toByteArray(Charsets.UTF_8)
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(json)

        val envelope = JSONObject().apply {
            put("format", "SAKU_BACKUP_V1")
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iter", PBKDF2_ITERATIONS)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }
        return envelope.toString()
    }

    fun decryptSnapshot(encodedEnvelope: String, password: String): LedgerSnapshot {
        val env = JSONObject(encodedEnvelope)
        require(env.optString("format") == "SAKU_BACKUP_V1") { "Unrecognised backup format." }
        val iter = env.optInt("iter", PBKDF2_ITERATIONS)
        val salt = Base64.decode(env.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(env.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(env.getString("data"), Base64.NO_WRAP)

        val key = deriveKey(password, salt, iter)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return deserializeSnapshot(String(plaintext, Charsets.UTF_8))
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun serializeSnapshot(s: LedgerSnapshot): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", s.exportedAt)

        root.put("accounts", JSONArray().apply {
            s.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type)
                    put("startingBalanceSen", a.startingBalanceSen)
                    put("currency", a.currency)
                    put("iconKey", a.iconKey)
                    put("colorKey", a.colorKey)
                    put("lastFour", a.lastFour)
                    put("isArchived", a.isArchived)
                    put("createdAt", a.createdAt)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            s.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("kind", c.kind)
                    put("iconKey", c.iconKey)
                    put("colorKey", c.colorKey)
                    put("sortOrder", c.sortOrder)
                    put("isArchived", c.isArchived)
                })
            }
        })
        root.put("tags", JSONArray().apply {
            s.tags.forEach { t -> put(JSONObject().apply { put("id", t.id); put("name", t.name) }) }
        })
        root.put("transactions", JSONArray().apply {
            s.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("amountSen", t.amountSen)
                    put("currency", t.currency)
                    put("type", t.type)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("accountId", t.accountId)
                    put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                    put("merchant", t.merchant)
                    put("description", t.description)
                    put("timestamp", t.timestamp)
                    put("notes", t.notes)
                    put("tagsCsv", t.tagsCsv)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                    put("receiptPath", t.receiptPath ?: JSONObject.NULL)
                    put("receiptItemsSummary", t.receiptItemsSummary ?: JSONObject.NULL)
                })
            }
        })
        root.put("budgets", JSONArray().apply {
            s.budgets.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("monthKey", b.monthKey)
                    put("limitSen", b.limitSen)
                    put("alertThresholdPercent", b.alertThresholdPercent)
                })
            }
        })
        root.put("goals", JSONArray().apply {
            s.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("targetSen", g.targetSen)
                    put("monthlyTargetSen", g.monthlyTargetSen)
                    put("targetDateMillis", g.targetDateMillis ?: JSONObject.NULL)
                    put("iconKey", g.iconKey)
                    put("colorKey", g.colorKey)
                    put("isPriority", g.isPriority)
                    put("createdAt", g.createdAt)
                })
            }
        })
        root.put("contributions", JSONArray().apply {
            s.contributions.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("goalId", c.goalId)
                    put("amountSen", c.amountSen)
                    put("note", c.note)
                    put("timestamp", c.timestamp)
                })
            }
        })
        root.put("history", JSONArray().apply {
            s.history.forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("fileName", h.fileName)
                    put("accountId", h.accountId)
                    put("rowsImported", h.rowsImported)
                    put("rowsSkipped", h.rowsSkipped)
                    put("rowsFailed", h.rowsFailed)
                    put("timestamp", h.timestamp)
                })
            }
        })
        root.put("rules", JSONArray().apply {
            s.rules.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("merchantPattern", r.merchantPattern)
                    put("categoryId", r.categoryId)
                })
            }
        })
        root.put("subscriptions", JSONArray().apply {
            s.subscriptions.forEach { sub ->
                put(JSONObject().apply {
                    put("id", sub.id)
                    put("name", sub.name)
                    put("provider", sub.provider)
                    put("amountSen", sub.amountSen)
                    put("frequency", sub.frequency)
                    put("customIntervalDays", sub.customIntervalDays)
                    put("nextPaymentMillis", sub.nextPaymentMillis)
                    put("categoryId", sub.categoryId ?: JSONObject.NULL)
                    put("accountId", sub.accountId ?: JSONObject.NULL)
                    put("status", sub.status)
                    put("reminderEnabled", sub.reminderEnabled)
                    put("reminderDaysBefore", sub.reminderDaysBefore)
                    put("notes", sub.notes)
                    put("createdAt", sub.createdAt)
                })
            }
        })
        root.put("bills", JSONArray().apply {
            s.bills.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("amountSen", b.amountSen)
                    put("dueDateMillis", b.dueDateMillis)
                    put("frequency", b.frequency)
                    put("customIntervalDays", b.customIntervalDays)
                    put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("accountId", b.accountId ?: JSONObject.NULL)
                    put("lastPaidMillis", b.lastPaidMillis ?: JSONObject.NULL)
                    put("lastPaidAmountSen", b.lastPaidAmountSen ?: JSONObject.NULL)
                    put("linkedTransactionId", b.linkedTransactionId ?: JSONObject.NULL)
                    put("reminderEnabled", b.reminderEnabled)
                    put("reminderDaysBefore", b.reminderDaysBefore)
                    put("notes", b.notes)
                    put("createdAt", b.createdAt)
                })
            }
        })
        root.put("assets", JSONArray().apply {
            s.assets.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("category", a.category)
                    put("currentValueSen", a.currentValueSen)
                    put("notes", a.notes)
                    put("updatedAt", a.updatedAt)
                })
            }
        })
        root.put("liabilities", JSONArray().apply {
            s.liabilities.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("name", l.name)
                    put("category", l.category)
                    put("balanceSen", l.balanceSen)
                    put("originalAmountSen", l.originalAmountSen)
                    put("monthlyPaymentSen", l.monthlyPaymentSen)
                    put("notes", l.notes)
                    put("updatedAt", l.updatedAt)
                })
            }
        })
        root.put("balanceHistory", JSONArray().apply {
            s.balanceHistory.forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("recordType", h.recordType)
                    put("entityId", h.entityId)
                    put("valueSen", h.valueSen)
                    put("note", h.note)
                    put("timestamp", h.timestamp)
                })
            }
        })
        return root.toString()
    }

    fun deserializeSnapshot(json: String): LedgerSnapshot {
        val root = JSONObject(json)
        val accounts = root.optJSONArray("accounts")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                AccountEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    type = o.getString("type"),
                    startingBalanceSen = o.getLong("startingBalanceSen"),
                    currency = o.optString("currency", "MYR"),
                    iconKey = o.optString("iconKey", "bank"),
                    colorKey = o.optString("colorKey", "emerald"),
                    lastFour = o.optString("lastFour", ""),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val categories = root.optJSONArray("categories")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                CategoryEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    kind = o.getString("kind"),
                    iconKey = o.optString("iconKey", "category"),
                    colorKey = o.optString("colorKey", "emerald"),
                    sortOrder = o.optInt("sortOrder", i),
                    isArchived = o.optBoolean("isArchived", false)
                )
            }
        } ?: emptyList()

        val tags = root.optJSONArray("tags")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TagEntity(id = o.getLong("id"), name = o.getString("name"))
            }
        } ?: emptyList()

        val transactions = root.optJSONArray("transactions")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                TransactionEntity(
                    id = o.getLong("id"),
                    amountSen = o.getLong("amountSen"),
                    currency = o.optString("currency", "MYR"),
                    type = o.getString("type"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    accountId = o.getLong("accountId"),
                    toAccountId = if (o.isNull("toAccountId")) null else o.getLong("toAccountId"),
                    merchant = o.optString("merchant", ""),
                    description = o.optString("description", ""),
                    timestamp = o.getLong("timestamp"),
                    notes = o.optString("notes", ""),
                    tagsCsv = o.optString("tagsCsv", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    receiptPath = if (o.isNull("receiptPath")) null else o.optString("receiptPath").takeIf { it.isNotEmpty() },
                    receiptItemsSummary = if (o.isNull("receiptItemsSummary")) null else o.optString("receiptItemsSummary").takeIf { it.isNotEmpty() }
                )
            }
        } ?: emptyList()

        val budgets = root.optJSONArray("budgets")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                BudgetEntity(
                    id = o.getLong("id"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    monthKey = o.getString("monthKey"),
                    limitSen = o.getLong("limitSen"),
                    alertThresholdPercent = o.optInt("alertThresholdPercent", 80)
                )
            }
        } ?: emptyList()

        val goals = root.optJSONArray("goals")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavingsGoalEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    targetSen = o.getLong("targetSen"),
                    monthlyTargetSen = o.optLong("monthlyTargetSen", 0L),
                    targetDateMillis = if (o.isNull("targetDateMillis")) null else o.getLong("targetDateMillis"),
                    iconKey = o.optString("iconKey", "savings"),
                    colorKey = o.optString("colorKey", "emerald"),
                    isPriority = o.optBoolean("isPriority", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val contributions = root.optJSONArray("contributions")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                GoalContributionEntity(
                    id = o.getLong("id"),
                    goalId = o.getLong("goalId"),
                    amountSen = o.getLong("amountSen"),
                    note = o.optString("note", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val history = root.optJSONArray("history")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ImportHistoryEntity(
                    id = o.getLong("id"),
                    fileName = o.getString("fileName"),
                    accountId = o.getLong("accountId"),
                    rowsImported = o.getInt("rowsImported"),
                    rowsSkipped = o.getInt("rowsSkipped"),
                    rowsFailed = o.getInt("rowsFailed"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val rules = root.optJSONArray("rules")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                MerchantRuleEntity(
                    id = o.getLong("id"),
                    merchantPattern = o.getString("merchantPattern"),
                    categoryId = o.getLong("categoryId")
                )
            }
        } ?: emptyList()

        val subscriptions = root.optJSONArray("subscriptions")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SubscriptionEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    provider = o.optString("provider", ""),
                    amountSen = o.getLong("amountSen"),
                    frequency = o.optString("frequency", "MONTHLY"),
                    customIntervalDays = o.optInt("customIntervalDays", 30),
                    nextPaymentMillis = o.getLong("nextPaymentMillis"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                    status = o.optString("status", "ACTIVE"),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    reminderDaysBefore = o.optInt("reminderDaysBefore", 2),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val bills = root.optJSONArray("bills")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                RecurringBillEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    amountSen = o.getLong("amountSen"),
                    dueDateMillis = o.getLong("dueDateMillis"),
                    frequency = o.optString("frequency", "MONTHLY"),
                    customIntervalDays = o.optInt("customIntervalDays", 30),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                    lastPaidMillis = if (o.isNull("lastPaidMillis")) null else o.getLong("lastPaidMillis"),
                    lastPaidAmountSen = if (o.isNull("lastPaidAmountSen")) null else o.getLong("lastPaidAmountSen"),
                    linkedTransactionId = if (o.isNull("linkedTransactionId")) null else o.getLong("linkedTransactionId"),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    reminderDaysBefore = o.optInt("reminderDaysBefore", 3),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val assets = root.optJSONArray("assets")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ManualAssetEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "OTHER"),
                    currentValueSen = o.getLong("currentValueSen"),
                    notes = o.optString("notes", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val liabilities = root.optJSONArray("liabilities")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ManualLiabilityEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "LOAN"),
                    balanceSen = o.getLong("balanceSen"),
                    originalAmountSen = o.optLong("originalAmountSen", 0L),
                    monthlyPaymentSen = o.optLong("monthlyPaymentSen", 0L),
                    notes = o.optString("notes", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        val balanceHistory = root.optJSONArray("balanceHistory")?.let { arr ->
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                BalanceHistoryEntity(
                    id = o.getLong("id"),
                    recordType = o.getString("recordType"),
                    entityId = o.optLong("entityId", 0L),
                    valueSen = o.getLong("valueSen"),
                    note = o.optString("note", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } ?: emptyList()

        return LedgerSnapshot(
            accounts = accounts,
            categories = categories,
            tags = tags,
            transactions = transactions,
            budgets = budgets,
            goals = goals,
            contributions = contributions,
            history = history,
            rules = rules,
            subscriptions = subscriptions,
            bills = bills,
            assets = assets,
            liabilities = liabilities,
            balanceHistory = balanceHistory,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis())
        )
    }
}
