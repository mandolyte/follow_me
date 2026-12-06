package com.followme.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.followme.app.model.WalkRecord
import com.followme.app.util.ExportFormats

@Composable
fun ExportDialog(
    walk: WalkRecord,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val slug = "follow-me-walk-${walk.walkNumber}"

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FollowMeColors.Surface,
            border = BorderStroke(1.dp, FollowMeColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = "Export Walk #${walk.walkNumber}",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = FollowMeColors.Ink
                    )
                    Text(
                        text = "${walk.coordinates.size} compressed coordinates ready for Google Maps",
                        fontSize = 12.sp,
                        color = FollowMeColors.MutedInk
                    )
                }

                // Primary: KML for Google My Maps
                Button(
                    onClick = {
                        val kml = ExportFormats.buildGoogleMapsKml(walk)
                        ExportFormats.shareExportFile(
                            context = context,
                            filename = "$slug.kml",
                            mimeType = "application/vnd.google-earth.kml+xml",
                            content = kml,
                            chooserTitle = "Export KML for Google My Maps"
                        )
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FollowMeColors.Forest,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Export KML (Google My Maps)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // CSV & GPX row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val csv = ExportFormats.buildCoordinatesCsv(walk)
                            ExportFormats.shareExportFile(
                                context = context,
                                filename = "$slug.csv",
                                mimeType = "text/csv",
                                content = csv,
                                chooserTitle = "Export CSV Coordinates"
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FollowMeColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Export CSV", color = FollowMeColors.Ink, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val gpx = ExportFormats.buildCoordinatesGpx(walk)
                            ExportFormats.shareExportFile(
                                context = context,
                                filename = "$slug.gpx",
                                mimeType = "application/gpx+xml",
                                content = gpx,
                                chooserTitle = "Export GPX Track"
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FollowMeColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Export GPX", color = FollowMeColors.Ink, fontSize = 13.sp)
                    }
                }

                // Copy Lat/Lng pairs to clipboard
                OutlinedButton(
                    onClick = {
                        val plain = ExportFormats.buildPlainCoordinateList(walk.coordinates)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Follow Me Coordinates", plain)
                        )
                        Toast.makeText(
                            context,
                            "Copied ${walk.coordinates.size} coordinate pairs",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FollowMeColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Copy Lat, Lng Pairs", color = FollowMeColors.Ink, fontSize = 13.sp)
                }

                // Open directly in Google Maps app
                val mapsUrl = ExportFormats.buildGoogleMapsRouteUrl(walk.coordinates)
                if (mapsUrl != null) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl))
                            context.startActivity(intent)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FollowMeColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            "Open Route in Google Maps",
                            color = FollowMeColors.Forest,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = FollowMeColors.MutedInk)
                    }
                }
            }
        }
    }
}
