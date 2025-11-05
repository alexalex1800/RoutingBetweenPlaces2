package com.example.multistoprouter.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.multistoprouter.data.PlacesRepository
import com.example.multistoprouter.data.RouteRepository
import com.example.multistoprouter.location.LocationRepository
import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.PlaceDetails
import com.example.multistoprouter.model.PlaceSuggestion
import com.example.multistoprouter.model.RouteSelection
import com.example.multistoprouter.model.TravelMode
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val placesRepository: PlacesRepository,
    private val routeRepository: RouteRepository,
    private val locationRepository: LocationRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState

    private var startSuggestionJob: Job? = null
    private var destinationSuggestionJob: Job? = null
    private var viaSearchJob: Job? = null

    fun onLocationPermissionChanged(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            fetchCurrentLocation()
        }
    }

    private fun fetchCurrentLocation() {
        viewModelScope.launch(dispatcher) {
            val result = locationRepository.getCurrentLocation()
            result.onSuccess { location ->
                val latLng = LatLng(location.latitude, location.longitude)
                val details = PlaceDetails(
                    placeId = "current_location",
                    name = "Aktueller Standort",
                    address = null,
                    location = latLng
                )
                _uiState.update {
                    it.copy(
                        start = it.start.copy(
                            query = details.name,
                            selected = details,
                            suggestions = emptyList(),
                            isLoading = false
                        ),
                        mapCameraPosition = latLng
                    )
                }
                maybeRecalculateRoute()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        errorMessage = error.localizedMessage,
                        start = it.start.copy(isLoading = false)
                    )
                }
            }
        }
    }

    fun onStartQueryChanged(query: String) {
        _uiState.update {
            it.copy(start = it.start.copy(query = query, selected = null, suggestions = emptyList(), isLoading = true))
        }
        startSuggestionJob?.cancel()
        startSuggestionJob = viewModelScope.launch(dispatcher) {
            placesRepository.autocomplete(query).onSuccess { suggestions ->
                _uiState.update { state ->
                    state.copy(start = state.start.copy(suggestions = suggestions, isLoading = false))
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        errorMessage = error.localizedMessage,
                        start = it.start.copy(isLoading = false)
                    )
                }
            }
        }
    }

    fun onDestinationQueryChanged(query: String) {
        _uiState.update {
            it.copy(destination = it.destination.copy(query = query, selected = null, suggestions = emptyList(), isLoading = true))
        }
        destinationSuggestionJob?.cancel()
        destinationSuggestionJob = viewModelScope.launch(dispatcher) {
            placesRepository.autocomplete(query).onSuccess { suggestions ->
                _uiState.update { state ->
                    state.copy(destination = state.destination.copy(suggestions = suggestions, isLoading = false))
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        errorMessage = error.localizedMessage,
                        destination = it.destination.copy(isLoading = false)
                    )
                }
            }
        }
    }

    fun onViaQueryChanged(query: String) {
        _uiState.update { it.copy(viaQuery = query, selectedVia = null) }
        viaSearchJob?.cancel()
        viaSearchJob = viewModelScope.launch(dispatcher) {
            val state = _uiState.value
            val origin = state.start.selected?.location
            val destination = state.destination.selected?.location
            placesRepository.searchCategoryCandidates(query, origin, destination).onSuccess { candidates ->
                _uiState.update { current ->
                    current.copy(viaCandidates = candidates)
                }
                maybeRecalculateRoute()
            }.onFailure { error ->
                _uiState.update { it.copy(errorMessage = error.localizedMessage) }
            }
        }
    }

    fun selectStartSuggestion(suggestion: PlaceSuggestion) {
        _uiState.update { it.copy(start = it.start.copy(isLoading = true)) }
        viewModelScope.launch(dispatcher) {
            placesRepository.fetchDetails(suggestion.placeId).onSuccess { details ->
                _uiState.update {
                    it.copy(
                        start = it.start.copy(
                            query = details.name,
                            selected = details,
                            suggestions = emptyList(),
                            isLoading = false
                        ),
                        mapCameraPosition = details.location
                    )
                }
                maybeRecalculateRoute()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        errorMessage = error.localizedMessage,
                        start = it.start.copy(isLoading = false)
                    )
                }
            }
        }
    }

    fun selectDestinationSuggestion(suggestion: PlaceSuggestion) {
        _uiState.update { it.copy(destination = it.destination.copy(isLoading = true)) }
        viewModelScope.launch(dispatcher) {
            placesRepository.fetchDetails(suggestion.placeId).onSuccess { details ->
                _uiState.update {
                    it.copy(
                        destination = it.destination.copy(
                            query = details.name,
                            selected = details,
                            suggestions = emptyList(),
                            isLoading = false
                        )
                    )
                }
                maybeRecalculateRoute()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        errorMessage = error.localizedMessage,
                        destination = it.destination.copy(isLoading = false)
                    )
                }
            }
        }
    }

    fun onModeChanged(mode: TravelMode) {
        _uiState.update { it.copy(travelMode = mode) }
        maybeRecalculateRoute()
    }

    fun onErrorConsumed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun maybeRecalculateRoute() {
        val state = _uiState.value
        val start = state.start.selected ?: return
        val destination = state.destination.selected ?: return
        val candidates = if (state.viaQuery.isBlank()) emptyList() else state.viaCandidates
        if (candidates.isEmpty()) {
            _uiState.update {
                it.copy(routeSelection = null, selectedVia = null)
            }
            return
        }
        viewModelScope.launch(dispatcher) {
            _uiState.update { it.copy(isCalculating = true) }
            routeRepository.computeBestRoute(start, candidates, destination, state.travelMode)
                .onSuccess { selection: RouteSelection ->
                    _uiState.update {
                        it.copy(
                            routeSelection = selection,
                            selectedVia = selection.summary.viaCandidate,
                            isCalculating = false
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.localizedMessage,
                            isCalculating = false,
                            routeSelection = null,
                            selectedVia = null
                        )
                    }
                }
        }
    }

    class Factory(
        private val placesRepository: PlacesRepository,
        private val routeRepository: RouteRepository,
        private val locationRepository: LocationRepository,
        private val dispatcher: CoroutineDispatcher = Dispatchers.IO
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java))
            return MainViewModel(placesRepository, routeRepository, locationRepository, dispatcher) as T
        }
    }
}
