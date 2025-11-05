package com.example.multistoprouter.model

import com.google.android.gms.maps.model.LatLng

data class PlaceSuggestion(
    val placeId: String,
    val description: String,
    val latLng: LatLng? = null
)

data class PlaceDetails(
    val placeId: String,
    val name: String,
    val address: String?,
    val location: LatLng
)

data class CategoryCandidate(
    val placeId: String,
    val name: String,
    val address: String?,
    val location: LatLng
)

data class RouteLegSummary(
    val durationSeconds: Long,
    val distanceMeters: Long,
    val durationText: String,
    val distanceText: String
)

data class RouteSelection(
    val waypoints: List<LatLng>,
    val summary: RouteSummary,
    val encodedPolyline: String
)

data class RouteSummary(
    val totalDurationSeconds: Long,
    val totalDistanceMeters: Long,
    val durationText: String,
    val distanceText: String,
    val viaCandidate: CategoryCandidate?
)
