package com.example.bikecomp

import android.util.Xml
import org.osmdroid.util.GeoPoint
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

data class TrackPoint(
    val point: GeoPoint,
    val elevationM: Double,
    val distanceFromStartM: Double
)

object GpxParser {
    fun parse(inputStream: InputStream): List<TrackPoint> {
        val result = mutableListOf<ParsedTrackPoint>()
        val parser: XmlPullParser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var eventType = parser.eventType
        var currentTag: String? = null
        var lat: Double? = null
        var lon: Double? = null
        var ele: Double? = null
        var inTrkpt = false
        var totalDistM = 0.0
        var prevPoint: GeoPoint? = null

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "trkpt") {
                        lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                        lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                        ele = null
                        inTrkpt = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTrkpt && currentTag == "ele") {
                        ele = parser.text?.trim()?.toDoubleOrNull()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "trkpt") {
                        if (lat != null && lon != null) {
                            val pt = GeoPoint(lat, lon)
                            prevPoint?.let { totalDistM += it.distanceToAsDouble(pt) }
                            result.add(ParsedTrackPoint(pt, ele, totalDistM))
                            prevPoint = pt
                        }
                        inTrkpt = false
                    }
                    currentTag = null
                }
            }
            eventType = parser.next()
        }
        val elevations = interpolateElevations(result)
        return result.mapIndexed { index, point ->
            TrackPoint(point.point, elevations[index], point.distanceFromStartM)
        }
    }

    private data class ParsedTrackPoint(
        val point: GeoPoint,
        val elevationM: Double?,
        val distanceFromStartM: Double
    )

    private fun interpolateElevations(points: List<ParsedTrackPoint>): List<Double> {
        if (points.isEmpty()) return emptyList()

        val elevations = points.map { it.elevationM }.toMutableList()
        var segmentStart = elevations.indexOfFirst { it != null }
        if (segmentStart < 0) {
            return List(points.size) { 0.0 }
        }

        while (segmentStart > 0) {
            elevations[segmentStart - 1] = elevations[segmentStart]
            segmentStart--
        }

        var i = 0
        while (i < elevations.size) {
            if (elevations[i] != null) {
                i++
                continue
            }

            val before = i - 1
            var after = i + 1
            while (after < elevations.size && elevations[after] == null) {
                after++
            }
            if (after >= elevations.size) {
                elevations[i] = elevations[before]
            } else {
                val beforeElevation = elevations[before]!!
                val afterElevation = elevations[after]!!
                val beforeDistance = points[before].distanceFromStartM
                val afterDistance = points[after].distanceFromStartM
                val distanceSpan = (afterDistance - beforeDistance).coerceAtLeast(1.0)
                val fraction =
                    (points[i].distanceFromStartM - beforeDistance) / distanceSpan
                elevations[i] =
                    beforeElevation + (afterElevation - beforeElevation) * fraction
            }
            i++
        }

        return elevations.map { it ?: 0.0 }
    }
}
