package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExternalMediaSnapshot(
    val title: String,
    val artist: String,
    val album: String,
    val packageName: String,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val artwork: Bitmap?
)

object NowPlayingBridge {
    private val _snapshot = MutableStateFlow<ExternalMediaSnapshot?>(null)
    val snapshot: StateFlow<ExternalMediaSnapshot?> = _snapshot.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    fun hasNotificationAccess(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, NowPlayingListenerService::class.java).flattenToString()
        return flat.split(":").any { it.equals(expected, ignoreCase = true) || it.contains(context.packageName) }
    }

    internal fun updateController(controller: MediaController?) {
        activeController = controller
        if (controller == null) {
            _snapshot.value = null
            return
        }
        val meta = controller.metadata ?: return
        val state = controller.playbackState
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: "Unknown Artist"
        val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = state?.position?.coerceAtLeast(0L) ?: 0L
        val playing = state?.state == PlaybackState.STATE_PLAYING ||
            state?.state == PlaybackState.STATE_BUFFERING

        _snapshot.value = ExternalMediaSnapshot(
            title = title,
            artist = artist,
            album = album,
            packageName = controller.packageName ?: "",
            isPlaying = playing,
            durationMs = duration,
            positionMs = position,
            artwork = art
        )
    }

    fun togglePlayPause() {
        val c = activeController ?: return
        val state = c.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun friendlyAppName(context: Context, packageName: String): String {
        if (packageName.isBlank()) return "System Media"
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }
}

class NowPlayingListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var observedController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            NowPlayingBridge.updateController(observedController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            NowPlayingBridge.updateController(observedController)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            val component = ComponentName(this, NowPlayingListenerService::class.java)
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            sessionManager = manager
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            bindBestController(manager.getActiveSessions(component))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshSessions()
    }

    override fun onListenerDisconnected() {
        runCatching {
            observedController?.unregisterCallback(controllerCallback)
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        observedController = null
        NowPlayingBridge.updateController(null)
        super.onListenerDisconnected()
    }

    private fun refreshSessions() {
        val manager = sessionManager ?: return
        runCatching {
            val component = ComponentName(this, NowPlayingListenerService::class.java)
            bindBestController(manager.getActiveSessions(component))
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull { it.metadata != null }

        if (best?.sessionToken == observedController?.sessionToken) {
            NowPlayingBridge.updateController(best)
            return
        }

        observedController?.unregisterCallback(controllerCallback)
        observedController = best
        best?.registerCallback(controllerCallback)
        NowPlayingBridge.updateController(best)
    }
}
