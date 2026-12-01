package com.hzedu.recruit.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import com.hzedu.recruit.model.Notice
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CommuteLocator(context: Context) {
    private val appContext = context.applicationContext
    private val geocoder = Geocoder(appContext, Locale.CHINA)
    private val cacheFile = File(appContext.filesDir, "geo-cache.json")
    private val cache = loadCache()
    private val geocodePool = Executors.newSingleThreadExecutor()

    fun locateHere(): Pair<String, Geo>? {
        val location = currentLocation() ?: return null
        val geo = Geo(location.latitude, location.longitude)
        val address = reverse(location) ?: return null
        return address to geo
    }

    fun locateAddress(text: String): Geo? {
        val query = if ("杭州" in text) text else "杭州市$text"
        val found = geocode(query) ?: CommuteMath.districtCenter(districtMentioned(text))
        return found?.takeIf { CommuteMath.withinHangzhou(it) }
    }

    fun measure(home: Geo, notices: List<Notice>): Map<String, Commute> {
        val fixes = mutableMapOf<String, PlaceFix>()
        var lookupsLeft = 4
        return notices.associate { notice ->
            val place = CommuteMath.placeOf(notice)
            val fix = fixes.getOrPut(place.cacheKey) {
                val needsLookup = place.schoolLevel && cached(place.cacheKey) == null
                val allowNetwork = !needsLookup || lookupsLeft > 0
                if (needsLookup && allowNetwork) lookupsLeft -= 1
                resolve(place, allowNetwork)
            }
            val kilometers = CommuteMath.kilometers(home, fix.geo)
            notice.url to Commute(
                kilometers = kilometers,
                band = CommuteMath.band(kilometers),
                approximate = fix.approximate,
                placeName = place.label,
            )
        }
    }

    private fun resolve(place: PlaceQuery, allowNetwork: Boolean): PlaceFix {
        if (!place.schoolLevel) {
            val center = CommuteMath.districtCenter(place.search) ?: CommuteMath.cityCenter()
            return PlaceFix(center, approximate = true)
        }
        cached(place.cacheKey)?.let { return PlaceFix(it, approximate = false) }
        if (allowNetwork) {
            val found = geocode("杭州市${place.search}")?.takeIf { CommuteMath.withinHangzhou(it) }
            if (found != null) {
                save(place.cacheKey, found)
                return PlaceFix(found, approximate = false)
            }
        }
        val district = CommuteMath.districtCenter(place.district) ?: CommuteMath.cityCenter()
        return PlaceFix(district, approximate = true)
    }

    private fun geocode(query: String): Geo? {
        cached(query)?.let { return it }
        androidGeocode(query)?.let {
            save(query, it)
            return it
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun currentLocation(): Location? {
        return try {
            readLocation()
        } catch (_: SecurityException) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun readLocation(): Location? {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        val last = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 120_000) return last
        val provider = providers.firstOrNull() ?: return last
        val latch = CountDownLatch(1)
        var fresh: Location? = null
        if (Build.VERSION.SDK_INT >= 30) {
            val executor = Executors.newSingleThreadExecutor()
            manager.getCurrentLocation(provider, null, executor) { location ->
                fresh = location
                latch.countDown()
            }
            latch.await(8, TimeUnit.SECONDS)
            executor.shutdown()
        } else {
            val listener = LocationListener { location ->
                fresh = location
                latch.countDown()
            }
            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            latch.await(8, TimeUnit.SECONDS)
            manager.removeUpdates(listener)
        }
        return fresh ?: last
    }

    @Suppress("DEPRECATION")
    private fun reverse(location: Location): String? {
        val future = geocodePool.submit<String?> {
            try {
                if (!Geocoder.isPresent()) return@submit null
                val place = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    ?.firstOrNull() ?: return@submit null
                val parts = listOf(place.adminArea, place.locality, place.subLocality, place.thoroughfare, place.featureName)
                    .mapNotNull { it?.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val line = parts.joinToString("").ifBlank { place.getAddressLine(0).orEmpty().trim() }
                line.removePrefix("中国").ifBlank { null }
            } catch (_: Exception) {
                null
            }
        }
        return try {
            future.get(3, TimeUnit.SECONDS)
        } catch (_: Exception) {
            future.cancel(true)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun androidGeocode(query: String): Geo? {
        val future = geocodePool.submit<Geo?> {
            try {
                if (!Geocoder.isPresent()) return@submit null
                val point = geocoder.getFromLocationName(query, 1)?.firstOrNull() ?: return@submit null
                Geo(point.latitude, point.longitude)
            } catch (_: Exception) {
                null
            }
        }
        return try {
            future.get(2, TimeUnit.SECONDS)
        } catch (_: Exception) {
            future.cancel(true)
            null
        }
    }

    private fun nominatim(query: String): Geo? {
        return try {
            Thread.sleep(1100)
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&countrycodes=cn&q=" +
                java.net.URLEncoder.encode(query, "UTF-8")
            val body = RecruitHttp.get(url, userAgent = "HangzhouTeacher/1.0 (commute estimate)")
            val list = org.json.JSONArray(body)
            if (list.length() == 0) return null
            val item = list.getJSONObject(0)
            Geo(item.getString("lat").toDouble(), item.getString("lon").toDouble())
        } catch (_: Exception) {
            null
        }
    }

    private fun districtMentioned(text: String): String {
        return CommuteMath.districtNames().firstOrNull { it != "市本级" && it in text } ?: "市本级"
    }

    private fun cached(key: String): Geo? = synchronized(cache) { cache[key] }

    private fun save(key: String, geo: Geo) {
        synchronized(cache) {
            cache[key] = geo
            val json = JSONObject()
            cache.forEach { (name, point) ->
                json.put(name, JSONObject().put("lat", point.lat).put("lng", point.lng))
            }
            cacheFile.writeText(json.toString())
        }
    }

    private fun loadCache(): MutableMap<String, Geo> {
        if (!cacheFile.exists()) return mutableMapOf()
        return try {
            val json = JSONObject(cacheFile.readText())
            val loaded = mutableMapOf<String, Geo>()
            json.keys().forEach { key ->
                val point = json.getJSONObject(key)
                loaded[key] = Geo(point.getDouble("lat"), point.getDouble("lng"))
            }
            loaded
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private data class PlaceFix(val geo: Geo, val approximate: Boolean)
}
