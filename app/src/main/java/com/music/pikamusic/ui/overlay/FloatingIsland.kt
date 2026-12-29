package com.music.pikamusic.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.media3.common.Player
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.music.pikamusic.data.listentogether.ListenTogether
import com.music.pikamusic.data.model.Song
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.playback.PlaybackPosition
import com.music.pikamusic.playback.toSong
import com.music.pikamusic.ui.components.ISLAND_COMPACT_HEIGHT
import com.music.pikamusic.ui.components.ISLAND_COMPACT_WIDTH
import com.music.pikamusic.ui.components.ISLAND_EXPANDED_HEIGHT
import com.music.pikamusic.ui.components.ISLAND_EXPANDED_WIDTH
import com.music.pikamusic.ui.theme.PikaMusicTheme

/**
 * The Dynamic Island over other apps, around the camera.
 *
 * Owned by the playback service rather than the activity, so it stays when the
 * app is closed. It reads the player directly twice a second, which also covers
 * the crossfade swapping one player for another underneath the session.
 *
 * The pill, the open island and the notices each have a window of a fixed size.
 * Resizing one window moves it a frame before or after its content is redrawn,
 * which shows as the island jumping sideways.
 */
object FloatingIsland {

    private val handler = Handler(Looper.getMainLooper())

    private var context: Context? = null
    private var playerSource: (() -> Player?)? = null
    private var alerts: IslandAlerts? = null

    private var compact: Panel? = null
    private var expanded: Panel? = null
    private var notice: Panel? = null

    private var song by mutableStateOf<Song?>(null)
    private var playing by mutableStateOf(false)
    private var loading by mutableStateOf(false)
    private var durationMs by mutableLongStateOf(0L)
    private var open by mutableStateOf(false)
    private var alert by mutableStateOf<IslandAlert?>(null)
    private var alertOpen by mutableStateOf(false)
    private val position = PlaybackPosition()

    /** The song the island was swiped away for. */
    private var dismissedId: String? = null

    /** True while the app's own full player is on screen, which the island would cover. */
    private var playerOpen = false

    fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Some phones refuse the per-app page; the full list still works.
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun setPlayerOpen(open: Boolean) {
        playerOpen = open
        handler.post { refresh() }
    }

    /** True while music is playing and the island is floating for it. */
    fun isFloating(): Boolean = compact != null && playing

    fun attach(context: Context, player: () -> Player?) {
        val app = context.applicationContext
        this.context = app
        playerSource = player
        alerts?.stop()
        alerts = IslandAlerts(app, handler, ::announce).also { it.start() }
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    fun detach() {
        handler.removeCallbacks(tick)
        alerts?.stop()
        alerts = null
        removeNotice()
        removeIsland()
        playerSource = null
        context = null
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, if (compact != null) 500L else 1_000L)
        }
    }

    private fun refresh() {
        val context = context ?: return
        val player = playerSource?.invoke()
        val current = player?.currentMediaItem?.toSong()
        if (current == null || playerOpen || current.videoId == dismissedId ||
            !AppSettings.dynamicIsland.value || !canDraw(context)
        ) {
            removeIsland()
            return
        }
        song = current
        playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        loading = player.playbackState == Player.STATE_BUFFERING && player.playWhenReady
        durationMs = player.duration.coerceAtLeast(0L)
        position.report(player.currentPosition.coerceAtLeast(0L))
        showCompact(context)
    }

    private fun showCompact(context: Context) {
        if (compact != null) return
        val place = place(context)
        compact = addWindow(
            context = context,
            width = place.px(ISLAND_COMPACT_WIDTH.value + 8f),
            // Reaches a little past the status bar: taps inside the status bar
            // go to the system, so this strip is what can be tapped.
            height = maxOf(place.statusBar, place.top + place.px(ISLAND_COMPACT_HEIGHT.value)) + place.px(14f),
        ) {
            val current = song ?: return@addWindow
            FloatingCompact(
                song = current,
                animate = playing && !AppSettings.reduceAnimation.value,
                top = place.topDp,
                onOpen = ::openIsland,
                onNext = { control { it.seekToNextMediaItem() } },
                onPrevious = { control { it.seekToPrevious() } },
                onHide = {
                    dismissedId = current.videoId
                    removeIsland()
                },
            )
        }
        if (notice != null) compact?.setVisible(false)
    }

    private fun openIsland() {
        val context = context ?: return
        open = true
        if (expanded != null) return
        val place = place(context)
        val cameraRoom = ((place.statusBar - place.top) / place.density).coerceAtLeast(0f).dp
        val height = ISLAND_EXPANDED_HEIGHT + cameraRoom
        val screen = context.resources.displayMetrics.widthPixels / place.density
        val width = minOf(ISLAND_EXPANDED_WIDTH.value, screen - 20f).dp
        expanded = addWindow(
            context = context,
            // A little spare on each side for the spring to overshoot into.
            width = place.px(width.value + 12f),
            height = place.top + place.px(height.value + 14f),
            onOutside = { open = false },
        ) {
            val current = song ?: return@addWindow
            FloatingExpanded(
                open = open,
                song = current,
                isPlaying = playing,
                isLoading = loading,
                position = position,
                durationMs = durationMs,
                reduceAnimation = AppSettings.reduceAnimation.value,
                top = place.topDp,
                cameraRoom = cameraRoom,
                width = width,
                height = height,
                onShown = { compact?.setVisible(false) },
                onClose = { open = false },
                onClosed = ::closed,
                onPlayPause = ::playPause,
                onNext = { control { it.seekToNextMediaItem() } },
                onPrevious = { control { it.seekToPrevious() } },
                onSeekFraction = { fraction ->
                    control {
                        if (it.duration > 0) {
                            it.seekTo((fraction * it.duration).toLong().coerceIn(0L, (it.duration - 1_000L).coerceAtLeast(0L)))
                        }
                    }
                },
            )
        }
    }

    private fun closed() {
        if (notice == null) compact?.setVisible(true)
        // The pill is back on screen before the window over it goes.
        handler.postDelayed({
            if (!open) {
                expanded?.remove()
                expanded = null
            }
        }, 48L)
    }

    private fun removeIsland() {
        open = false
        expanded?.remove()
        expanded = null
        compact?.remove()
        compact = null
    }

    private fun announce(next: IslandAlert) {
        val context = context ?: return
        if (!AppSettings.dynamicIsland.value || !canDraw(context) || expanded != null) return
        handler.removeCallbacks(endAlert)
        handler.removeCallbacks(dropAlert)
        alert = next
        alertOpen = true
        if (notice == null) {
            val place = place(context)
            notice = addWindow(
                context = context,
                width = place.px(ALERT_WIDTH.value + 12f),
                height = place.top + place.px(ISLAND_COMPACT_HEIGHT.value + 2f),
            ) {
                val current = alert ?: return@addWindow
                FloatingAlert(
                    alert = current,
                    open = alertOpen,
                    top = place.topDp,
                    reduceAnimation = AppSettings.reduceAnimation.value,
                )
            }
            handler.postDelayed({ if (notice != null) compact?.setVisible(false) }, 48L)
        }
        handler.postDelayed(endAlert, 2_600L)
    }

    private val dropAlert = Runnable { removeNotice() }

    private val endAlert = Runnable {
        alertOpen = false
        handler.postDelayed(dropAlert, 450L)
    }

    private fun removeNotice() {
        handler.removeCallbacks(endAlert)
        handler.removeCallbacks(dropAlert)
        if (expanded == null) compact?.setVisible(true)
        notice?.remove()
        notice = null
    }

    /** Where the pill goes: level with the camera. All in pixels but [topDp]. */
    private class Place(val density: Float, val statusBar: Int, val top: Int) {
        val topDp: Dp = (top / density).dp
        fun px(dp: Float): Int = (dp * density).toInt()
    }

    private fun place(context: Context): Place {
        val density = context.resources.displayMetrics.density
        val statusBar = statusBarHeight(context)
        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)?.cutout?.boundingRectTop
                ?.takeUnless { it.isEmpty }
        } else {
            null
        }
        val centre = cutout?.centerY() ?: (statusBar / 2)
        val top = (centre - ISLAND_COMPACT_HEIGHT.value * density / 2).toInt()
        return Place(density, statusBar, top.coerceAtLeast((2 * density).toInt()))
    }

    /** One overlay window and what an activity would have given its content. */
    private class Panel(
        private val windows: WindowManager,
        private val root: OverlayRoot,
        private val content: ComposeView,
        private val owner: OverlayOwner,
    ) {
        fun setVisible(visible: Boolean) {
            content.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        }

        fun remove() {
            owner.moveTo(Lifecycle.State.DESTROYED)
            runCatching { windows.removeViewImmediate(root) }
            content.disposeComposition()
        }
    }

    private fun addWindow(
        context: Context,
        width: Int,
        height: Int,
        onOutside: () -> Unit = {},
        body: @Composable () -> Unit,
    ): Panel? {
        val windows = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
        val owner = OverlayOwner()
        val root = OverlayRoot(context, onOutside)
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeViewModelStoreOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)

        val content = ComposeView(context)
        // A window of its own cannot read other apps' pixels, so there is
        // nothing for Liquid Glass to sample here: these are plain black.
        content.setContent { PikaMusicTheme(darkTheme = true) { body() } }
        root.addView(content, FrameLayout.LayoutParams(width, height))

        val layout = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            BASE_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // The system's own window animation would slide or fade each swap.
            windowAnimations = 0
            // Without these the system keeps the window below the status bar
            // and away from the camera.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        return runCatching { windows.addView(root, layout) }.fold(
            onSuccess = {
                owner.moveTo(Lifecycle.State.RESUMED)
                Panel(windows, root, content, owner)
            },
            onFailure = { null },
        )
    }

    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun statusBarHeight(context: Context): Int {
        val resources = context.resources
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).toInt()
    }

    private fun playPause() {
        val player = playerSource?.invoke() ?: return
        val party = ListenTogether.state.value
        if (party.controlsLocked && !party.playback.isPlaying && !player.isPlaying) return
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
        handler.post { refresh() }
    }

    /** Skips and seeks, which a party's host can take away. */
    private fun control(action: (Player) -> Unit) {
        if (ListenTogether.state.value.controlsLocked) return
        val player = playerSource?.invoke() ?: return
        action(player)
        handler.post { refresh() }
    }

    private const val BASE_FLAGS =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

    /** Reports touches outside the window, so an expanded island can shrink. */
    @SuppressLint("ViewConstructor")
    private class OverlayRoot(context: Context, private val onOutside: () -> Unit) : FrameLayout(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutside()
                return true
            }
            return super.dispatchTouchEvent(event)
        }
    }

    /** What an activity would give Compose, for a window that has no activity. */
    private class OverlayOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
            if (state == Lifecycle.State.DESTROYED) viewModelStore.clear()
        }
    }
}
