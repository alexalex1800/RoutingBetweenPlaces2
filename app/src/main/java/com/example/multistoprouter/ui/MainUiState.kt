package com.example.multistoprouter.ui

import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.PlaceDetails
import com.example.multistoprouter.model.PlaceSuggestion
import com.example.multistoprouter.model.RouteSelection
import com.example.multistoprouter.model.TravelMode
import com.google.android.gms.maps.model.LatLng

data class PlaceInputState(
    val query: String = "",
    val selected: PlaceDetails? = null,
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val isLoading: Boolean = false
)

data class MainUiState(
    val start: PlaceInputState = PlaceInputState(),
    val viaQuery: String = "",
    val viaCandidates: List<CategoryCandidate> = emptyList(),
    val selectedVia: CategoryCandidate? = null,
    val destination: PlaceInputState = PlaceInputState(),
    val travelMode: TravelMode = TravelMode.default,
    val mapCameraPosition: LatLng? = null,
    val routeSelection: RouteSelection? = null,
    val isCalculating: Boolean = false,
    val errorMessage: String? = null,
    val hasLocationPermission: Boolean = false
)
