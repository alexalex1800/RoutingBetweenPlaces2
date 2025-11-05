package com.example.multistoprouter.data

import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) {
            continuation.resume(result)
        }
    }
    addOnFailureListener { throwable ->
        if (continuation.isActive) {
            continuation.resumeWithException(throwable)
        }
    }
    continuation.invokeOnCancellation { cancel() }
}
