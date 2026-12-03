package com.unistay.android.domain.model.model

import java.io.Serializable

data class University(
    val id: String,
    val name: String,
    val shortName: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val district: String = "Hà Nội",
    val city: String = "Hà Nội"
) : Serializable
