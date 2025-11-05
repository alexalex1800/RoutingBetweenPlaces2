package com.example.multistoprouter

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.multistoprouter.data.PlacesRepository
import com.example.multistoprouter.data.RouteRepository
import com.example.multistoprouter.location.LocationRepository
import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.PlaceDetails
import com.example.multistoprouter.model.PlaceSuggestion
import com.example.multistoprouter.model.TravelMode
import com.example.multistoprouter.network.DirectionsApiService
import com.example.multistoprouter.ui.MainUiState
import com.example.multistoprouter.ui.MainViewModel
import com.example.multistoprouter.ui.PlaceInputState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.maps.android.PolyUtil
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val apiKey = readMapsApiKey()
        if (!Places.isInitialized()) {
            // TODO supply a valid Google Maps / Places API key in local.properties as MAPS_API_KEY
            Places.initialize(applicationContext, apiKey)
        }
        val placesClient = Places.createClient(this)
        val directionsService = provideDirectionsService()
        val routeRepository = RouteRepository(directionsService, apiKey)
        val placesRepository = PlacesRepository(placesClient)
        val locationRepository = LocationRepository(LocationServices.getFusedLocationProviderClient(this))
        MainViewModel.Factory(placesRepository, routeRepository, locationRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MultiStopRouterApp(viewModel = viewModel)
        }
    }

    private fun readMapsApiKey(): String {
        return try {
            val applicationInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            applicationInfo.metaData?.getString("com.google.android.geo.API_KEY") ?: "TODO_SUPPLY_API_KEY"
        } catch (error: Exception) {
            "TODO_SUPPLY_API_KEY"
        }
    }

    private fun provideDirectionsService(): DirectionsApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()
        val retrofit = Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
        return retrofit.create(DirectionsApiService::class.java)
    }
}

@Composable
fun MultiStopRouterApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionChanged(granted)
        if (!granted) {
            Toast.makeText(context, context.getString(R.string.missing_permission), Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            viewModel.onLocationPermissionChanged(true)
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    uiState.errorMessage?.let { message ->
        LaunchedEffect(message) {
            snackbarHostState.showSnackbar(message)
            viewModel.onErrorConsumed()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        MainContent(
            modifier = Modifier.padding(padding),
            uiState = uiState,
            onStartQueryChange = viewModel::onStartQueryChanged,
            onStartSuggestionSelected = viewModel::selectStartSuggestion,
            onDestinationQueryChange = viewModel::onDestinationQueryChanged,
            onDestinationSuggestionSelected = viewModel::selectDestinationSuggestion,
            onViaQueryChange = viewModel::onViaQueryChanged,
            onModeChange = viewModel::onModeChanged
        )
    }
}

@Composable
fun MainContent(
    modifier: Modifier = Modifier,
    uiState: MainUiState,
    onStartQueryChange: (String) -> Unit,
    onStartSuggestionSelected: (PlaceSuggestion) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onDestinationSuggestionSelected: (PlaceSuggestion) -> Unit,
    onViaQueryChange: (String) -> Unit,
    onModeChange: (TravelMode) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AutocompleteTextField(
            label = stringResource(id = R.string.start_label),
            value = uiState.start.query,
            suggestions = uiState.start.suggestions,
            onValueChange = onStartQueryChange,
            onSuggestionClick = onStartSuggestionSelected,
            isLoading = uiState.start.isLoading
        )
        AutocompleteTextField(
            label = stringResource(id = R.string.destination_label),
            value = uiState.destination.query,
            suggestions = uiState.destination.suggestions,
            onValueChange = onDestinationQueryChange,
            onSuggestionClick = onDestinationSuggestionSelected,
            isLoading = uiState.destination.isLoading
        )
        CategoryField(
            value = uiState.viaQuery,
            candidates = uiState.viaCandidates,
            onValueChange = onViaQueryChange,
            selectedVia = uiState.selectedVia
        )
        ModeSwitcher(selectedMode = uiState.travelMode, onModeSelected = onModeChange)
        RouteSummaryCard(uiState)
        RouteMap(uiState = uiState, modifier = Modifier.weight(1f))
    }
}

@Composable
fun RouteMap(uiState: MainUiState, modifier: Modifier = Modifier) {
    val cameraPositionState = rememberCameraPositionState {
        val center = uiState.mapCameraPosition ?: uiState.start.selected?.location ?: LatLng(52.52, 13.405)
        position = CameraPosition.fromLatLngZoom(center, 12f)
    }
    LaunchedEffect(uiState.start.selected, uiState.selectedVia, uiState.destination.selected) {
        val target = uiState.selectedVia?.location
            ?: uiState.destination.selected?.location
            ?: uiState.start.selected?.location
        target?.let {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(it, 12f))
        }
    }
    val route = uiState.routeSelection
    GoogleMap(
        modifier = modifier.fillMaxWidth(),
        cameraPositionState = cameraPositionState
    ) {
        uiState.start.selected?.let { start ->
            Marker(state = MarkerState(start.location), title = start.name)
        }
        uiState.selectedVia?.let { via ->
            Marker(
                state = MarkerState(via.location),
                title = via.name,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
            )
        }
        uiState.destination.selected?.let { destination ->
            Marker(state = MarkerState(destination.location), title = destination.name)
        }
        route?.let { selection ->
            val path = remember(selection.encodedPolyline) {
                PolyUtil.decode(selection.encodedPolyline)
            }
            Polyline(points = path)
        }
    }
}

@Composable
fun RouteSummaryCard(uiState: MainUiState) {
    val summary = uiState.routeSelection?.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        if (uiState.isCalculating) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(id = R.string.route_loading))
            }
        }
        if (summary != null) {
            Text(
                text = "${summary.durationText} • ${summary.distanceText}",
                style = MaterialTheme.typography.titleMedium
            )
            summary.viaCandidate?.let { via ->
                Text(text = stringResource(id = R.string.route_selected_via, via.name))
            }
        } else if (uiState.viaQuery.isNotBlank()) {
            Text(text = stringResource(id = R.string.no_route_found))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeSwitcher(selectedMode: TravelMode, onModeSelected: (TravelMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val modes = TravelMode.all
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            value = stringResource(id = selectedMode.labelRes),
            onValueChange = {},
            readOnly = true,
            label = { Text(text = stringResource(id = R.string.mode_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            modes.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = mode.labelRes)) },
                    onClick = {
                        onModeSelected(mode)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun CategoryField(
    value: String,
    candidates: List<CategoryCandidate>,
    onValueChange: (String) -> Unit,
    selectedVia: CategoryCandidate?
) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(id = R.string.via_label)) }
        )
        if (selectedVia != null) {
            Text(
                text = stringResource(id = R.string.selected_via_label, selectedVia.name),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (candidates.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(candidates) { candidate ->
                    Text(
                        text = "${candidate.name} • ${candidate.address ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutocompleteTextField(
    label: String,
    value: String,
    suggestions: List<PlaceSuggestion>,
    onValueChange: (String) -> Unit,
    onSuggestionClick: (PlaceSuggestion) -> Unit,
    isLoading: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(text = label) },
            trailingIcon = {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            }
        )
        ExposedDropdownMenu(expanded = expanded && suggestions.isNotEmpty(), onDismissRequest = { expanded = false }) {
            suggestions.forEach { suggestion ->
                DropdownMenuItem(
                    text = { Text(text = suggestion.description) },
                    onClick = {
                        onSuggestionClick(suggestion)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewMainContent() {
    val sampleLatLng = LatLng(52.52, 13.405)
    val uiState = MainUiState(
        start = PlaceInputState(
            query = "Berlin",
            selected = PlaceDetails("1", "Berlin", "Berlin, Deutschland", sampleLatLng)
        ),
        destination = PlaceInputState(
            query = "Hamburg",
            selected = PlaceDetails("2", "Hamburg", "Hamburg, Deutschland", sampleLatLng)
        )
    )
    MainContent(
        uiState = uiState,
        onStartQueryChange = {},
        onStartSuggestionSelected = {},
        onDestinationQueryChange = {},
        onDestinationSuggestionSelected = {},
        onViaQueryChange = {},
        onModeChange = {}
    )
}
