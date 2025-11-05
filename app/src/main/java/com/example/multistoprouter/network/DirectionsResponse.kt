package com.example.multistoprouter.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DirectionsResponse(
    val routes: List<Route> = emptyList(),
    val status: String? = null,
    val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class Route(
    val summary: String? = null,
    val legs: List<RouteLeg> = emptyList(),
    @Json(name = "overview_polyline") val overviewPolyline: OverviewPolyline? = null
)

@JsonClass(generateAdapter = true)
data class RouteLeg(
    val steps: List<RouteStep> = emptyList(),
    val duration: RouteValue? = null,
    val distance: RouteValue? = null,
    @Json(name = "start_location") val startLocation: RouteLocation? = null,
    @Json(name = "end_location") val endLocation: RouteLocation? = null
)

@JsonClass(generateAdapter = true)
data class RouteStep(
    val duration: RouteValue? = null,
    val distance: RouteValue? = null
)

@JsonClass(generateAdapter = true)
data class RouteValue(
    val text: String? = null,
    val value: Long? = null
)

@JsonClass(generateAdapter = true)
data class RouteLocation(
    val lat: Double? = null,
    val lng: Double? = null
)

@JsonClass(generateAdapter = true)
data class OverviewPolyline(
    val points: String? = null
)
