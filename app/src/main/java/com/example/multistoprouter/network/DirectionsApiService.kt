package com.example.multistoprouter.network

import retrofit2.http.GET
import retrofit2.http.Query

interface DirectionsApiService {
    @GET("maps/api/directions/json")
    suspend fun directions(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("mode") mode: String,
        @Query("waypoints") waypoints: String?,
        @Query("key") apiKey: String
    ): DirectionsResponse
}
