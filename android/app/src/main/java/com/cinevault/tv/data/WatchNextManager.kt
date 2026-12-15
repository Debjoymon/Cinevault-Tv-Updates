package com.cinevault.tv.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.BaseColumns
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import com.cinevault.tv.MainActivity
import com.cinevault.tv.model.PlaybackProgressItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Syncs Continue Watching progress directly with the Android TV / Google TV home-screen
 * "Watch Next" channel via AndroidX TvProvider. Safely no-ops on non-TV or pre-Oreo devices.
 */
class WatchNextManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun syncWatchNext(item: PlaybackProgressItem) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        scope.launch {
            runCatching {
                val existingRowId = findProgramRowId(item.id)
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse("cinevault://watch?id=${Uri.encode(item.id)}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }

                val builder = WatchNextProgram.Builder()
                    .setType(
                        if (item.mediaType == "tv") {
                            TvContractCompat.WatchNextPrograms.TYPE_TV_EPISODE
                        } else {
                            TvContractCompat.WatchNextPrograms.TYPE_MOVIE
                        }
                    )
                    .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
                    .setTitle(item.title)
                    .setInternalProviderId(item.id)
                    .setDurationMillis((item.durationSeconds * 1000.0).toInt().coerceAtLeast(1000))
                    .setLastPlaybackPositionMillis((item.positionSeconds * 1000.0).toInt().coerceAtLeast(0))
                    .setLastEngagementTimeUtcMillis(item.updatedAtMillis)
                    .setIntent(launchIntent)

                if (item.mediaType == "tv") {
                    item.season?.let { builder.setSeasonNumber(it) }
                    item.episode?.let { builder.setEpisodeNumber(it) }
                    item.episodeTitle?.takeIf { it.isNotBlank() }?.let { builder.setEpisodeTitle(it) }
                }

                val artUrl = item.backdropURL ?: item.posterURL
                if (!artUrl.isNullOrBlank()) {
                    builder.setPosterArtUri(Uri.parse(artUrl))
                    builder.setPosterArtAspectRatio(
                        if (item.backdropURL != null) {
                            TvContractCompat.WatchNextPrograms.ASPECT_RATIO_16_9
                        } else {
                            TvContractCompat.WatchNextPrograms.ASPECT_RATIO_2_3
                        }
                    )
                }

                val values = builder.build().toContentValues()
                if (existingRowId != null) {
                    val uri = ContentUris.withAppendedId(TvContractCompat.WatchNextPrograms.CONTENT_URI, existingRowId)
                    context.contentResolver.update(uri, values, null, null)
                } else {
                    context.contentResolver.insert(TvContractCompat.WatchNextPrograms.CONTENT_URI, values)
                }
            }
        }
    }

    fun removeWatchNext(providerId: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        scope.launch {
            runCatching {
                val existingRowId = findProgramRowId(providerId) ?: return@runCatching
                val uri = ContentUris.withAppendedId(TvContractCompat.WatchNextPrograms.CONTENT_URI, existingRowId)
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    private fun findProgramRowId(providerId: String): Long? {
        val projection = arrayOf(
            BaseColumns._ID,
            TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID
        )
        context.contentResolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(BaseColumns._ID)
            val provIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID)
            if (idIdx < 0 || provIdx < 0) return null
            while (cursor.moveToNext()) {
                if (cursor.getString(provIdx) == providerId) {
                    return cursor.getLong(idIdx)
                }
            }
        }
        return null
    }
}
