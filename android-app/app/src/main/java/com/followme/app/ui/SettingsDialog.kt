package com.followme.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.followme.app.model.AppSettings
import com.followme.app.model.DistanceUnit
import com.followme.app.util.GeoCompression

@Composable
fun SettingsDialog(
    settings: AppSettings,
    savedWalkCount: Int,
    onSelectUnit: (DistanceUnit) -> Unit,
    onUpdateMaxWalks: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var limitText by remember(settings.maxSavedWalks) {
        mutableStateOf(settings.maxSavedWalks.toString())
    }

    val effectiveLimit = limitText.toIntOrNull()
        ?.let { GeoCompression.clampMaxSavedWalks(it) }
        ?: settings.maxSavedWalks
    val willTrimCount = (savedWalkCount - effectiveLimit).coerceAtLeast(0)

    fun applyIfSafe(nextLimit: Int) {
        val clamped = GeoCompression.clampMaxSavedWalks(nextLimit)
        limitText = clamped.toString()
        if (clamped >= savedWalkCount) {
            onUpdateMaxWalks(clamped)
        }
    }

    fun closeAndCommit() {
        if (effectiveLimit != settings.maxSavedWalks) {
            onUpdateMaxWalks(effectiveLimit)
        }
        onDismiss()
    }

    Dialog(onDismissRequest = { closeAndCommit() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FollowMeColors.Surface,
            border = BorderStroke(1.dp, FollowMeColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column {
                    Text(
                        text = "Settings",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = FollowMeColors.Ink
                    )
                    Text(
                        text = "Stored in metric; displayed in your chosen units",
                        fontSize = 12.sp,
                        color = FollowMeColors.MutedInk
                    )
                }

                // Miles vs Kilometers (immediate update)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Display Units",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FollowMeColors.Ink
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFECEEEB), RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UnitSegmentButton(
                            label = "Miles",
                            selected = settings.unit == DistanceUnit.MILES,
                            onClick = { onSelectUnit(DistanceUnit.MILES) },
                            modifier = Modifier.weight(1f)
                        )
                        UnitSegmentButton(
                            label = "Kilometers",
                            selected = settings.unit == DistanceUnit.KILOMETERS,
                            onClick = { onSelectUnit(DistanceUnit.KILOMETERS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Rolling walk datasets to persist (1..99)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Rolling Walk Datasets to Persist",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FollowMeColors.Ink
                        )
                        Text(
                            text = "Keep 1–99 walks; new walks overwrite the oldest once full.",
                            fontSize = 12.sp,
                            color = FollowMeColors.MutedInk
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { applyIfSafe(effectiveLimit - 1) },
                            enabled = effectiveLimit > GeoCompression.MIN_SAVED_WALKS,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
                        }

                        OutlinedTextField(
                            value = limitText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(2)
                                if (digits.isEmpty()) {
                                    limitText = ""
                                } else {
                                    val num = digits.toInt().coerceAtMost(GeoCompression.MAX_ALLOWED_WALKS)
                                    limitText = num.toString()
                                    if (num >= GeoCompression.MIN_SAVED_WALKS && num >= savedWalkCount) {
                                        onUpdateMaxWalks(num)
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier.width(84.dp)
                        )

                        OutlinedButton(
                            onClick = { applyIfSafe(effectiveLimit + 1) },
                            enabled = effectiveLimit < GeoCompression.MAX_ALLOWED_WALKS,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase")
                        }

                        Text(
                            text = "max 99",
                            fontSize = 12.sp,
                            color = FollowMeColors.MutedInk
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(7, 14, 30, 99).forEach { preset ->
                            val isChosen = effectiveLimit == preset
                            OutlinedButton(
                                onClick = { applyIfSafe(preset) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isChosen) FollowMeColors.ForestLight else Color.White,
                                    contentColor = if (isChosen) FollowMeColors.Forest else FollowMeColors.MutedInk
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isChosen) FollowMeColors.Forest else FollowMeColors.Border
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "$preset",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    if (willTrimCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFF7ED),
                            border = BorderStroke(1.dp, Color(0xFFFED7AA))
                        ) {
                            Text(
                                text = "Tapping Done will remove the $willTrimCount oldest saved ${if (willTrimCount == 1) "walk" else "walks"}.",
                                fontSize = 12.sp,
                                color = Color(0xFF9A3412),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = { closeAndCommit() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FollowMeColors.Forest,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Done",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color.White else Color.Transparent,
            contentColor = if (selected) FollowMeColors.Ink else FollowMeColors.MutedInk
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = if (selected) 1.dp else 0.dp
        ),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
        modifier = modifier.height(42.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
