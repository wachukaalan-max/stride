package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LiveWallpaperStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String
) {
    EMERALD_M240I(
        id = "emerald_m240i",
        title = "Emerald M240i Edition",
        subtitle = "Metallic emerald BMW M240i with dynamic glass reflections",
        badge = "Default"
    ),
    WATER_RIPPLES(
        id = "water_ripples",
        title = "Still Water Ripples",
        subtitle = "Concentric droplet waves on calm dark water",
        badge = "Classic"
    ),
    AURORA_SILK(
        id = "aurora_silk",
        title = "Aurora Silk Flow",
        subtitle = "Fluid emerald & cyan magnetic ribbons with motes",
        badge = "New"
    ),
    LIQUID_ORBS(
        id = "liquid_orbs",
        title = "Bioluminescent Orbs",
        subtitle = "Drifting liquid-glass spheres & caustic glows",
        badge = "New"
    ),
    CHRONO_HORIZON(
        id = "chrono_horizon",
        title = "2027 Chrono Horizon",
        subtitle = "Harmonic wave horizon & rising starlight",
        badge = "New"
    );

    fun next(): LiveWallpaperStyle {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromId(raw: String?): LiveWallpaperStyle =
            entries.firstOrNull { it.id == raw } ?: EMERALD_M240I
    }
}

object WallpaperPreferenceStore {
    private const val PREFS_NAME = "stride_wallpaper_prefs"
    private const val KEY_STYLE = "live_wallpaper_style"
    private const val KEY_TRIED_NEW = "tried_new_wallpaper"

    private val _styleFlow = MutableStateFlow(LiveWallpaperStyle.EMERALD_M240I)
    val styleFlow: StateFlow<LiveWallpaperStyle> = _styleFlow.asStateFlow()

    private val _hasTriedNewFlow = MutableStateFlow(false)
    val hasTriedNewFlow: StateFlow<Boolean> = _hasTriedNewFlow.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _styleFlow.value = LiveWallpaperStyle.fromId(prefs.getString(KEY_STYLE, null))
        _hasTriedNewFlow.value = prefs.getBoolean(KEY_TRIED_NEW, false)
        initialized = true
    }

    fun setStyle(context: Context, style: LiveWallpaperStyle) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val tried = _hasTriedNewFlow.value || style != LiveWallpaperStyle.EMERALD_M240I
        prefs.edit()
            .putString(KEY_STYLE, style.id)
            .putBoolean(KEY_TRIED_NEW, tried)
            .apply()
        _styleFlow.value = style
        _hasTriedNewFlow.value = tried
        initialized = true
    }

    fun cycleNext(context: Context): LiveWallpaperStyle {
        ensureInitialized(context)
        val next = _styleFlow.value.next()
        setStyle(context, next)
        return next
    }
}
