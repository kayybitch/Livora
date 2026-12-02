package com.example.config

import android.content.Context
import com.example.R

data class DeveloperProfileConfig(
    val name: String,
    val role: String,
    val project: String,
    val bio: String,
    val email: String,
    val githubUrl: String
)

data class StoryParagraphs(
    val title: String,
    val paragraphs: List<String>
)

data class WhyBuiltItem(
    val number: String,
    val title: String,
    val description: String
)

data class TechStackItem(
    val name: String,
    val category: String
)

data class TimelineMilestone(
    val step: String,
    val title: String,
    val description: String
)

data class LicenseEntry(
    val library: String,
    val author: String,
    val license: String
)

object DeveloperConfig {

    const val APP_NAME = "LIVORA"
    const val APP_VERSION = "1.0.0"
    const val APP_CATEGORY = "Music Player"
    const val APP_TAGLINE = "Where Music Meets Emotion."

    const val DEVELOPER_BIO =
        "An independent Android developer passionate about crafting beautiful digital experiences, modern interfaces, and innovative audio technology."

    fun resolveProfile(context: Context): DeveloperProfileConfig {
        return DeveloperProfileConfig(
            name = context.getString(R.string.developer_name),
            role = context.getString(R.string.developer_role),
            project = context.getString(R.string.developer_project),
            bio = DEVELOPER_BIO,
            email = context.getString(R.string.developer_email),
            githubUrl = context.getString(R.string.developer_github_url).trim()
        )
    }

    val storyBehindLivora = StoryParagraphs(
        title = "The Story Behind LIVORA",
        paragraphs = listOf(
            "LIVORA was born from inspiration, curiosity, and a passion for music.",
            "The idea started with admiration for modern music player applications and their ability to turn a simple listening experience into something beautiful.",
            "Inspired by applications with elegant interfaces, immersive album artwork, and seamless music experiences, I wanted to create something of my own.",
            "Not just another music player, but an application that represents creativity, dedication, and personal meaning.",
            "LIVORA is the result of that vision."
        )
    )

    val meaningOfLivora = StoryParagraphs(
        title = "Why LIVORA?",
        paragraphs = listOf(
            "The name LIVORA carries a personal story.",
            "It was inspired by someone special in my life, my girlfriend, Livia Putri Viviyanti.",
            "I wanted to create a name that was more than just a random brand. Something meaningful, memorable, and connected to a personal story.",
            "From that inspiration, the name LIVORA was born.",
            "A simple name with a deeper meaning behind it.",
            "For me, LIVORA is not just the name of an application. It is a reminder that inspiration can come from the people who make our lives meaningful."
        )
    )

    const val SIGNATURE_WORDMARK = "L I V O R A"
    const val SIGNATURE_CAPTION = "More than a name. A story behind every sound."

    val whyIBuiltThis = listOf(
        WhyBuiltItem(
            number = "01",
            title = "Creativity",
            description = "An opportunity to transform an idea into a real product."
        ),
        WhyBuiltItem(
            number = "02",
            title = "Passion for Music",
            description = "Creating a better and more immersive music listening experience."
        ),
        WhyBuiltItem(
            number = "03",
            title = "Learning & Engineering",
            description = "Exploring Android development, audio technology, and modern UI engineering."
        ),
        WhyBuiltItem(
            number = "04",
            title = "Personal Inspiration",
            description = "Building something meaningful inspired by someone special."
        )
    )

    val engineeringStack = listOf(
        TechStackItem("Kotlin", "Language"),
        TechStackItem("Jetpack Compose", "Declarative UI"),
        TechStackItem("Material 3", "Design System"),
        TechStackItem("Android Media3", "Media Session"),
        TechStackItem("ExoPlayer", "Playback Core"),
        TechStackItem("Room Database", "Local SQLite"),
        TechStackItem("DataStore", "Preferences"),
        TechStackItem("Retrofit", "Networking"),
        TechStackItem("Coroutines", "Concurrency"),
        TechStackItem("AudioEffect DSP", "Sound Engine"),
        TechStackItem("Liquid Glass UI", "Visual Craft"),
        TechStackItem("YouTube Music Discovery Integration", "Metadata API")
    )

    val livoraFeatures = listOf(
        "Offline Music Playback",
        "Background MediaSession",
        "Liquid Glass Interface",
        "5-Band Equalizer",
        "Bass Boost",
        "3D Virtualizer",
        "Unlimited Playlists",
        "Favorites",
        "Lyrics Synchronization",
        "Music Discovery",
        "Album Artwork Integration"
    )

    val projectTimeline = listOf(
        TimelineMilestone(
            step = "01",
            title = "The Idea",
            description = "Awal mula munculnya inspirasi untuk membangun music player sendiri."
        ),
        TimelineMilestone(
            step = "02",
            title = "Design Exploration",
            description = "Eksperimen dengan Liquid Glass UI dan berbagai konsep desain."
        ),
        TimelineMilestone(
            step = "03",
            title = "Audio Engineering",
            description = "Pengembangan sistem pemutar musik, Media3, dan audio processing."
        ),
        TimelineMilestone(
            step = "04",
            title = "Music Discovery",
            description = "Eksperimen integrasi pencarian musik dan metadata."
        ),
        TimelineMilestone(
            step = "05",
            title = "LIVORA",
            description = "Terwujudnya LIVORA sebagai sebuah aplikasi music player."
        )
    )

    val openSourceLicenses = listOf(
        LicenseEntry("Kotlin Standard Library & Coroutines", "JetBrains", "Apache License 2.0"),
        LicenseEntry("Jetpack Compose & Material 3", "Google AndroidX", "Apache License 2.0"),
        LicenseEntry("AndroidX Media3 & ExoPlayer", "Google AndroidX", "Apache License 2.0"),
        LicenseEntry("AndroidX Room & DataStore", "Google AndroidX", "Apache License 2.0"),
        LicenseEntry("Retrofit & OkHttp", "Square, Inc.", "Apache License 2.0"),
        LicenseEntry("Coil Image Loading", "Coil Contributors", "Apache License 2.0"),
        LicenseEntry("Kotlinx Serialization", "JetBrains", "Apache License 2.0")
    )
}
