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
        val result = mutableListOf<TrackPoint>()
        val parser: XmlPullParser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var eventType = parser.eventType
        var currentTag: String? = null
        var lat: Double? = null
        var lon: Double? = null
        var ele = 0.0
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
                        ele = 0.0
                        inTrkpt = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTrkpt && currentTag == "ele") {
                        ele = parser.text?.trim()?.toDoubleOrNull() ?: 0.0
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "trkpt") {
                        if (lat != null && lon != null) {
                            val pt = GeoPoint(lat, lon)
                            prevPoint?.let { totalDistM += it.distanceToAsDouble(pt) }
                            result.add(TrackPoint(pt, ele, totalDistM))
                            prevPoint = pt
                        }
                        inTrkpt = false
                    }
                    currentTag = null
                }
            }
            eventType = parser.next()
        }
        return result
    }
}
