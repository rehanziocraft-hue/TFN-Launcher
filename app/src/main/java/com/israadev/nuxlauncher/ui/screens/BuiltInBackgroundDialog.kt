package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.background.BundledHomeBackground

@Composable
internal fun BuiltInBackgroundDialog(
    onSelect: (BundledHomeBackground.Clip) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("VidGap Dynamic Background") },
        text = {
            Column {
                Text("Pilih salah satu dari 5 video bawaan. Video diputar tanpa suara.")
                BundledHomeBackground.clips.forEach { clip ->
                    TextButton(
                        onClick = { onSelect(clip) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(clip.title)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
