package com.example.multistoprouter.data

import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.PlaceDetails
import com.example.multistoprouter.model.RouteSelection
import com.example.multistoprouter.model.RouteSummary
import com.example.multistoprouter.model.TravelMode
import com.example.multistoprouter.network.DirectionsApiService
import com.example.multistoprouter.network.DirectionsResponse
import com.example.multistoprouter.network.Route
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RouteRepository(
    private val service: DirectionsApiService,
    private val apiKey: String,
    private val cache: InMemoryCache<String, RouteSelection> = InMemoryCache(32)
) {
    suspend fun computeBestRoute(
        start: PlaceDetails,
        candidates: List<CategoryCandidate>,
        destination: PlaceDetails,
        mode: TravelMode
    ): Result<RouteSelection> {
        if (candidates.isEmpty()) {
            return Result.failure(IllegalStateException("No candidates"))
        }
        return runCatching {
            withContext(Dispatchers.IO) {
                var best: RouteSelection? = null
                for (candidate in candidates) {
                    val key = cacheKey(start, candidate, destination, mode)
                    val selection = cache.get(key) ?: fetchRoute(start.location, candidate.location, destination.location, candidate, mode).also {
                        cache.put(key, it)
                    }
                    best = selectPreferredRoute(best, selection)
                }
                best ?: throw IllegalStateException("No route returned")
            }
        }
    }

    private suspend fun fetchRoute(
        origin: LatLng,
        waypoint: LatLng,
        destination: LatLng,
        candidate: CategoryCandidate,
        mode: TravelMode
    ): RouteSelection {
        val response = service.directions(
            origin = formatLatLng(origin),
            destination = formatLatLng(destination),
            mode = mode.directionsName,
            waypoints = "via:${formatLatLng(waypoint)}",
            apiKey = apiKey
        )
        return response.toSelection(candidate)
    }

    private fun DirectionsResponse.toSelection(candidate: CategoryCandidate): RouteSelection {
        val route: Route = routes.firstOrNull()
            ?: throw IllegalStateException(status ?: "Empty directions response")
        val durationSeconds = route.legs.sumOf { it.duration?.value ?: 0L }
        val distanceMeters = route.legs.sumOf { it.distance?.value ?: 0L }
        val polyline = route.overviewPolyline?.points ?: ""
        val summary = RouteSummary(
            totalDurationSeconds = durationSeconds,
            totalDistanceMeters = distanceMeters,
            durationText = formatDuration(durationSeconds),
            distanceText = formatDistance(distanceMeters),
            viaCandidate = candidate
        )
        val waypoints = route.legs.mapNotNull { leg ->
            leg.startLocation?.let { LatLng(it.lat ?: return@mapNotNull null, it.lng ?: return@mapNotNull null) }
        } + route.legs.lastOrNull()?.endLocation?.let {
            LatLng(it.lat ?: 0.0, it.lng ?: 0.0)
        }
        return RouteSelection(
            waypoints = waypoints,
            summary = summary,
            encodedPolyline = polyline
        )
    }

    private fun formatLatLng(latLng: LatLng): String = "${latLng.latitude},${latLng.longitude}"

    private fun cacheKey(
        start: PlaceDetails,
        candidate: CategoryCandidate,
        destination: PlaceDetails,
        mode: TravelMode
    ): String = listOf(start.placeId, candidate.placeId, destination.placeId, mode.name).joinToString(":")
}
