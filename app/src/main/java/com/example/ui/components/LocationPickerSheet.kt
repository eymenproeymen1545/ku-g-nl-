package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.DateTimeUtil
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
    initialLat: Double?,
    initialLng: Double?,
    initialName: String?,
    initialAddress: String?,
    onDismiss: () -> Unit,
    onLocationSelected: (lat: Double, lng: Double, name: String, address: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultLatLng = remember(initialLat, initialLng) {
        if (initialLat != null && initialLng != null) LatLng(initialLat, initialLng)
        else LatLng(41.0082, 28.9784) // Istanbul default center
    }

    var selectedLatLng by remember { mutableStateOf(defaultLatLng) }
    var placeName by remember { mutableStateOf(initialName.orEmpty()) }
    var addressText by remember { mutableStateOf(initialAddress.orEmpty()) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLatLng, 14f)
    }

    fun resolveAddress(latLng: LatLng) {
        scope.launch {
            val resolved = reverseGeocode(context, latLng.latitude, latLng.longitude)
            if (resolved != null) {
                if (placeName.isBlank() || placeName == addressText) {
                    placeName = resolved.first
                }
                addressText = resolved.second
            } else if (addressText.isBlank()) {
                addressText = "%.5f, %.5f".format(Locale.US, latLng.latitude, latLng.longitude)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGpsLocation() {
        scope.launch {
            isFetchingGps = true
            statusMessage = null
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                val location = fusedClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cts.token
                ).await() ?: fusedClient.lastLocation.await()

                if (location != null) {
                    val latLng = LatLng(location.latitude, location.longitude)
                    selectedLatLng = latLng
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                    val resolved = reverseGeocode(context, latLng.latitude, latLng.longitude)
                    if (resolved != null) {
                        placeName = resolved.first
                        addressText = resolved.second
                    } else {
                        placeName = "Konumum"
                        addressText = "%.5f, %.5f".format(Locale.US, latLng.latitude, latLng.longitude)
                    }
                } else {
                    statusMessage = "GPS sinyali alınamadı; haritadan dokunarak seçebilirsiniz."
                }
            } catch (e: Exception) {
                statusMessage = e.localizedMessage ?: "Konum alınamadı."
            } finally {
                isFetchingGps = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentGpsLocation()
        } else {
            statusMessage = strings.locationPermissionNeeded
        }
    }

    LaunchedEffect(Unit) {
        if (initialAddress.isNullOrBlank()) {
            resolveAddress(defaultLatLng)
        }
    }

    val hasValidMapsKey = remember {
        val key = try {
            BuildConfig.MAPS_API_KEY
        } catch (_: Throwable) {
            ""
        }
        key.isNotBlank() && !key.startsWith("YOUR_")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.locationPickerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!hasValidMapsKey) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.mapsKeyNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        myLocationButtonEnabled = false
                    ),
                    onMapClick = { latLng ->
                        selectedLatLng = latLng
                        placeName = ""
                        addressText = "%.5f, %.5f".format(Locale.US, latLng.latitude, latLng.longitude)
                        resolveAddress(latLng)
                    }
                ) {
                    Marker(
                        state = MarkerState(position = selectedLatLng),
                        title = placeName.ifBlank { "Seçilen Konum" },
                        snippet = addressText
                    )
                }
            }

            Text(
                text = strings.locationHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = {
                    val fineGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val coarseGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (fineGranted || coarseGranted) {
                        fetchCurrentGpsLocation()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                enabled = !isFetchingGps,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("use_current_location_button")
            ) {
                if (isFetchingGps) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(strings.useCurrentLocation)
            }

            if (statusMessage != null) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            OutlinedTextField(
                value = placeName,
                onValueChange = { placeName = it },
                label = { Text("Konum Adı") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_name_input")
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = addressText.ifBlank {
                            "%.5f, %.5f".format(Locale.US, selectedLatLng.latitude, selectedLatLng.longitude)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    val now = System.currentTimeMillis()
                    Text(
                        text = "${DateTimeUtil.formatFullDateTime(now, language)} • ${DateTimeUtil.formatElapsedYears(now, language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Button(
                onClick = {
                    val finalName = placeName.trim().ifBlank {
                        addressText.substringBefore(",").ifBlank { "Kaydedilen Konum" }
                    }
                    val finalAddr = addressText.trim().ifBlank {
                        "%.5f, %.5f".format(Locale.US, selectedLatLng.latitude, selectedLatLng.longitude)
                    }
                    onLocationSelected(
                        selectedLatLng.latitude,
                        selectedLatLng.longitude,
                        finalName,
                        finalAddr
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_location_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.saveLocation)
            }
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): Pair<String, String>? =
    withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale("tr", "TR"))
            val results = geocoder.getFromLocation(lat, lng, 1)
            val addr = results?.firstOrNull() ?: return@withContext null
            val name = addr.featureName
                ?: addr.subLocality
                ?: addr.locality
                ?: addr.adminArea
                ?: "Konum"
            val fullAddress = addr.getAddressLine(0)
                ?: listOfNotNull(addr.subLocality, addr.locality, addr.countryName).joinToString(", ")
            name to fullAddress
        } catch (_: Exception) {
            null
        }
    }
