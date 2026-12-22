package com.israadev.nuxlauncher.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Material3
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.israadev.nuxlauncher.core.TfnMusicService

@Composable
fun MusicScreen(onNavigateBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tracks = remember {
        context.assets.list("music").orEmpty()
            .filter { it.substringAfterLast('.', "").lowercase() in setOf("mp3", "m4a", "ogg", "wav", "flac") }
            .sortedBy { it.lowercase() }
    }
    fun command(action: String, index: Int? = null) {
        val intent = Intent(context, TfnMusicService::class.java).setAction(action)
        if (index != null) intent.putExtra(TfnMusicService.EXTRA_TRACK_INDEX, index)
        if (action == TfnMusicService.ACTION_PLAY) ContextCompat.startForegroundService(context, intent)
        else context.startService(intent)
    }
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Column {
                Text("TFN MUSIC", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${tracks.size} lagu tersedia", color = Color.LightGray, fontSize = 13.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0x223B82F6), RoundedCornerShape(18.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { command(TfnMusicService.ACTION_PREVIOUS) }) {
                Icon(Icons.Default.SkipPrevious, "Sebelumnya", tint = Color.White)
            }
            IconButton(onClick = { command(TfnMusicService.ACTION_TOGGLE) }) {
                Icon(Icons.Default.PlayArrow, "Putar/Jeda", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { command(TfnMusicService.ACTION_NEXT) }) {
                Icon(Icons.Default.SkipNext, "Berikutnya", tint = Color.White)
            }
        }
        if (tracks.isEmpty()) {
            Text("Belum ada lagu. Letakkan fail audio di app/src/main/assets/music/.", color = Color.LightGray)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(tracks) { index, name ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(Color(0x1FFFFFFF), RoundedCornerShape(12.dp))
                            .clickable { command(TfnMusicService.ACTION_PLAY, index) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Putar", tint = Color(0xFF72B7FF))
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(name.substringBeforeLast('.'), color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(name.substringAfterLast('.').uppercase(), color = Color.LightGray, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
