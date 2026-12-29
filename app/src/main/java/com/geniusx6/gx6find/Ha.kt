// GX6 Find — Home Assistant client. Reads person.* and device_tracker.*
// entities (your iPhone via the HA app / OwnTracks shows up here, natively,
// no iCloud sign-in needed).
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class HaEntity(
    val entityId: String,
    val name: String,
    val state: String,
    val lat: Double?,
    val lng: Double?,
    val battery: Int?,
    val accuracyM: Double?,
    val updatedMs: Long,
    val isPerson: Boolean
)

sealed class HaResult {
    data class Ok(val entities: List<HaEntity>) : HaResult()
    data class Err(val message: String) : HaResult()
}

object Ha {
    fun fetch(baseUrl: String, token: String): HaResult {
        if (baseUrl.isBlank() || token.isBlank()) return HaResult.Err("Not set up yet")
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(baseUrl.trimEnd('/') + "/api/states")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 12000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 401 || code == 403) {
                return HaResult.Err("Home Assistant said no — the token is wrong or was deleted. Make a new long-lived token and paste it in Settings.")
            }
            if (code !in 200..299) return HaResult.Err("Home Assistant answered $code. Check the server address in Settings.")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            HaResult.Ok(parse(body))
        } catch (e: Exception) {
            HaResult.Err("Can't reach your Home Assistant. Check the address, that the server is up, and that this phone has internet.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun parse(body: String): List<HaEntity> {
        val arr = JSONArray(body)
        val out = mutableListOf<HaEntity>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("entity_id")
            val isPerson = id.startsWith("person.")
            if (!isPerson && !id.startsWith("device_tracker.")) continue
            val attrs = o.optJSONObject("attributes")
            val lat = attrs?.takeIf { it.has("latitude") && !it.isNull("latitude") }
                ?.optDouble("latitude", Double.NaN)?.takeIf { !it.isNaN() }
            val lng = attrs?.takeIf { it.has("longitude") && !it.isNull("longitude") }
                ?.optDouble("longitude", Double.NaN)?.takeIf { !it.isNaN() }
            val battery = when {
                attrs == null -> null
                attrs.has("battery_level") && !attrs.isNull("battery_level") ->
                    attrs.optDouble("battery_level", -1.0).takeIf { it >= 0 }?.toInt()
                attrs.has("battery") && !attrs.isNull("battery") ->
                    attrs.optDouble("battery", -1.0).takeIf { it >= 0 }?.toInt()
                else -> null
            }
            val acc = attrs?.takeIf { it.has("gps_accuracy") && !it.isNull("gps_accuracy") }
                ?.optDouble("gps_accuracy", -1.0)?.takeIf { it >= 0 }
            out.add(
                HaEntity(
                    entityId = id,
                    name = attrs?.optString("friendly_name")?.takeIf { it.isNotBlank() }
                        ?: id.substringAfter('.').replace('_', ' ')
                            .replaceFirstChar { it.uppercase() },
                    state = o.optString("state"),
                    lat = lat, lng = lng,
                    battery = battery,
                    accuracyM = acc,
                    updatedMs = parseTime(o.optString("last_updated")),
                    isPerson = isPerson
                )
            )
        }
        // People first, then devices with a real location, then the rest.
        return out.sortedWith(
            compareByDescending<HaEntity> { it.isPerson }
                .thenByDescending { it.lat != null }
                .thenBy { it.name.lowercase() }
        )
    }

    private fun parseTime(s: String): Long {
        if (s.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (p in patterns) {
            try {
                val f = SimpleDateFormat(p, Locale.US)
                f.timeZone = TimeZone.getTimeZone("UTC")
                return f.parse(s)?.time ?: 0L
            } catch (e: Exception) { }
        }
        return 0L
    }
}

fun timeAgo(ms: Long): String {
    if (ms <= 0) return "time unknown"
    val diff = (System.currentTimeMillis() - ms) / 1000
    return when {
        diff < 45 -> "now"
        diff < 3600 -> "${diff / 60} min ago"
        diff < 86400 -> "${diff / 3600} hr ago"
        diff < 86400 * 7 -> "${diff / 86400} d ago"
        else -> SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(ms)
    }
}

fun distanceText(metres: Float): String = when {
    metres < 950 -> "${metres.toInt()} m away"
    metres < 10000 -> String.format(Locale.getDefault(), "%.1f km away", metres / 1000f)
    else -> "${(metres / 1000f).toInt()} km away"
}
