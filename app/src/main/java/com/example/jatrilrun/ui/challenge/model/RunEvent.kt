package com.example.jatrilrun.ui.challenge.model

import com.example.jatrilrun.R

data class RunEvent(
    val id: String,
    val title: String,
    val dateLocation: String,
    val distances: String,
    val price: String,
    val image: Int,
    val registrationOpen: Boolean = true
)

object SampleRunEvents {
    val bali = RunEvent(
        id = "bali",
        title = "Bali Trail Run 2026",
        dateLocation = "15 Nov · Kintamani, Bali",
        distances = "10K · 25K · 50K",
        price = "Rp 450.000",
        image = R.drawable.mountain,
        registrationOpen = true
    )
    
    val merapi = RunEvent(
        id = "jogja",
        title = "Merapi Caldera Race",
        dateLocation = "8 Nov · Kaliurang, Yogyakarta",
        distances = "10K · 30K",
        price = "Rp 350.000",
        image = R.drawable.mountain,
        registrationOpen = true
    )

    val all = listOf(bali, merapi)
}
