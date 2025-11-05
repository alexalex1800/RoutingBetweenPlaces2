package com.example.multistoprouter.model

import androidx.annotation.StringRes
import com.example.multistoprouter.R

enum class TravelMode(val directionsName: String, @StringRes val labelRes: Int) {
    WALKING("walking", R.string.mode_walk),
    DRIVING("driving", R.string.mode_drive),
    BICYCLING("bicycling", R.string.mode_bike),
    TRANSIT("transit", R.string.mode_transit);

    companion object {
        val default: TravelMode = DRIVING
        val all: List<TravelMode> = values().toList()
    }
}
