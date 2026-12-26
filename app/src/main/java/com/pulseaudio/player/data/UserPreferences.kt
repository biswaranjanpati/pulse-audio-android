package com.pulseaudio.player.data

import android.content.Context
import com.pulseaudio.player.model.SortOption

class UserPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("pulse_audio_prefs", Context.MODE_PRIVATE)

    fun getFavoriteIds(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun setFavoriteIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, ids).apply()
    }

    fun getSafFolderUris(): Set<String> =
        prefs.getStringSet(KEY_SAF_FOLDERS, emptySet())?.toSet() ?: emptySet()

    fun setSafFolderUris(uris: Set<String>) {
        prefs.edit().putStringSet(KEY_SAF_FOLDERS, uris).apply()
    }

    fun getSortOption(): SortOption {
        val raw = prefs.getString(KEY_SORT, SortOption.DATE_DESC.name)
        return SortOption.entries.firstOrNull { it.name == raw } ?: SortOption.DATE_DESC
    }

    fun setSortOption(option: SortOption) {
        prefs.edit().putString(KEY_SORT, option.name).apply()
    }

    fun getHideShortClips(): Boolean =
        prefs.getBoolean(KEY_HIDE_SHORT_CLIPS, false)

    fun setHideShortClips(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_SHORT_CLIPS, hide).apply()
    }

    fun getPlaybackSpeed(): Float =
        prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.5f, 2.5f)

    fun setPlaybackSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_SPEED, speed).apply()
    }

    companion object {
        private const val KEY_FAVORITES = "favorite_ids"
        private const val KEY_SAF_FOLDERS = "saf_folder_uris"
        private const val KEY_SORT = "sort_option"
        private const val KEY_HIDE_SHORT_CLIPS = "hide_short_clips"
        private const val KEY_SPEED = "playback_speed"
    }
}
