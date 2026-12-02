package com.example.motobuddy.data.model

data class Motorcycle(
    val make: String = "",
    val model: String = "",
    val year: Int = 2024,
    val odometerKm: Int = 0,
    val ownerName: String = "Rider"
) {
    fun displayTitle(): String = listOf(make, model)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { "Tap + to Select Motorcycle" }
}
