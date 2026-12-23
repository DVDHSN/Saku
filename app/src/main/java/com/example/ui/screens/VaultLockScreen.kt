package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.security.BackupCrypto
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.SakuCategoryBadge
import com.example.ui.theme.FiraCode
import com.example.ui.theme.SakuTheme

@Composable
fun VaultLockScreen(
    storedPinHash: String,
    onUnlocked: () -> Unit
) {
    val c = SakuTheme.colors
    val haptic = LocalHapticFeedback.current
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun press(digit: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        error = null
        if (digit == "BACK") {
            entered = entered.dropLast(1)
            return
        }
        if (entered.length < 4) {
            entered += digit
            if (entered.length == 4) {
                if (BackupCrypto.verifyPin(entered, storedPinHash)) {
                    onUnlocked()
                } else {
                    error = "Incorrect PIN. Try again."
                    entered = ""
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SakuCategoryBadge(
                    icon = Icons.Outlined.Lock,
                    contentDescription = "Locked vault",
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = c.accentTint,
                    size = 58.dp
                )
                EditorialSectionLabel(text = "Saku Local Vault")
                Text(
                    "Enter PIN to unlock",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    repeat(4) { i ->
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(if (filled) 14.dp else 12.dp)
                                .clip(CircleShape)
                                .background(
                                    if (error != null) c.negative
                                    else if (filled) MaterialTheme.colorScheme.primary
                                    else c.surfaceElevated
                                )
                        )
                    }
                }
                if (error != null) {
                    Surface(
                        shape = CircleShape,
                        color = c.negativeTint
                    ) {
                        Text(
                            text = error!!,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = c.negative,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "BACK")
                ).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { d ->
                            if (d.isEmpty()) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val isBack = d == "BACK"
                                Surface(
                                    onClick = { press(d) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isBack) c.accentTint.copy(alpha = 0.65f) else c.surfaceElevated,
                                    contentColor = if (isBack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isBack) {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.Backspace,
                                                contentDescription = "Delete digit"
                                            )
                                        } else {
                                            Text(
                                                d,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontFamily = FiraCode,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
