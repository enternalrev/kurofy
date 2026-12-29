package com.music.pikamusic.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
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
import com.music.pikamusic.ui.components.DynamicIsland
import com.music.pikamusic.ui.components.ISLAND_COMPACT_WIDTH
import com.music.pikamusic.ui.components.ISLAND_EXPANDED_HEIGHT
import com.music.pikamusic.ui.components.ISLAND_EXPANDED_WIDTH
import com.music.pikamusic.ui.components.IslandWindow
import com.music.pikamusic.ui.components.LocalLiquidGlassEnabled
import com.music.pikamusic.ui.theme.PikaMusicTheme

/**
 * The Dynamic Island in its own window over other apps, around the camera.
 *
 * Owned by the playback service rather than the activity, so it stays when the
 * app is closed. It reads the player directly twice a second, which also covers
 * the crossfade swapping one player for another underneath the session.
 */
object FloatingIsland {

    private val handler = Handler(Looper.getMainLooper())

    private var context: Context? = null
    private var playerSource: (() -> Player?)? = null
    private var root: OverlayRoot? = null
    private var owner: OverlayOwner? = null
    private var params: WindowManager.LayoutParams? = null

    private var song by mutableStateOf<Song?>(null)
    private var playing by mutableStateOf(false)
    private var loading by mutableStateOf(false)
    private var durationMs by mutableLongStateOf(0L)
    private var collapseSignal by mutableIntStateOf(0)
    private val position = PlaybackPosition()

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
    fun isFloating(): Boolean = root != null && playing

    fun attach(context: Context, player: () -> Player?) {
        this.context = context.applicationContext
        playerSource = player
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    fun detach() {
        handler.removeCallbacks(tick)
        remove()
        playerSource = null
        context = null
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, if (root != null) 500L else 1_000L)
        }
    }

    private fun refresh() {
        val context = context ?: return
        val player = playerSource?.invoke()
        val current = player?.currentMediaItem?.toSong()
        if (current == null || playerOpen || !AppSettings.dynamicIsland.value || !canDraw(context)) {
            remove()
            return
        }
        song = current
        playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        loading = player.playbackState == Player.STATE_BUFFERING && player.playWhenReady
        durationMs = player.duration.coerceAtLeast(0L)
        position.report(player.currentPosition.coerceAtLeast(0L))
        show(context)
    }

    private fun show(context: Context) {
        if (root != null) return
        val windows = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val statusBarPx = statusBarHeight(context)

        val newOwner = OverlayOwner()
        val newRoot = OverlayRoot(context) { collapseSignal++ }
        newRoot.setViewTreeLifecycleOwner(newOwner)
        newRoot.setViewTreeViewModelStoreOwner(newOwner)
        newRoot.setViewTreeSavedStateRegistryOwner(newOwner)

        val content = ComposeView(context)
        content.setContent {
            val topInset = with(LocalDensity.current) { statusBarPx.toDp() }
            PikaMusicTheme(darkTheme = true) {
                // A window of its own cannot read other apps' pixels, so there
                // is nothing for Liquid Glass to sample here.
                CompositionLocalProvider(LocalLiquidGlassEnabled provides false) {
                    DynamicIsland(
                        song = song,
                        isPlaying = playing,
                        isLoading = loading,
                        position = position,
                        durationMs = durationMs,
                        hidden = false,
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
                        floating = true,
                        topInset = topInset,
                        collapseSignal = collapseSignal,
                        onWindow = ::resize,
                    )
                }
            }
        }
        newRoot.addView(content)

        val layout = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            BASE_FLAGS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // Without these the system keeps the window below the status bar
            // and away from the camera.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        params = layout
        sizeFor(context, layout, IslandWindow.Compact)

        runCatching { windows.addView(newRoot, layout) }
            .onSuccess {
                root = newRoot
                owner = newOwner
                newOwner.moveTo(Lifecycle.State.RESUMED)
            }
    }

    private fun remove() {
        val view = root ?: return
        val context = view.context
        owner?.moveTo(Lifecycle.State.DESTROYED)
        runCatching {
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeViewImmediate(view)
        }
        (view.getChildAt(0) as? ComposeView)?.disposeComposition()
        root = null
        owner = null
        params = null
    }

    /**
     * The window is sized to what is drawn, because every pixel of it takes
     * touches away from the app underneath.
     */
    private fun resize(state: IslandWindow) {
        val view = root ?: return
        val layout = params ?: return
        sizeFor(view.context, layout, state)
        runCatching {
            (view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(view, layout)
        }
    }

    private fun sizeFor(context: Context, layout: WindowManager.LayoutParams, state: IslandWindow) {
        val metrics = context.resources.displayMetrics
        fun px(dp: Float) = (dp * metrics.density).toInt()
        val statusBar = statusBarHeight(context)
        layout.flags = BASE_FLAGS
        when (state) {
            IslandWindow.Compact -> {
                layout.width = px(ISLAND_COMPACT_WIDTH.value + 8f)
                // Reaches a little past the status bar: taps inside the status
                // bar go to the system, so this strip is what can be tapped.
                layout.height = maxOf(px(36f), statusBar + px(14f))
            }
            IslandWindow.Expanded -> {
                layout.width = minOf(metrics.widthPixels, px(ISLAND_EXPANDED_WIDTH.value + 16f))
                layout.height = statusBar + px(ISLAND_EXPANDED_HEIGHT.value + 24f)
            }
            IslandWindow.Hidden -> {
                layout.width = 1
                layout.height = 1
                layout.flags = BASE_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
        }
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
