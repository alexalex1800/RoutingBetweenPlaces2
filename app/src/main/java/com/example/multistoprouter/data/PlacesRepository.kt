package com.example.multistoprouter.data

import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.PlaceDetails
import com.example.multistoprouter.model.PlaceSuggestion
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.FetchPlaceRequest
import com.google.android.libraries.places.api.model.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.model.LocationBias
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.model.RectangularBounds
import com.google.android.libraries.places.api.net.PlacesClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PlacesRepository(
    private val client: PlacesClient,
    private val placeCache: InMemoryCache<String, PlaceDetails> = InMemoryCache(64),
    private val suggestionCache: InMemoryCache<String, List<PlaceSuggestion>> = InMemoryCache(32)
) {
    suspend fun autocomplete(query: String, locationBias: LocationBias? = null): Result<List<PlaceSuggestion>> {
        if (query.isBlank()) return Result.success(emptyList())
        suggestionCache.get(query)?.let { return Result.success(it) }
        return runCatching {
            withContext(Dispatchers.IO) {
                val token = AutocompleteSessionToken.newInstance()
                val requestBuilder = FindAutocompletePredictionsRequest.builder()
                    .setSessionToken(token)
                    .setQuery(query)
                locationBias?.let { requestBuilder.locationBias = it }
                val response = client.findAutocompletePredictions(requestBuilder.build()).awaitResult()
                response.autocompletePredictions.map { it.toSuggestion() }
            }
        }.onSuccess { suggestionCache.put(query, it) }
    }

    suspend fun fetchDetails(placeId: String): Result<PlaceDetails> {
        placeCache.get(placeId)?.let { return Result.success(it) }
        return runCatching {
            withContext(Dispatchers.IO) {
                val request = FetchPlaceRequest.newInstance(
                    placeId,
                    listOf(
                        Place.Field.ID,
                        Place.Field.NAME,
                        Place.Field.ADDRESS,
                        Place.Field.LAT_LNG
                    )
                )
                val response = client.fetchPlace(request).awaitResult()
                val place = response.place
                val latLng = place.latLng ?: throw IllegalStateException("Place has no location")
                PlaceDetails(
                    placeId = place.id.orEmpty(),
                    name = place.name.orEmpty(),
                    address = place.address,
                    location = latLng
                )
            }
        }.onSuccess { placeCache.put(placeId, it) }
    }

    suspend fun searchCategoryCandidates(
        query: String,
        origin: LatLng?,
        destination: LatLng?,
        limit: Int = 10
    ): Result<List<CategoryCandidate>> {
        if (query.isBlank()) return Result.success(emptyList())
        val bias = createBounds(origin, destination)
        return runCatching {
            withContext(Dispatchers.IO) {
                val requestBuilder = FindAutocompletePredictionsRequest.builder()
                    .setQuery(query)
                bias?.let { requestBuilder.locationBias = it }
                val predictions = client.findAutocompletePredictions(requestBuilder.build()).awaitResult()
                    .autocompletePredictions
                    .take(limit)
                predictions.mapNotNull { prediction ->
                    fetchDetails(prediction.placeId).getOrNull()?.let { details ->
                        CategoryCandidate(
                            placeId = details.placeId,
                            name = details.name,
                            address = details.address,
                            location = details.location
                        )
                    }
                }
            }
        }
    }

    private fun createBounds(origin: LatLng?, destination: LatLng?): LocationBias? {
        val points = listOfNotNull(origin, destination)
        if (points.isEmpty()) return null
        var minLat = points.first().latitude
        var maxLat = points.first().latitude
        var minLng = points.first().longitude
        var maxLng = points.first().longitude
        for (point in points) {
            minLat = minOf(minLat, point.latitude)
            maxLat = maxOf(maxLat, point.latitude)
            minLng = minOf(minLng, point.longitude)
            maxLng = maxOf(maxLng, point.longitude)
        }
        val padding = 0.1
        return RectangularBounds.newInstance(
            LatLng(minLat - padding, minLng - padding),
            LatLng(maxLat + padding, maxLng + padding)
        )
    }

    private fun AutocompletePrediction.toSuggestion(): PlaceSuggestion =
        PlaceSuggestion(placeId, getFullText(null).toString())
}
