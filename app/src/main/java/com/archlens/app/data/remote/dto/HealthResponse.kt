package com.archlens.app.data.remote.dto

data class HealthResponse(
    val project: String,
    val status: String,
    val service: String
)