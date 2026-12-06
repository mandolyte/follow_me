package com.followme.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.followme.app.model.Coordinate
import com.followme.app.model.WalkRecord
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object ExportFormats {

    private fun escapeXml(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun isoTimestamp(ms: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
    }

    fun buildGoogleMapsKml(walk: WalkRecord): String {
        val title = "Follow Me — Walk #${walk.walkNumber}"
        val km = String.format(Locale.US, "%.2f", walk.distanceMeters / 1000.0)
        val desc = "Distance: $km km | Time: ${GeoCompression.formatDuration(walk.durationMs)} | Points: ${walk.coordinates.size} (compressed from ${walk.rawPointCount})"

        val coordLines = walk.coordinates.joinToString("\n          ") { c ->
            String.format(
                Locale.US,
                "%.6f,%.6f,%.1f",
                c.lng,
                c.lat,
                c.altitude ?: 0.0
            )
        }

        val start = walk.coordinates.firstOrNull()
        val end = walk.coordinates.lastOrNull()

        val startPin = if (start != null) {
            """
    <Placemark>
      <name>Start</name>
      <Point>
        <coordinates>${String.format(Locale.US, "%.6f,%.6f,0", start.lng, start.lat)}</coordinates>
      </Point>
    </Placemark>"""
        } else {
            ""
        }

        val endPin = if (end != null && walk.coordinates.size > 1) {
            """
    <Placemark>
      <name>Finish</name>
      <Point>
        <coordinates>${String.format(Locale.US, "%.6f,%.6f,0", end.lng, end.lat)}</coordinates>
      </Point>
    </Placemark>"""
        } else {
            ""
        }

        return """<?xml version="1.0" encoding="UTF-8"?>
<kml xmlns="http://www.opengis.net/kml/2.2">
  <Document>
    <name>${escapeXml(title)}</name>
    <description>${escapeXml(desc)}</description>
    <Style id="followMeTrail">
      <LineStyle>
        <color>ff436c14</color>
        <width>4</width>
      </LineStyle>
    </Style>
    <Placemark>
      <name>${escapeXml(title)} Path</name>
      <styleUrl>#followMeTrail</styleUrl>
      <LineString>
        <tessellate>1</tessellate>
        <coordinates>
          $coordLines
        </coordinates>
      </LineString>
    </Placemark>$startPin$endPin
  </Document>
</kml>
"""
    }

    fun buildCoordinatesCsv(walk: WalkRecord): String {
        val sb = StringBuilder()
        sb.appendLine("point,latitude,longitude,timestamp_iso")
        walk.coordinates.forEachIndexed { idx, c ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%d,%.6f,%.6f,%s",
                    idx + 1,
                    c.lat,
                    c.lng,
                    isoTimestamp(c.timestamp)
                )
            )
        }
        return sb.toString()
    }

    fun buildCoordinatesGpx(walk: WalkRecord): String {
        val title = "Follow Me — Walk #${walk.walkNumber}"
        val pts = walk.coordinates.joinToString("\n") { c ->
            String.format(
                Locale.US,
                """      <trkpt lat="%.6f" lon="%.6f"><time>%s</time></trkpt>""",
                c.lat,
                c.lng,
                isoTimestamp(c.timestamp)
            )
        }
        return """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Follow Me" xmlns="http://www.topografix.com/GPX/1/1">
  <trk>
    <name>${escapeXml(title)}</name>
    <trkseg>
$pts
    </trkseg>
  </trk>
</gpx>
"""
    }

    fun buildPlainCoordinateList(coordinates: List<Coordinate>): String =
        coordinates.joinToString("\n") { c ->
            String.format(Locale.US, "%.6f, %.6f", c.lat, c.lng)
        }

    fun buildGoogleMapsRouteUrl(coordinates: List<Coordinate>): String? {
        if (coordinates.isEmpty()) return null
        if (coordinates.size == 1) {
            val p = coordinates.first()
            return String.format(
                Locale.US,
                "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f",
                p.lat,
                p.lng
            )
        }

        val origin = coordinates.first()
        val destination = coordinates.last()
        val interior = coordinates.subList(1, coordinates.size - 1)

        val maxWaypoints = 8
        val sampled: List<Coordinate> = if (interior.size > maxWaypoints) {
            (0 until maxWaypoints).map { i ->
                val idx = (((i + 1).toDouble() * (interior.size - 1)) / (maxWaypoints + 1)).roundToInt()
                interior[idx.coerceIn(0, interior.lastIndex)]
            }
        } else {
            interior
        }

        val builder = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("origin", String.format(Locale.US, "%.6f,%.6f", origin.lat, origin.lng))
            .appendQueryParameter("destination", String.format(Locale.US, "%.6f,%.6f", destination.lat, destination.lng))
            .appendQueryParameter("travelmode", "walking")

        if (sampled.isNotEmpty()) {
            val waypointsParam = sampled.joinToString("|") { p ->
                String.format(Locale.US, "%.6f,%.6f", p.lat, p.lng)
            }
            builder.appendQueryParameter("waypoints", waypointsParam)
        }

        return builder.build().toString()
    }

    fun shareExportFile(
        context: Context,
        filename: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, filename)
        file.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }
}
