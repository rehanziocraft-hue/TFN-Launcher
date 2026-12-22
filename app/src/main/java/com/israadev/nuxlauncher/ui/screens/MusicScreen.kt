package com.israadev.nuxlauncher.ui.screens

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.content.Intent
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlin.math.roundToInt
import com.israadev.nuxlauncher.core.TfnMusicService
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.delay

private data class TfnMusicTrack(val id: Int, val title: String, val artist: String)

private val TFN_MUSIC_TRACKS = listOf(
    TfnMusicTrack(0, "School Rooftop", "Artist not confirmed"),
    TfnMusicTrack(1, "Comfort Chain (Ambient)", "Artist not confirmed"),
    TfnMusicTrack(2, "Let You Break My Heart Again", "Laufey"),
    TfnMusicTrack(3, "Ladyfinger", "Artist not confirmed"),
    TfnMusicTrack(4, "Killswitch Lullaby", "Artist not confirmed"),
    TfnMusicTrack(5, "Rough Day", "Artist not confirmed"),
    TfnMusicTrack(6, "Parfum d'étoiles", "Ichiko Aoba"),
    TfnMusicTrack(7, "Duvet", "bôa"),
    TfnMusicTrack(8, "Show Me How", "Men I Trust"),
    TfnMusicTrack(9, "Here With Me", "d4vd")
)

private const val TFN_MUSIC_PREFS = "tfn_music_library"
private fun uriKey(trackId: Int) = "track_uri_$trackId"

@Composable
fun MusicScreen(onNavigateBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxMusicVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeLevel by remember(audioManager) {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxMusicVolume)
    }
    val prefs = remember(context) { context.getSharedPreferences(TFN_MUSIC_PREFS, Context.MODE_PRIVATE) }
    var audioUris by remember {
        mutableStateOf(TFN_MUSIC_TRACKS.mapNotNull { t ->
            prefs.getString(uriKey(t.id), null)?.let { t.id to it }
        }.toMap())
    }
    var pendingTrackId by remember { mutableIntStateOf(-1) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentTrackId by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = pendingTrackId
        if (uri != null && id >= 0) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            prefs.edit().putString(uriKey(id), uri.toString()).apply()
            audioUris = audioUris + (id to uri.toString())
        }
        pendingTrackId = -1
    }

    val controllerFuture = remember(context) {
        val token = SessionToken(context, ComponentName(context, TfnMusicService::class.java))
        MediaController.Builder(context, token).buildAsync()
    }
    DisposableEffect(controllerFuture) {
        controllerFuture.addListener(
            { runCatching { controller = controllerFuture.get() } },
            ContextCompat.getMainExecutor(context)
        )
        onDispose {
            MediaController.releaseFuture(controllerFuture)
            controller = null
        }
    }

    DisposableEffect(controller) {
        val player = controller
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentTrackId = mediaItem?.mediaId?.toIntOrNull() ?: -1
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        }
        player.addListener(listener)
        currentTrackId = player.currentMediaItem?.mediaId?.toIntOrNull() ?: -1
        isPlaying = player.isPlaying
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(controller) {
        while (true) {
            val player = controller
            if (player != null) {
                val duration = player.duration
                val position = player.currentPosition
                durationMs = if (duration > 0L && duration != C.TIME_UNSET) duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else 0
                positionMs = position.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            }
            delay(500)
        }
    }

    fun playTrack(trackId: Int) {
        val player = controller ?: return
        val available = TFN_MUSIC_TRACKS.filter { audioUris[it.id] != null }
        val index = available.indexOfFirst { it.id == trackId }
        if (index < 0) return
        val mediaItems = available.map { track ->
            val metadata = MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build()
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(Uri.parse(audioUris.getValue(track.id)))
                .setMediaMetadata(metadata)
                .build()
        }
        player.setMediaItems(mediaItems, index, C.TIME_UNSET)
        player.prepare()
        player.play()
    }

    val currentTrack = TFN_MUSIC_TRACKS.firstOrNull { it.id == currentTrackId }
    val readyCount = audioUris.size

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Outlined.LibraryMusic, contentDescription = null, tint = AmberUi.AccentSoft, modifier = Modifier.size(30.dp))
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text("TFN MUSIC", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AmberUi.Text)
                Text("$readyCount / 10 audio files added", color = AmberUi.TextDim, fontSize = 12.sp)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.amberGlass(RoundedCornerShape(18.dp)),
            colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(currentTrack?.title ?: "Nothing playing", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = AmberUi.Text)
                Text(currentTrack?.artist ?: "Choose an imported track", color = AmberUi.TextDim, fontSize = 12.sp)
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    onValueChangeFinished = { if (durationMs > 0) controller?.seekTo((durationMs * progress).toLong()) },
                    enabled = durationMs > 0
                )
                Row {
                    Text(formatMusicTime(positionMs), fontSize = 11.sp, color = AmberUi.TextDim)
                    Spacer(Modifier.weight(1f))
                    Text(formatMusicTime(durationMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller?.seekToPreviousMediaItem() }, enabled = readyCount > 0) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
                    }
                    IconButton(onClick = { if (isPlaying) controller?.pause() else controller?.play() }, enabled = controller != null && readyCount > 0) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play or pause", modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = { controller?.seekToNextMediaItem() }, enabled = readyCount > 0) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next")
                    }
                }
                Text("Volume", fontSize = 11.sp, color = AmberUi.TextDim)
                Slider(
                    value = volumeLevel,
                    onValueChange = { level ->
                        volumeLevel = level
                        audioManager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            (maxMusicVolume * level).roundToInt().coerceIn(0, maxMusicVolume),
                            0
                        )
                    }
                )
            }
        }

        Text("PLAYLIST · 10 TRACKS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AmberUi.AccentSoft)
        Text(
            "Pilih Add audio untuk memasangkan file audio yang kamu miliki atau berhak gunakan. TFN tidak menyertakan rekaman berhak cipta.",
            fontSize = 11.sp,
            color = AmberUi.TextDim
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TFN_MUSIC_TRACKS, key = { it.id }) { track ->
                val hasAudio = audioUris.containsKey(track.id)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.amberGlass(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(
                        containerColor = if (currentTrackId == track.id) AmberUi.Accent.copy(alpha = 0.20f) else androidx.compose.ui.graphics.Color.Transparent
                    )
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, color = AmberUi.Text)
                            Text(track.artist, fontSize = 11.sp, color = AmberUi.TextDim)
                        }
                        if (hasAudio) {
                            IconButton(onClick = { playTrack(track.id) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play " + track.title)
                            }
                        } else {
                            Button(onClick = {
                                pendingTrackId = track.id
                                pickAudio.launch(arrayOf("audio/*"))
                            }) {
                                Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Add audio", modifier = Modifier.padding(start = 5.dp), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        if (controller == null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("Connecting music player…", fontSize = 11.sp, color = AmberUi.TextDim)
            }
        }
    }
}

private fun formatMusicTime(ms: Int): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
