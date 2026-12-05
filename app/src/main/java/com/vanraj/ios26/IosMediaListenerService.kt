package com.vanraj.ios26

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt

class IosMediaListenerService : NotificationListenerService()

data class LiveMediaInfo(
    val title: String = "Not Playing",
    val artist: String = "Tap to open player",
    val artwork: ImageBitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val packageName: String? = null,
    val hasAccess: Boolean = false
)

object RealMediaController {
    private var cachedArtHash: Int = 0
    private var cachedArtImage: ImageBitmap? = null

    fun hasNotificationAccess(context: Context): Boolean = runCatching {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        enabled.contains(context.packageName)
    }.getOrDefault(false)

    fun openNotificationAccessSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun getActiveController(context: Context): MediaController? = runCatching {
        if (!hasNotificationAccess(context)) return null
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val cn = ComponentName(context, IosMediaListenerService::class.java)
        val sessions = msm.getActiveSessions(cn)
        sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.metadata != null }
            ?: sessions.firstOrNull()
    }.getOrNull()

    fun readState(context: Context): LiveMediaInfo {
        val access = hasNotificationAccess(context)
        val ctrl = getActiveController(context)
        if (ctrl == null) {
            val active = SystemMediaHelper.isMusicActive(context)
            return LiveMediaInfo(
                title = if (active) "Now Playing" else "Not Playing",
                artist = if (!access) "Tap 'Enable Full Control' below" else "Open any music app",
                isPlaying = active,
                hasAccess = access
            )
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val playing = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: if (playing) "Now Playing" else "Not Playing"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
            ?: ctrl.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        var pos = (pb?.position ?: 0L).coerceAtLeast(0L)
        if (playing && pb != null && pb.lastPositionUpdateTime > 0L) {
            val elapsed = (SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime).coerceAtLeast(0L)
            pos = (pos + (elapsed * pb.playbackSpeed).toLong()).coerceAtLeast(0L)
        }
        if (duration > 0L) pos = pos.coerceAtMost(duration)

        val artBmp = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val artImg = if (artBmp != null) {
            val h = title.hashCode() * 31 + artBmp.width * 17 + artBmp.height
            if (h != cachedArtHash || cachedArtImage == null) {
                val maxSide = 240
                val scaled = if (artBmp.width > maxSide || artBmp.height > maxSide) {
                    val ratio = maxSide.toFloat() / maxOf(artBmp.width, artBmp.height)
                    Bitmap.createScaledBitmap(
                        artBmp,
                        (artBmp.width * ratio).roundToInt().coerceAtLeast(1),
                        (artBmp.height * ratio).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else artBmp
                cachedArtHash = h
                cachedArtImage = scaled.asImageBitmap()
            }
            cachedArtImage
        } else null

        return LiveMediaInfo(
            title = title,
            artist = artist,
            artwork = artImg,
            isPlaying = playing,
            positionMs = pos,
            durationMs = duration,
            packageName = ctrl.packageName,
            hasAccess = access
        )
    }

    fun playPause(context: Context) {
        val ctrl = getActiveController(context)
        if (ctrl != null) {
            val state = ctrl.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
        } else {
            SystemMediaHelper.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun next(context: Context) {
        val ctrl = getActiveController(context)
        if (ctrl != null) ctrl.transportControls.skipToNext()
        else SystemMediaHelper.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous(context: Context) {
        val ctrl = getActiveController(context)
        if (ctrl != null) ctrl.transportControls.skipToPrevious()
        else SystemMediaHelper.sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun seekTo(context: Context, posMs: Long) {
        getActiveController(context)?.transportControls?.seekTo(posMs.coerceAtLeast(0L))
    }

    fun skipBy(context: Context, deltaMs: Long) {
        val info = readState(context)
        if (info.durationMs > 0L) {
            seekTo(context, (info.positionMs + deltaMs).coerceIn(0L, info.durationMs))
        }
    }

    fun openActivePlayer(context: Context) {
        val pkg = getActiveController(context)?.packageName
        if (!pkg.isNullOrBlank()) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return
            }
        }
        SystemMediaHelper.openMusicApp(context)
    }

    fun formatTime(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        return "%d:%02d".format(m, s)
    }
}
