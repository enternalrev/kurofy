package com.music.pikamusic.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.music.pikamusic.R
import com.music.pikamusic.data.model.Song
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.playback.PlaybackPosition
import com.music.pikamusic.ui.components.backdrop.backdrops.emptyBackdrop
import com.music.pikamusic.ui.theme.NothingTokens
import com.music.pikamusic.ui.theme.PikaMusicTheme
import com.music.pikamusic.widget.MediaWidgetActions
import com.music.pikamusic.widget.MediaWidgetSnapshot

/**
 * System-level floating host (`SYSTEM_ALERT_WINDOW`) that renders the exact
 * [DynamicIsland] composable from `feature/dynamic-island` directly over the
 * camera cutout when the app is backgrounded or closed.
 */
object FloatingDynamicIsland {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    @Volatile
    private var appInForeground = false

    private var overlaySong by mutableStateOf<Song?>(null)
    private var overlayPlaying by mutableStateOf(false)
    private var overlayDurationMs by mutableLongStateOf(0L)
    private val overlayPosition = PlaybackPosition()

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    internal fun setAppForeground(context: Context, foreground: Boolean) {
        appInForeground = foreground
        val app = context.applicationContext
        mainHandler.post {
            if (foreground) {
                hideInternal()
            } else {
                syncInternal(app, MediaWidgetSnapshot.load(app))
            }
        }
    }

    internal fun sync(context: Context, snapshot: MediaWidgetSnapshot) {
        val app = context.applicationContext
        mainHandler.post {
            syncInternal(app, snapshot)
        }
    }

    private fun syncInternal(context: Context, snapshot: MediaWidgetSnapshot) {
        if (
            appInForeground ||
            !AppSettings.dynamicIsland.value ||
            !canDrawOverlays(context) ||
            snapshot == MediaWidgetSnapshot.EMPTY ||
            snapshot.title.isBlank()
        ) {
            hideInternal()
            return
        }
        overlaySong = Song(
            videoId = snapshot.mediaId?.ifBlank { snapshot.title } ?: snapshot.title,
            title = snapshot.title,
            artist = snapshot.artist,
            thumbnailUrl = snapshot.artworkUrl,
        )
        overlayPlaying = snapshot.isPlaying
        ensureWindow(context)
    }

    fun hide(context: Context? = null) {
        mainHandler.post { hideInternal() }
    }

    private fun hideInternal() {
        val view = composeView ?: return
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        runCatching { windowManager?.removeViewImmediate(view) }
        composeView = null
        lifecycleOwner = null
    }

    private fun ensureWindow(context: Context) {
        if (composeView != null) return
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val owner = OverlayLifecycleOwner()
        owner.performRestore()
        owner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        lifecycleOwner = owner

        val cv = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                PikaMusicTheme(darkTheme = true) {
                    CompositionLocalProvider(
                        LocalLiquidGlassEnabled provides false,
                        LocalAppBackdrop provides emptyBackdrop(),
                    ) {
                        DynamicIsland(
                            song = overlaySong,
                            isPlaying = overlayPlaying,
                            isLoading = false,
                            position = overlayPosition,
                            durationMs = overlayDurationMs,
                            hidden = false,
                            onPlayPause = { sendTransport(context, MediaWidgetActions.ACTION_TOGGLE) },
                            onNext = { sendTransport(context, MediaWidgetActions.ACTION_NEXT) },
                            onPrevious = { sendTransport(context, MediaWidgetActions.ACTION_PREVIOUS) },
                            onSeekFraction = {},
                            inOverlay = true,
                        )
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            wm.addView(cv, params)
            composeView = cv
        }.onFailure {
            owner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            lifecycleOwner = null
        }
    }

    private fun sendTransport(context: Context, action: String) {
        val intent = Intent(context, MediaWidgetActions::class.java).setAction(action)
        context.sendBroadcast(intent)
    }

    private class OverlayLifecycleOwner :
        SavedStateRegistryOwner,
        ViewModelStoreOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun performRestore() {
            savedStateController.performRestore(null)
        }

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }
    }
}

@Composable
fun DynamicIslandOverlayPermissionDialog(
    onGrant: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "DYNAMIC ISLAND",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(NothingTokens.Red),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Allow Floating Island",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Enable \"Display over other apps\" so Kurofy's Dynamic Island can float on your camera cutout and stay active even when you close the app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onGrant,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NothingTokens.Red,
                        contentColor = androidx.compose.ui.graphics.Color.White,
                    ),
                ) {
                    Text("ALLOW FLOATING", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                ) {
                    Text("NOT NOW", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
