package com.example.model

data class UserProfile(
    val pin: String,
    val username: String,
    val avatarEmoji: String = "👾",
    val avatarUrl: String? = null,
    val title: String = "Jugador Retro",
    val level: Int = 1,
    val gamesPlayed: Int = 0,
    val speedrunRecordMs: Long? = null,
    val speedrunAttempts: Int = 0
)

val DEFAULT_PROFILES = mapOf(
    "11111" to UserProfile(
        pin = "11111",
        username = "PixelGamer_11111",
        avatarEmoji = "👾",
        title = "Maestro Retro 8-Bits",
        level = 42,
        gamesPlayed = 34
    ),
    "22222" to UserProfile(
        pin = "22222",
        username = "SpeedRunner_22222",
        avatarEmoji = "⚡",
        title = "Especialista en Retos",
        level = 28,
        gamesPlayed = 19
    ),
    "33333" to UserProfile(
        pin = "33333",
        username = "ArcadeKing_33333",
        avatarEmoji = "🕹️",
        title = "Campeón de Torneos",
        level = 35,
        gamesPlayed = 25
    ),
    "12344" to UserProfile(
        pin = "12344",
        username = "Socio VIP",
        avatarEmoji = "👑",
        title = "Admin · Sabotajes",
        level = 99,
        gamesPlayed = 50
    ),
    "12345" to UserProfile(
        pin = "12345",
        username = "Invitado",
        avatarEmoji = "🎮",
        title = "Jugador Retro",
        level = 10,
        gamesPlayed = 6
    ),
    "77777" to UserProfile(
        pin = "77777",
        username = "Host Nativo TV",
        avatarEmoji = "📱",
        title = "PS1 Host · Streaming TV",
        level = 88,
        gamesPlayed = 45
    )
)
