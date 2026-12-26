package com.pulseaudio.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseaudio.player.model.AudioTrack
import com.pulseaudio.player.ui.theme.PulseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrackArtwork(
    track: AudioTrack,
    loadArt: suspend (AudioTrack) -> ImageBitmap?,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    var art by remember(track.id) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(track.id) {
        art = loadArt(track)
    }

    val gradientColors = remember(track.extension, track.folderName) {
        when (track.extension) {
            "FLAC", "WAV" -> listOf(Color(0xFF0F766E), Color(0xFF0369A1))
            "OPUS", "OGG", "AMR" -> listOf(Color(0xFF15803D), Color(0xFF0F766E))
            "M4A", "AAC" -> listOf(Color(0xFF4338CA), Color(0xFF0E7490))
            else -> listOf(Color(0xFF1E3A5F), Color(0xFF0F4C5C))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            Image(
                bitmap = art!!,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = AppIcons.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.44f)
            )
        }
    }
}

@Composable
fun PlayingEqualizerBars(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "eq")
    val bar1 by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14 * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PulseColors.Accent)
            )
        }
    }
}

@Composable
fun TrackRow(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    loadArt: suspend (AudioTrack) -> ImageBitmap?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowInfo: () -> Unit
) {
    val containerColor = if (isCurrent) PulseColors.AccentSoft else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            TrackArtwork(
                track = track,
                loadArt = loadArt,
                size = 50.dp,
                cornerRadius = 12.dp
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingEqualizerBars()
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    color = if (isCurrent) PulseColors.Accent else PulseColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = PulseColors.SurfaceElevated,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = track.extension,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = PulseColors.AccentSecondary,
                            fontSize = 9.sp
                        ),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${track.artist} • ${track.folderName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = if (track.durationMs > 0) track.formattedDuration else "--:--",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                color = if (isCurrent) PulseColors.Accent else PulseColors.TextMuted
            )
        )

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) AppIcons.HeartFilled else AppIcons.HeartOutline,
                contentDescription = "Favorite",
                tint = if (isFavorite) PulseColors.Favorite else PulseColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onShowInfo,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = AppIcons.Info,
                contentDescription = "File details",
                tint = PulseColors.TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    track: AudioTrack,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    loadArt: suspend (AudioTrack) -> ImageBitmap?,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = PulseColors.SurfaceElevated,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    track = track,
                    loadArt = loadArt,
                    size = 44.dp,
                    cornerRadius = 11.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = "${track.artist} • ${track.extension}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PulseColors.Accent)
                ) {
                    Icon(
                        imageVector = if (isPlaying) AppIcons.Pause else AppIcons.Play,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF042F2E),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = AppIcons.SkipNext,
                        contentDescription = "Next track",
                        tint = PulseColors.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = PulseColors.Accent,
                trackColor = Color.White.copy(alpha = 0.08f)
            )
        }
    }
}

@Composable
fun TrackInfoDialog(
    track: AudioTrack,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit
) {
    val dateText = remember(track.dateAddedSec) {
        if (track.dateAddedSec > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(Date(track.dateAddedSec * 1000L))
        } else {
            "Unknown"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PulseColors.SurfaceElevated,
        title = {
            Text(
                text = "Audio Details",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Title", track.title)
                InfoRow("File name", track.displayName)
                InfoRow("Artist", track.artist)
                InfoRow("Album", track.album)
                InfoRow("Folder", track.folderPath)
                InfoRow("Format", "${track.extension} (${track.mimeType.ifBlank { "audio" }})")
                InfoRow("Duration", if (track.durationMs > 0) track.formattedDuration else "Unknown")
                InfoRow("Size", track.formattedSize)
                InfoRow("Added", dateText)
                InfoRow("Source", if (track.isFromSaf) "Added folder / External" else "Device MediaStore")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onPlayNow()
                onDismiss()
            }) {
                Text("Play now", color = PulseColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PulseColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = PulseColors.AccentSecondary)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(color = PulseColors.TextPrimary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
