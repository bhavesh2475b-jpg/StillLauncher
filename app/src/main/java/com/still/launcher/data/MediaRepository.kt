package com.still.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.still.launcher.service.StillMediaListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingState(
    val hasAccess: Boolean = false,
    val isActive: Boolean = false,
    val packageName: String? = null,
    val appLabel: String = "",
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val positionMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val lastUpdateElapsedMillis: Long = 0L,
    val playbackSpeed: Float = 1f,
    val albumArt: Bitmap? = null
) {
    fun currentPositionMillis(nowElapsedMillis: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || durationMillis <= 0L) return positionMillis.coerceIn(0L, durationMillis.coerceAtLeast(0L))
        val elapsed = (nowElapsedMillis - lastUpdateElapsedMillis).coerceAtLeast(0L)
        return (positionMillis + (elapsed * playbackSpeed).toLong()).coerceIn(0L, durationMillis)
    }
}

class MediaRepository(private val context: Context) {

    private val componentName = ComponentName(context, StillMediaListenerService::class.java)
    private val sessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _nowPlaying = MutableStateFlow(NowPlayingState())
    val nowPlaying: StateFlow<NowPlayingState> = _nowPlaying.asStateFlow()

    private var activeController: MediaController? = null
    private var listenerRegistered = false

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishFromController(activeController)
        }

        override fun onSessionDestroyed() {
            refresh()
        }
    }

    fun hasMediaAccess(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    fun refresh() {
        val granted = hasMediaAccess()
        if (!granted) {
            unregisterSessionListener()
            detachController()
            _nowPlaying.value = NowPlayingState(hasAccess = false)
            return
        }

        registerSessionListener()
        runCatching {
            val controllers = sessionManager.getActiveSessions(componentName)
            bindBestController(controllers)
        }.onFailure {
            _nowPlaying.value = NowPlayingState(hasAccess = true, isActive = false)
        }
    }

    private fun registerSessionListener() {
        if (listenerRegistered) return
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                componentName,
                mainHandler
            )
            listenerRegistered = true
        }
    }

    private fun unregisterSessionListener() {
        if (!listenerRegistered) return
        runCatching {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        listenerRegistered = false
    }

    private fun bindBestController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            detachController()
            _nowPlaying.value = NowPlayingState(hasAccess = true, isActive = false)
            return
        }

        // Prefer a currently playing session, otherwise first active session with metadata
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.metadata != null
        } ?: controllers.first()

        if (activeController?.sessionToken != best.sessionToken) {
            detachController()
            activeController = best
            best.registerCallback(controllerCallback, mainHandler)
        }
        publishFromController(best)
    }

    private fun detachController() {
        activeController?.let { controller ->
            runCatching { controller.unregisterCallback(controllerCallback) }
        }
        activeController = null
    }

    private fun publishFromController(controller: MediaController?) {
        if (controller == null) {
            _nowPlaying.value = NowPlayingState(hasAccess = hasMediaAccess(), isActive = false)
            return
        }
        val meta = controller.metadata
        val playback = controller.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val isPlaying = playback?.state == PlaybackState.STATE_PLAYING
        val pkg = controller.packageName
        val appLabel = runCatching {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault("")

        _nowPlaying.value = NowPlayingState(
            hasAccess = true,
            isActive = title.isNotBlank() || playback != null,
            packageName = pkg,
            appLabel = appLabel,
            title = title.ifBlank { appLabel.ifBlank { "Now playing" } },
            artist = artist,
            isPlaying = isPlaying,
            positionMillis = playback?.position?.coerceAtLeast(0L) ?: 0L,
            durationMillis = duration,
            lastUpdateElapsedMillis = playback?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            playbackSpeed = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            albumArt = art
        )
    }

    fun playPause() {
        val controller = activeController ?: return
        val state = controller.playbackState?.state
        runCatching {
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun openActivePlayer() {
        val pkg = activeController?.packageName
        val intent = if (!pkg.isNullOrBlank()) {
            context.packageManager.getLaunchIntentForPackage(pkg)
        } else {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
        }
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) {
            runCatching { context.startActivity(intent) }
        }
    }

    fun openNotificationListenerSettings() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
