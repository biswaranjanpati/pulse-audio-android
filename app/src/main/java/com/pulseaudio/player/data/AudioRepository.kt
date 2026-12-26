package com.pulseaudio.player.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.documentfile.provider.DocumentFile
import com.pulseaudio.player.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class AudioRepository(private val context: Context) {

    private val albumArtCache = object : LruCache<String, ImageBitmap>(48) {}
    private val knownAudioExtensions = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr",
        "3gp", "3gpp", "wma", "mid", "midi", "awb", "webm", "mka", "alac", "aiff"
    )

    suspend fun scanAllAudio(safFolderUris: Set<String>): List<AudioTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AudioTrack>()
        val seenNamesAndSizes = mutableSetOf<String>()

        // 1. Scan MediaStore.Audio.Media WITHOUT filtering IS_MUSIC so recordings,
        //    WhatsApp audio, call recordings, downloads, and voice notes are all found.
        result.addAll(queryMediaStoreAudio())
        result.forEach { seenNamesAndSizes.add("${it.displayName.lowercase(Locale.ROOT)}_${it.sizeBytes}") }

        // 2. Also scan any user-added SAF folders (useful for .nomedia or hidden folders).
        safFolderUris.forEach { rawUri ->
            runCatching {
                val treeUri = Uri.parse(rawUri)
                val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
                if (treeDoc != null && treeDoc.canRead()) {
                    val safTracks = mutableListOf<AudioTrack>()
                    scanDocumentFolder(
                        folder = treeDoc,
                        parentLabel = treeDoc.name ?: "Added Folder",
                        out = safTracks,
                        depth = 0
                    )
                    safTracks.forEach { track ->
                        val dedupeKey = "${track.displayName.lowercase(Locale.ROOT)}_${track.sizeBytes}"
                        if (seenNamesAndSizes.add(dedupeKey)) {
                            result.add(track)
                        }
                    }
                }
            }
        }

        result.sortedByDescending { it.dateAddedSec }
    }

    private fun queryMediaStoreAudio(): List<AudioTrack> {
        val tracks = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val displayCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (size <= 0L) continue

                    val rawDisplay = if (displayCol >= 0) cursor.getString(displayCol) else null
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                    val displayName = rawDisplay?.takeIf { it.isNotBlank() }
                        ?: rawTitle?.takeIf { it.isNotBlank() }
                        ?: "Audio $id"

                    val cleanTitle = when {
                        !rawTitle.isNullOrBlank() && !rawTitle.equals("<unknown>", ignoreCase = true) -> rawTitle
                        else -> displayName.substringBeforeLast('.')
                    }

                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }

                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                        "Unknown Album"
                    } else {
                        rawAlbum
                    }

                    val albumId = if (albumIdCol >= 0 && !cursor.isNull(albumIdCol)) cursor.getLong(albumIdCol) else null
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol).coerceAtLeast(0L) else 0L
                    val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null).orEmpty()
                    val fullPath = (if (dataCol >= 0) cursor.getString(dataCol) else null).orEmpty()
                    val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""

                    val folderPath = when {
                        relativePath.isNotBlank() -> relativePath.trimEnd('/')
                        fullPath.isNotBlank() -> File(fullPath).parent?.removePrefix("/storage/emulated/0/")
                            ?.trimEnd('/').orEmpty()
                        else -> "Internal Storage"
                    }.ifBlank { "Internal Storage" }

                    val folderName = folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

                    tracks.add(
                        AudioTrack(
                            id = "ms_$id",
                            mediaStoreId = id,
                            uri = contentUri,
                            title = cleanTitle,
                            displayName = displayName,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = dateAdded,
                            mimeType = mimeType,
                            folderPath = folderPath,
                            folderName = folderName,
                            isFromSaf = false
                        )
                    )
                }
            }
        }

        return tracks
    }

    private fun scanDocumentFolder(
        folder: DocumentFile,
        parentLabel: String,
        out: MutableList<AudioTrack>,
        depth: Int
    ) {
        if (depth > 4) return // Prevent excessive recursion on huge trees
        val children = runCatching { folder.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isDirectory) {
                val childName = child.name ?: continue
                if (childName.startsWith(".thumbnails", ignoreCase = true)) continue
                scanDocumentFolder(
                    folder = child,
                    parentLabel = "$parentLabel/$childName",
                    out = out,
                    depth = depth + 1
                )
            } else if (child.isFile) {
                val name = child.name ?: continue
                val mime = child.type.orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val isAudio = mime.startsWith("audio/") || ext in knownAudioExtensions
                if (!isAudio) continue

                val size = child.length().coerceAtLeast(0L)
                if (size <= 0L) continue

                val duration = readDurationQuietly(child.uri)
                val folderName = parentLabel.substringAfterLast('/').ifBlank { "Added Folder" }

                out.add(
                    AudioTrack(
                        id = "saf_${child.uri.hashCode()}_${name.hashCode()}",
                        mediaStoreId = null,
                        uri = child.uri,
                        title = name.substringBeforeLast('.'),
                        displayName = name,
                        artist = "Local File",
                        album = folderName,
                        albumId = null,
                        durationMs = duration,
                        sizeBytes = size,
                        dateAddedSec = (child.lastModified() / 1000L).coerceAtLeast(0L),
                        mimeType = mime.ifBlank { "audio/*" },
                        folderPath = parentLabel,
                        folderName = folderName,
                        isFromSaf = true
                    )
                )
            }
        }
    }

    suspend fun trackFromExternalUri(uri: Uri): AudioTrack? = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio Track"
            var sizeBytes = 0L

            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.')
            var artist = "External Audio"
            var album = "Opened File"
            var duration = 0L
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { duration = it }
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }

            AudioTrack(
                id = "ext_${uri.hashCode()}",
                mediaStoreId = null,
                uri = uri,
                title = title,
                displayName = displayName,
                artist = artist,
                album = album,
                albumId = null,
                durationMs = duration,
                sizeBytes = sizeBytes,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                mimeType = context.contentResolver.getType(uri) ?: "audio/*",
                folderPath = "Opened File",
                folderName = "Opened File",
                isFromSaf = true
            )
        }.getOrNull()
    }

    suspend fun triggerMediaRescan() = withContext(Dispatchers.IO) {
        val commonDirs = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PODCASTS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_NOTIFICATIONS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_ALARMS),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RECORDINGS)
            } else {
                File(Environment.getExternalStorageDirectory(), "Recordings")
            },
            File(Environment.getExternalStorageDirectory(), "Call"),
            File(Environment.getExternalStorageDirectory(), "Voice Recorder")
        ).filter { it.exists() }.map { it.absolutePath }.toTypedArray()

        if (commonDirs.isNotEmpty()) {
            runCatching {
                MediaScannerConnection.scanFile(context, commonDirs, null, null)
            }
        }
    }

    suspend fun loadAlbumArt(track: AudioTrack): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheKey = track.albumId?.let { "album_$it" } ?: "uri_${track.id}"
        albumArtCache.get(cacheKey)?.let { return@withContext it }

        val bitmap: Bitmap? = try {
            // Try MediaStore album art first (fast path)
            track.albumArtUri?.let { artUri ->
                context.contentResolver.openInputStream(artUri)?.use { stream ->
                    decodeSampledBitmap(stream.readBytes(), 360)
                }
            }
        } catch (_: Throwable) {
            null
        } ?: try {
            // Fallback to embedded picture inside audio file
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, track.uri)
                retriever.embeddedPicture?.let { bytes -> decodeSampledBitmap(bytes, 360) }
            } finally {
                runCatching { retriever.release() }
            }
        } catch (_: Throwable) {
            null
        }

        val imageBitmap = bitmap?.asImageBitmap()
        if (imageBitmap != null) {
            albumArtCache.put(cacheKey, imageBitmap)
        }
        imageBitmap
    }

    private fun decodeSampledBitmap(bytes: ByteArray, targetSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > targetSize * 2 || bounds.outHeight / sample > targetSize * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun readDurationQuietly(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
