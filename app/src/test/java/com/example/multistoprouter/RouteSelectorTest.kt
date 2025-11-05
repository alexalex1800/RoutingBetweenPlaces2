package com.example.multistoprouter

import com.example.multistoprouter.data.selectPreferredRoute
import com.example.multistoprouter.model.CategoryCandidate
import com.example.multistoprouter.model.RouteSelection
import com.example.multistoprouter.model.RouteSummary
import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Test

class RouteSelectorTest {

    @Test
    fun `selectPreferredRoute picks candidate with shorter duration`() {
        val existing = createSelection(duration = 600, distance = 2000)
        val candidate = createSelection(duration = 500, distance = 5000)

        val result = selectPreferredRoute(existing, candidate)

        assertEquals(candidate, result)
    }

    @Test
    fun `selectPreferredRoute breaks ties with shorter distance`() {
        val existing = createSelection(duration = 600, distance = 5000)
        val candidate = createSelection(duration = 600, distance = 4000)

        val result = selectPreferredRoute(existing, candidate)

        assertEquals(candidate, result)
    }

    private fun createSelection(duration: Long, distance: Long): RouteSelection {
        val candidate = CategoryCandidate("id", "Candidate", "Address", LatLng(0.0, 0.0))
        val summary = RouteSummary(
            totalDurationSeconds = duration,
            totalDistanceMeters = distance,
            durationText = "$duration s",
            distanceText = "$distance m",
            viaCandidate = candidate
        )
        return RouteSelection(
            waypoints = listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0)),
            summary = summary,
            encodedPolyline = ""
        )
    }
}
