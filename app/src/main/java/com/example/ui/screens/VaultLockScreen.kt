package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
        error = null
        if (digit == "BACK") {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            entered = entered.dropLast(1)
            return
        }
        if (entered.length < 4) {
            entered += digit
            if (entered.length == 4) {
                if (BackupCrypto.verifyPin(entered, storedPinHash)) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUnlocked()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    error = "Incorrect PIN. Try again."
                    entered = ""
                }
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.accentTint.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked vault",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                EditorialSectionLabel(text = "Saku vault")
                Text(
                    "Enter PIN to unlock",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { i ->
                        val filled = i < entered.length
                        val dotSize by animateDpAsState(
                            targetValue = if (filled) 12.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            label = "pin_dot_size_$i"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                error != null -> c.negative
                                filled -> MaterialTheme.colorScheme.primary
                                else -> c.hairline
                            },
                            label = "pin_dot_color_$i"
                        )
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = error ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.negative,
                    modifier = Modifier.height(18.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HorizontalDivider(
                    color = c.hairline.copy(alpha = 0.55f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "BACK")
                ).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { d ->
                            if (d.isEmpty()) {
                                Spacer(modifier = Modifier.weight(1f).height(64.dp))
                            } else {
                                val isBack = d == "BACK"
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = false, radius = 34.dp)
                                        ) { press(d) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isBack) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                            contentDescription = "Delete digit",
                                            tint = c.textSecondary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    } else {
                                        Text(
                                            text = d,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = FiraCode,
                                                fontWeight = FontWeight.Normal
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground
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
