package com.example.utils

import java.util.Calendar

object GreetingUtils {
    fun timeBasedGreeting(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        return when (hourOfDay) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..20 -> "Good Evening"
            else -> "Late Night Vibes"
        }
    }

    fun contextualSubtitle(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        return when (hourOfDay) {
            in 5..11 -> "Start your day with pure acoustic clarity."
            in 12..16 -> "Keep your momentum flowing."
            in 17..20 -> "Unwind into rich, resonant sound."
            else -> "Midnight sessions crafted for deep focus."
        }
    }
}
