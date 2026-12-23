package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.ocr.ReceiptOcrEngine
import com.example.data.ocr.ReceiptParseResult
import com.example.domain.DateHelpers
import com.example.domain.MoneyFormatter
import com.example.ui.components.EditorialCalloutBlock
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuHairlineButton
import com.example.ui.theme.SakuTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ScannedReceiptConfirmed(
    val merchant: String,
    val totalSen: Long?,
    val dateMillis: Long?,
    val lineItemsSummary: String?,
    val savedImagePath: String?
)

@Composable
fun ReceiptScanDialog(
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (ScannedReceiptConfirmed) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = SakuTheme.colors

    var isProcessing by remember { mutableStateOf(false) }
    var parseResult by remember { mutableStateOf<ReceiptParseResult?>(null) }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Editable review fields
    var editMerchant by remember { mutableStateOf("") }
    var editTotal by remember { mutableStateOf("") }
    var editDateText by remember { mutableStateOf("") }

    fun runOcr(uri: Uri) {
        isProcessing = true
        errorMsg = null
        sourceUri = uri
        scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) { ReceiptOcrEngine.recognizeFromUri(context, uri) }
                val parsed = withContext(Dispatchers.Default) { ReceiptOcrEngine.parseReceiptText(raw) }
                parseResult = parsed
                editMerchant = parsed.merchant
                editTotal = parsed.totalSen?.let {
                    MoneyFormatter.splitParts(it).let { p -> "${p.first.replace(",", "")}${p.second}" }
                } ?: ""
                editDateText = parsed.dateMillis?.let { DateHelpers.formatFullDate(it) } ?: DateHelpers.formatFullDate(System.currentTimeMillis())
            } catch (e: Exception) {
                errorMsg = e.message ?: "On-device text recognition failed. Try a clearer photo."
            } finally {
                isProcessing = false
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runOcr(uri)
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) runOcr(uri)
    }

    fun launchCamera() {
        try {
            val dir = File(context.cacheDir, "receipt_scans").apply { mkdirs() }
            val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePicture.launch(uri)
        } catch (e: Exception) {
            errorMsg = "Camera unavailable: ${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else errorMsg = "Camera permission denied. You can still pick an image from your gallery."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (parseResult == null) "Scan receipt" else "Review extracted receipt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isProcessing) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Reading locally on device…", style = MaterialTheme.typography.bodyMedium)
                    }
                } else if (parseResult == null) {
                    Text(
                        "Text recognition runs offline on this device. Receipt images are never uploaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    SakuHairlineButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCamera()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("receipt_camera_btn")
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Take photo")
                    }
                    SakuHairlineButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("receipt_gallery_btn")
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose image")
                    }
                    errorMsg?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = c.negative)
                    }
                } else {
                    val result = parseResult!!
                    val confPct = (result.confidence * 100).toInt()
                    Text(
                        text = "Confidence: $confPct% · Please confirm before applying",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.needsReview) c.warning else c.positive
                    )
                    result.warning?.let { warn ->
                        EditorialCalloutBlock(accentColor = c.warning) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = "Needs review", tint = c.warning, modifier = Modifier.size(15.dp))
                                Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = editMerchant,
                        onValueChange = { editMerchant = it },
                        label = { Text("Merchant") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editTotal,
                        onValueChange = { editTotal = it },
                        label = { Text("Total ($currencyCode)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDateText,
                        onValueChange = { editDateText = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (result.lineItems.isNotEmpty()) {
                        HorizontalDivider(color = c.hairline)
                        EditorialSectionLabel("Detected items (${result.lineItems.size})")
                        result.lineItems.take(6).forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.description, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(MoneyFormatter.format(item.amountSen, currencyCode), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                        }
                    }
                    errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.negative) }
                }
            }
        },
        confirmButton = {
            if (parseResult != null) {
                TextButton(
                    onClick = {
                        val parsedSen = MoneyFormatter.parseToSen(editTotal)
                        if (parsedSen == null || parsedSen <= 0L) {
                            errorMsg = "Enter a valid total amount before applying."
                            return@TextButton
                        }
                        val itemsSummary = parseResult?.lineItems
                            ?.takeIf { it.isNotEmpty() }
                            ?.joinToString("\n") { "${it.description} — ${MoneyFormatter.format(it.amountSen, currencyCode)}" }
                        val parsedDate = DateHelpers.parseFlexibleDate(editDateText) ?: parseResult?.dateMillis
                        scope.launch {
                            val savedPath = sourceUri?.let { uri ->
                                withContext(Dispatchers.IO) { ReceiptOcrEngine.saveReceiptImageLocally(context, uri) }
                            }
                            onConfirm(
                                ScannedReceiptConfirmed(
                                    merchant = editMerchant.trim(),
                                    totalSen = parsedSen,
                                    dateMillis = parsedDate,
                                    lineItemsSummary = itemsSummary,
                                    savedImagePath = savedPath
                                )
                            )
                        }
                    },
                    modifier = Modifier.testTag("apply_receipt_btn")
                ) {
                    Text("Apply to entry", color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
