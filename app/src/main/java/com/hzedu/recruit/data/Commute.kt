package com.hzedu.recruit.data

import com.hzedu.recruit.model.Notice
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class Geo(
    val lat: Double,
    val lng: Double,
)

enum class CommuteBand {
    NEAR,
    MID,
    FAR,
}

data class Commute(
    val kilometers: Double,
    val band: CommuteBand,
    val approximate: Boolean,
    val placeName: String,
) {
    fun label(): String {
        val nearness = when (band) {
            CommuteBand.NEAR -> "近"
            CommuteBand.MID -> "中"
            CommuteBand.FAR -> "远"
        }
        val prefix = if (approximate) "约" else ""
        val distance = if (kilometers < 10) "%.1f公里".format(kilometers) else "${kilometers.roundToInt()}公里"
        return "$prefix$nearness $distance"
    }
}

data class PlaceQuery(
    val label: String,
    val search: String,
    val schoolLevel: Boolean,
    val district: String,
) {
    val cacheKey: String = if (schoolLevel) "school:$search" else "district:$search"
}

object CommuteMath {
    private const val cityLat = 30.274
    private const val cityLng = 120.155
    private val schoolName = Regex("([\\u4e00-\\u9fa5]{2,18}(?:幼儿园|小学|中学|高级中学|实验学校|学校|学院|职高|技师学院))")

    private val districtCenters = mapOf(
        "上城区" to Geo(30.246, 120.175),
        "拱墅区" to Geo(30.319, 120.150),
        "西湖区" to Geo(30.259, 120.130),
        "滨江区" to Geo(30.208, 120.212),
        "萧山区" to Geo(30.185, 120.264),
        "余杭区" to Geo(30.274, 119.978),
        "临平区" to Geo(30.419, 120.299),
        "钱塘区" to Geo(30.323, 120.493),
        "富阳区" to Geo(30.048, 119.960),
        "临安区" to Geo(30.234, 119.724),
        "桐庐县" to Geo(29.793, 119.692),
        "淳安县" to Geo(29.609, 119.042),
        "建德市" to Geo(29.474, 119.281),
        "市本级" to Geo(cityLat, cityLng),
    )

    fun band(kilometers: Double): CommuteBand = when {
        kilometers <= 5.0 -> CommuteBand.NEAR
        kilometers <= 15.0 -> CommuteBand.MID
        else -> CommuteBand.FAR
    }

    fun kilometers(from: Geo, to: Geo): Double {
        val earth = 6371.0
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLat = Math.toRadians(to.lat - from.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2).pow(2)
        return earth * 2 * asin(sqrt(a))
    }

    fun withinHangzhou(geo: Geo): Boolean = kilometers(Geo(cityLat, cityLng), geo) <= 130.0

    fun placeOf(notice: Notice): PlaceQuery {
        val school = schoolName(notice.title)
        val district = notice.district.ifBlank { "市本级" }
        if (school != null) {
            return PlaceQuery(label = school, search = school, schoolLevel = true, district = district)
        }
        return PlaceQuery(label = district, search = district, schoolLevel = false, district = district)
    }

    fun districtCenter(name: String): Geo? = districtCenters[name]

    fun districtNames(): List<String> = districtCenters.keys.toList()

    fun cityCenter(): Geo = Geo(cityLat, cityLng)

    private fun schoolName(title: String): String? {
        return schoolName.findAll(title)
            .map { it.value.removePrefix("杭州市") }
            .firstOrNull { name ->
                name.length >= 4 &&
                    !name.endsWith("中小学") &&
                    !name.contains("教育局") &&
                    name !in setOf("实验学校", "小学", "中学", "幼儿园", "学校", "学院")
            }
    }
}
