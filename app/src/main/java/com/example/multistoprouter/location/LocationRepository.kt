package com.example.multistoprouter.location

import android.annotation.SuppressLint
import android.location.Location
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class LocationRepository(private val client: FusedLocationProviderClient) {
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Result<Location> {
        return runCatching {
            suspendCancellableCoroutine { continuation ->
                val tokenSource = CancellationTokenSource()
                val task = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
                task.addOnSuccessListener { location ->
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }
                task.addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
                continuation.invokeOnCancellation { tokenSource.cancel() }
            }
        }
    }
}
