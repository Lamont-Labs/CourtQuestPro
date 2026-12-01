package com.courtquestpro

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Cosmetic identity only; deliberately independent of training and award state. */
internal enum class PlayerCardStyle(val label: String, val edition: String, val artworkId: String) {
    HOLOGRAPHIC("Shattered Chrome", "CHROME EDITION", "shattered-chrome"),
    CLASSIC("Leather Legacy", "LEATHER LEGACY", "leather-legacy"),
    BATTLE("Street Comic", "STREET SERIES", "street-comic"),
    OBSIDIAN("Arena Championship", "ARENA CHAMPIONS", "arena-championship"),
    PLAYBOOK("Court Blueprint", "COURT BLUEPRINT", "court-blueprint")
}

internal enum class PlayerCardPose(val label: String) {
    STANDING("Standing"), DRIBBLING("Dribbling"), ACTION("Action"),
    READY("Ready stance"), FOLLOWTHROUGH("Follow-through")
}

internal enum class PlayerCardFace(val label: String) {
    SHADOW("Shadowed"), BLANK("Featureless"), QUESTION("Question mark"), VISOR("Reflective visor")
}

internal data class PlayerCardIdentity(
    val style: PlayerCardStyle = PlayerCardStyle.HOLOGRAPHIC,
    val pose: PlayerCardPose = PlayerCardPose.STANDING,
    val face: PlayerCardFace = PlayerCardFace.SHADOW,
    val favorites: Set<PlayerCardStyle> = emptySet()
) {
    companion object {
        fun restore(style: String?, pose: String?, face: String?, favorites: Set<String> = emptySet()) = PlayerCardIdentity(
            PlayerCardStyle.entries.firstOrNull { it.name == style } ?: PlayerCardStyle.HOLOGRAPHIC,
            PlayerCardPose.entries.firstOrNull { it.name == pose } ?: PlayerCardPose.STANDING,
            PlayerCardFace.entries.firstOrNull { it.name == face } ?: PlayerCardFace.SHADOW,
            PlayerCardStyle.entries.filterTo(mutableSetOf()) { it.name in favorites }
        )
    }
}

internal object PlayerCardSelection {
    private const val PREFS = "courtquest_player_card"
    // Keep the existing persisted enum key so saved editions map to the new names.
    private const val STYLE = "selected_style_v1"
    private const val POSE = "selected_pose_v2"
    private const val FACE = "selected_face_v2"
    private const val FAVORITES = "favorite_editions_v1"
    private var revision by mutableIntStateOf(0)

    fun identity(context: Context): PlayerCardIdentity {
        @Suppress("UNUSED_VARIABLE") val observed = revision
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PlayerCardIdentity.restore(prefs.getString(STYLE, null),
            prefs.getString(POSE, null), prefs.getString(FACE, null),
            prefs.getStringSet(FAVORITES, null).orEmpty())
    }

    fun read(context: Context): PlayerCardStyle = identity(context).style

    fun write(context: Context, style: PlayerCardStyle): Boolean =
        write(context, identity(context).copy(style = style))

    /** One atomic synchronous transaction; callers exit only after disk confirms the save. */
    fun write(context: Context, identity: PlayerCardIdentity): Boolean {
        val persisted = persist(context, identity)
        if (persisted) notifySaved()
        return persisted
    }

    /** Disk-only transaction for callers already moving work off the main thread. */
    fun persist(context: Context, identity: PlayerCardIdentity): Boolean {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(STYLE, identity.style.name).putString(POSE, identity.pose.name)
            .putString(FACE, identity.face.name)
            .putStringSet(FAVORITES, identity.favorites.mapTo(mutableSetOf()) { it.name })
        return edit.commit()
    }

    /** Refresh Compose readers on their main-thread caller after a successful disk write. */
    fun notifySaved() { revision++ }
}
