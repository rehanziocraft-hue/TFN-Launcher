package com.israadev.nuxlauncher.core.background

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File

/**
 * Installs one bundled VidGap clip as the launcher's normal home background.
 * The video and a small poster are copied to filesDir so the existing HomeVideoLayer
 * can play it without decoding the APK asset on every screen composition.
 */
object BundledHomeBackground {
    data class Clip(val title: String, val asset: String)

    val clips = listOf(
        Clip("Background 1", "vidgap-com-goprin_wllperlive-7706802993038986517-(non-wm).mp4"),
        Clip("Background 2", "vidgap-com-jvs.wallpaper-7529230155307306296-(non-wm).mp4"),
        Clip("Background 3", "vidgap-com-shun_anime_music-7505377363115396357-(non-wm).mp4"),
        Clip("Background 4", "vidgap-com-zaraki.wallpaper-7642542294255652117-(non-wm).mp4"),
        Clip("Background 5", "vidgap_live_wallper4k_7559401044992593159_hd.mp4")
    )

    const val BUILT_IN_MARKER = "home_bg_builtin"

    fun install(context: Context, clip: Clip): Boolean {
        val video = HomeVideo.file(context)
        val poster = File(context.filesDir, "home_bg")
        val videoTmp = File(context.filesDir, "home_bg_video.tmp")
        val posterTmp = File(context.filesDir, "home_bg.tmp")
        val retriever = MediaMetadataRetriever()
        return try {
            context.assets.open("backgrounds/${clip.asset}").use { input ->
                videoTmp.outputStream().use { output -> input.copyTo(output) }
            }
            retriever.setDataSource(videoTmp.absolutePath)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return false
            val scale = minOf(1f, 1280f / maxOf(frame.width, frame.height).toFloat())
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(
                frame, (frame.width * scale).toInt().coerceAtLeast(1),
                (frame.height * scale).toInt().coerceAtLeast(1), true
            ) else frame
            posterTmp.outputStream().use {
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 86, it)) return false
            }
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
            retriever.release()

            if (poster.exists()) poster.delete()
            if (!posterTmp.renameTo(poster)) return false
            if (video.exists()) video.delete()
            if (!videoTmp.renameTo(video)) return false
            File(context.filesDir, BUILT_IN_MARKER).writeText(clip.asset)
            true
        } catch (_: Throwable) {
            false
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
            videoTmp.delete()
            posterTmp.delete()
        }
    }

    fun isBuiltIn(context: Context): Boolean =
        File(context.filesDir, BUILT_IN_MARKER).exists()
}
