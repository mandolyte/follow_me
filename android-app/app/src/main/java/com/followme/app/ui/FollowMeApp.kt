package com.followme.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.followme.app.data.WalkRepository
import com.followme.app.service.WalkTrackingService
import com.followme.app.util.GeoCompression

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowMeApp() {
    val context = LocalContext.current
    val settings by WalkRepository.settings.collectAsStateWithLifecycle()
    val walks by WalkRepository.walks.collectAsStateWithLifecycle()
    val active by WalkRepository.activeWalk.collectAsStateWithLifecycle()
    val lastSavedWalkId by WalkRepository.lastSavedWalkId.collectAsStateWithLifecycle()
    val overwroteNotice by WalkRepository.overwroteNotice.collectAsStateWithLifecycle()

    var selectedWalkId by remember { mutableStateOf<String?>(null) }
    var pickerExpanded by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var exportOpen by remember { mutableStateOf(false) }

    // Keep selectedWalkId pointing to latest whenever a new walk is saved or current selection is deleted
    LaunchedEffect(walks, lastSavedWalkId) {
        if (lastSavedWalkId != null && walks.any { it.id == lastSavedWalkId }) {
            selectedWalkId = lastSavedWalkId
        } else if (selectedWalkId == null || walks.none { it.id == selectedWalkId }) {
            selectedWalkId = walks.firstOrNull()?.id
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val hasFine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val hasCoarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasFine || hasCoarse) {
            WalkTrackingService.start(context)
        } else {
            Toast.makeText(
                context,
                "Location permission is required to record your walk.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun requestStartWalk() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (hasFine && hasNotif) {
            WalkTrackingService.start(context)
            return
        }

        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotif) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    val isLive = active.isRecording
    val mostRecentWalk = walks.firstOrNull()
    val displayedWalk = if (isLive) null else walks.firstOrNull { it.id == selectedWalkId } ?: mostRecentWalk

    val distanceMeters = if (isLive) active.distanceMeters else displayedWalk?.distanceMeters ?: 0.0
    val durationMs = if (isLive) active.elapsedMs else displayedWalk?.durationMs ?: 0L
    val avgSpeedMps = if (isLive) active.averageSpeedMps else displayedWalk?.averageSpeedMps ?: 0.0
    val pointCount = if (isLive) active.coordinates.size else displayedWalk?.coordinates?.size ?: 0
    val rawPointCount = if (isLive) active.rawPointCount else displayedWalk?.rawPointCount ?: 0

    val (distVal, distUnit) = GeoCompression.formatDistance(distanceMeters, settings.unit)
    val (speedVal, speedUnit) = GeoCompression.formatSpeed(avgSpeedMps, settings.unit)
    val compressionPct = GeoCompression.calculateCompressionPercent(rawPointCount, pointCount)

    // Export is disabled after Start is pressed and becomes active once Stop is pressed
    val canExport = !isLive && displayedWalk != null && displayedWalk.coordinates.isNotEmpty()
    val justSavedThisWalk = !isLive && lastSavedWalkId != null && displayedWalk?.id == lastSavedWalkId

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FollowMeColors.Canvas)
            .statusBarsPadding()
    ) {
        // Compact Top Bar
        Surface(
            color = FollowMeColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Follow Me",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = FollowMeColors.Ink
                    )

                    OutlinedButton(
                        onClick = { settingsOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FollowMeColors.Border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = FollowMeColors.Tile,
                            contentColor = FollowMeColors.Ink
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = FollowMeColors.MutedInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Settings",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                HorizontalDivider(color = FollowMeColors.Border, thickness = 1.dp)
            }
        }

        // Single-Screen Body: Main Card -> Dataset Picker -> Start / Stop / Export Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (overwroteNotice != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FollowMeColors.Surface,
                    border = BorderStroke(1.dp, FollowMeColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = overwroteNotice!!,
                            fontSize = 12.sp,
                            color = FollowMeColors.Ink,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { WalkRepository.dismissOverwroteNotice() }) {
                            Text("Dismiss", color = FollowMeColors.Forest, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Unified Main Walk Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FollowMeColors.Surface,
                border = BorderStroke(1.dp, FollowMeColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        isLive -> "Current Walk"
                                        displayedWalk != null -> "Walk #${displayedWalk.walkNumber}"
                                        else -> "New Walk"
                                    },
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FollowMeColors.Ink
                                )
                                if (!isLive && displayedWalk != null && displayedWalk.id == mostRecentWalk?.id) {
                                    Text(
                                        text = "· Latest",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FollowMeColors.Forest
                                    )
                                }
                            }

                            Text(
                                text = when {
                                    isLive -> active.statusMessage
                                    displayedWalk != null -> GeoCompression.formatWalkDate(displayedWalk.startedAt)
                                    else -> "Press Start below to begin recording your walk"
                                },
                                fontSize = 12.sp,
                                color = FollowMeColors.MutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isLive && displayedWalk != null) {
                            IconButton(
                                onClick = { WalkRepository.deleteWalk(displayedWalk.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete walk",
                                    tint = FollowMeColors.MutedInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Inline Walk Saved confirmation right after Stop
                    if (justSavedThisWalk && displayedWalk != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FollowMeColors.ForestLight,
                            border = BorderStroke(1.dp, FollowMeColors.ForestBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = FollowMeColors.Forest,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Walk #${displayedWalk.walkNumber} saved",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FollowMeColors.ForestDark
                                    )
                                }
                                Text(
                                    text = "${walks.size}/${settings.maxSavedWalks} stored",
                                    fontSize = 12.sp,
                                    color = FollowMeColors.ForestDark
                                )
                            }
                        }
                    }

                    // Distance Walked block
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FollowMeColors.Tile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Distance walked",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FollowMeColors.MutedInk
                                )
                                Text(
                                    text = distVal,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FollowMeColors.Ink
                                )
                            }
                            Text(
                                text = distUnit,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = FollowMeColors.MutedInk,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }

                    // Time Walked + Average Speed row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FollowMeColors.Tile,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Time walked",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FollowMeColors.MutedInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = GeoCompression.formatDuration(durationMs),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FollowMeColors.Ink
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FollowMeColors.Tile,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Average speed",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FollowMeColors.MutedInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = speedVal,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FollowMeColors.Ink
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = speedUnit,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FollowMeColors.MutedInk,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = FollowMeColors.Divider, thickness = 1.dp)

                    // Quiet Compression Summary (no coordinates displayed on screen)
                    val summaryText = buildString {
                        append("$pointCount ${if (pointCount == 1) "point" else "points"} stored")
                        append(" · $rawPointCount GPS ${if (rawPointCount == 1) "sample" else "samples"}")
                        if (compressionPct > 0) {
                            append(" · $compressionPct% compressed")
                        }
                    }
                    Text(
                        text = summaryText,
                        fontSize = 12.sp,
                        color = FollowMeColors.MutedInk
                    )
                }
            }

            // Dataset Picker (Below the Main Card, ordered Latest -> Oldest)
            if (walks.isNotEmpty()) {
                val activeSelection = walks.firstOrNull { it.id == selectedWalkId } ?: walks.first()
                val selIdx = walks.indexOfFirst { it.id == activeSelection.id }
                val (selDistVal, selDistUnit) = GeoCompression.formatDistance(
                    activeSelection.distanceMeters,
                    settings.unit
                )
                val selectedLabel = buildString {
                    if (selIdx == 0) append("Latest · ")
                    append("Walk #${activeSelection.walkNumber} — ")
                    append(GeoCompression.formatWalkDate(activeSelection.startedAt))
                    append(" ($selDistVal $selDistUnit)")
                }

                ExposedDropdownMenuBox(
                    expanded = pickerExpanded && !isLive,
                    onExpandedChange = { if (!isLive) pickerExpanded = !pickerExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isLive,
                        singleLine = true,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = pickerExpanded && !isLive)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FollowMeColors.Surface,
                            unfocusedContainerColor = FollowMeColors.Surface,
                            disabledContainerColor = FollowMeColors.Surface,
                            focusedBorderColor = FollowMeColors.Forest,
                            unfocusedBorderColor = FollowMeColors.Border,
                            disabledBorderColor = FollowMeColors.Border
                        ),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = pickerExpanded && !isLive,
                        onDismissRequest = { pickerExpanded = false }
                    ) {
                        walks.forEachIndexed { idx, walk ->
                            val (dVal, dUnit) = GeoCompression.formatDistance(
                                walk.distanceMeters,
                                settings.unit
                            )
                            val rowLabel = buildString {
                                if (idx == 0) append("Latest · ")
                                append("Walk #${walk.walkNumber} — ")
                                append(GeoCompression.formatWalkDate(walk.startedAt))
                                append(" ($dVal $dUnit)")
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = rowLabel,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    selectedWalkId = walk.id
                                    WalkRepository.clearLastSavedBanner()
                                    pickerExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Start / Stop / Export Action Row directly below dataset picker (no empty space)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { requestStartWalk() },
                    enabled = !isLive,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FollowMeColors.Forest,
                        contentColor = Color.White,
                        disabledContainerColor = FollowMeColors.DisabledGreenBg,
                        disabledContentColor = FollowMeColors.DisabledGreenFg
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Start", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { WalkTrackingService.stop(context) },
                    enabled = isLive,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FollowMeColors.StopRed,
                        contentColor = Color.White,
                        disabledContainerColor = FollowMeColors.DisabledRedBg,
                        disabledContentColor = FollowMeColors.DisabledRedFg
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { exportOpen = true },
                    enabled = canExport,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FollowMeColors.ExportDark,
                        contentColor = Color.White,
                        disabledContainerColor = FollowMeColors.DisabledDarkBg,
                        disabledContentColor = FollowMeColors.DisabledDarkFg
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (settingsOpen) {
        SettingsDialog(
            settings = settings,
            savedWalkCount = walks.size,
            onSelectUnit = { WalkRepository.updateUnit(it) },
            onUpdateMaxWalks = { WalkRepository.updateMaxSavedWalks(it) },
            onDismiss = { settingsOpen = false }
        )
    }

    if (exportOpen && displayedWalk != null) {
        ExportDialog(
            walk = displayedWalk,
            onDismiss = { exportOpen = false }
        )
    }
}
