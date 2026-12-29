package com.music.pikamusic.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.res.ResourcesCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.pikamusic.MainActivity
import com.music.pikamusic.R
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.ui.theme.NothingTokens
import com.music.pikamusic.widget.MediaWidgetActions
import com.music.pikamusic.widget.MediaWidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Crash-free native `WindowManager` overlay (`SYSTEM_ALERT_WINDOW`) that mirrors
 * [DynamicIsland] over the top camera cutout when the app is backgrounded or closed.
 */
object FloatingDynamicIsland {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var compactRow: LinearLayout? = null
    private var expandedCard: LinearLayout? = null

    private var compactArt: ImageView? = null
    private var compactEq: DotEqualizerView? = null

    private var expandedArt: ImageView? = null
    private var expandedTitle: TextView? = null
    private var expandedArtist: TextView? = null
    private var expandedPlayPause: ImageView? = null

    @Volatile
    private var appInForeground = false
    private var isExpanded = false
    private var currentSnapshot: MediaWidgetSnapshot = MediaWidgetSnapshot.EMPTY
    private var lastArtUrl: String? = null
    private var lastArtBitmap: Bitmap? = null
    private var artJob: Job? = null

    private val collapseRunnable = Runnable {
        if (isExpanded) {
            isExpanded = false
            applyExpandedState()
        }
    }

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
        val app = context.applicationContext
        currentSnapshot = snapshot
        if (
            appInForeground ||
            !AppSettings.dynamicIsland.value ||
            !canDrawOverlays(app) ||
            snapshot == MediaWidgetSnapshot.EMPTY ||
            snapshot.title.isBlank()
        ) {
            hideInternal()
            return
        }
        ensureView(app)
        bindSnapshot(app, snapshot)
    }

    fun hide(context: Context? = null) {
        mainHandler.post { hideInternal() }
    }

    private fun hideInternal() {
        mainHandler.removeCallbacks(collapseRunnable)
        artJob?.cancel()
        compactEq?.setAnimating(false)
        val view = rootView ?: return
        runCatching { windowManager?.removeViewImmediate(view) }
        rootView = null
        compactRow = null
        expandedCard = null
        compactArt = null
        compactEq = null
        expandedArt = null
        expandedTitle = null
        expandedArtist = null
        expandedPlayPause = null
        isExpanded = false
    }

    private fun ensureView(context: Context) {
        if (rootView != null) return
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val dotoFace = runCatching { ResourcesCompat.getFont(context, R.font.doto_variable) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val monoFace = runCatching { ResourcesCompat.getFont(context, R.font.space_mono_regular) }.getOrNull() ?: Typeface.MONOSPACE

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 22f).toFloat()
                setColor(Color.BLACK)
                setStroke(dp(context, 1f), 0x24FFFFFF)
            }
            elevation = dp(context, 12f).toFloat()
        }

        // --- Compact Camera-Cutout Pill (168dp x 36dp matching DynamicIsland.kt) ---
        val compact = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 8f), dp(context, 6f), dp(context, 8f), dp(context, 6f))
            var downX = 0f
            var downY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        val swipePx = dp(context, 36f).toFloat()
                        if (abs(dx) > swipePx && abs(dx) > abs(dy)) {
                            sendTransport(
                                context,
                                if (dx < 0) MediaWidgetActions.ACTION_NEXT else MediaWidgetActions.ACTION_PREVIOUS,
                            )
                        } else if (dy < -swipePx) {
                            hideInternal()
                        } else {
                            isExpanded = true
                            applyExpandedState()
                            scheduleAutoCollapse()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val cArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF1A1A1E.toInt())
            }
            clipToOutline = true
            setImageResource(R.drawable.ic_logo)
        }
        compact.addView(cArt, LinearLayout.LayoutParams(dp(context, 24f), dp(context, 24f)))

        // Gap spanning across the center camera punch-hole
        compact.addView(View(context), LinearLayout.LayoutParams(0, dp(context, 1f), 1f))

        val eq = DotEqualizerView(context)
        compact.addView(eq, LinearLayout.LayoutParams(dp(context, 28f), dp(context, 18f)))
        container.addView(compact, LinearLayout.LayoutParams(dp(context, 168f), dp(context, 36f)))

        // --- Expanded Card ---
        val expanded = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16f), dp(context, 14f), dp(context, 16f), dp(context, 14f))
            visibility = View.GONE
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                val launch = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { context.startActivity(launch) }
                isExpanded = false
                applyExpandedState()
            }
        }

        val eArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 12f).toFloat()
                setColor(0xFF1A1A1E.toInt())
            }
            clipToOutline = true
            setImageResource(R.drawable.ic_logo)
        }
        headerRow.addView(eArt, LinearLayout.LayoutParams(dp(context, 48f), dp(context, 48f)))

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12f), 0, dp(context, 8f), 0)
        }
        val eTitle = TextView(context).apply {
            typeface = dotoFace
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val eArtist = TextView(context).apply {
            typeface = monoFace
            setTextColor(0xFFB3B3BC.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(eTitle)
        textCol.addView(eArtist)
        headerRow.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val collapseBtn = TextView(context).apply {
            typeface = monoFace
            text = "×"
            setTextColor(0xFF94949E.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(dp(context, 8f), dp(context, 4f), dp(context, 4f), dp(context, 4f))
            setOnClickListener {
                isExpanded = false
                applyExpandedState()
            }
        }
        headerRow.addView(collapseBtn)
        expanded.addView(headerRow, LinearLayout.LayoutParams(dp(context, 308f), LinearLayout.LayoutParams.WRAP_CONTENT))

        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(context, 12f), 0, 0)
        }

        val prevBtn = transportIcon(context, R.drawable.ic_widget_previous, highlight = false) {
            sendTransport(context, MediaWidgetActions.ACTION_PREVIOUS)
            scheduleAutoCollapse()
        }
        val playBtn = transportIcon(context, R.drawable.ic_widget_play, highlight = true) {
            sendTransport(context, MediaWidgetActions.ACTION_TOGGLE)
            scheduleAutoCollapse()
        }
        val nextBtn = transportIcon(context, R.drawable.ic_widget_next, highlight = false) {
            sendTransport(context, MediaWidgetActions.ACTION_NEXT)
            scheduleAutoCollapse()
        }

        controlsRow.addView(prevBtn, LinearLayout.LayoutParams(dp(context, 42f), dp(context, 42f)))
        controlsRow.addView(View(context), LinearLayout.LayoutParams(dp(context, 22f), 1))
        controlsRow.addView(playBtn, LinearLayout.LayoutParams(dp(context, 46f), dp(context, 46f)))
        controlsRow.addView(View(context), LinearLayout.LayoutParams(dp(context, 22f), 1))
        controlsRow.addView(nextBtn, LinearLayout.LayoutParams(dp(context, 42f), dp(context, 42f)))
        expanded.addView(controlsRow)

        container.addView(expanded)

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
            y = dp(context, 6f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            wm.addView(container, params)
            rootView = container
            compactRow = compact
            expandedCard = expanded
            compactArt = cArt
            compactEq = eq
            expandedArt = eArt
            expandedTitle = eTitle
            expandedArtist = eArtist
            expandedPlayPause = playBtn
        }
    }

    private fun bindSnapshot(context: Context, snapshot: MediaWidgetSnapshot) {
        expandedTitle?.text = snapshot.title
        expandedArtist?.text = snapshot.artist.ifBlank { "Kurofy" }
        expandedPlayPause?.setImageResource(
            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )
        compactEq?.setAnimating(snapshot.isPlaying)

        val url = snapshot.artworkUrl
        if (url != null && url == lastArtUrl && lastArtBitmap != null) {
            compactArt?.setImageBitmap(lastArtBitmap)
            expandedArt?.setImageBitmap(lastArtBitmap)
        } else if (!url.isNullOrBlank()) {
            artJob?.cancel()
            artJob = scope.launch {
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val bmp = (runCatching { SingletonImageLoader.get(context).execute(req) }.getOrNull() as? SuccessResult)
                    ?.image?.toBitmap()
                if (bmp != null) {
                    lastArtUrl = url
                    lastArtBitmap = bmp
                    mainHandler.post {
                        compactArt?.setImageBitmap(bmp)
                        expandedArt?.setImageBitmap(bmp)
                    }
                }
            }
        } else {
            compactArt?.setImageResource(R.drawable.ic_logo)
            expandedArt?.setImageResource(R.drawable.ic_logo)
        }
        applyExpandedState()
    }

    private fun applyExpandedState() {
        compactRow?.visibility = if (isExpanded) View.GONE else View.VISIBLE
        expandedCard?.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    private fun scheduleAutoCollapse() {
        mainHandler.removeCallbacks(collapseRunnable)
        if (isExpanded) {
            mainHandler.postDelayed(collapseRunnable, 5_000L)
        }
    }

    private fun sendTransport(context: Context, action: String) {
        val intent = Intent(context, MediaWidgetActions::class.java).setAction(action)
        context.sendBroadcast(intent)
    }

    private fun transportIcon(
        context: Context,
        drawableRes: Int,
        highlight: Boolean,
        onClick: () -> Unit,
    ): ImageView = ImageView(context).apply {
        setImageResource(drawableRes)
        setPadding(dp(context, 10f), dp(context, 10f), dp(context, 10f), dp(context, 10f))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (highlight) 0xFFD71921.toInt() else 0xFF1A1A1E.toInt())
        }
        setOnClickListener { onClick() }
    }

    private fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    private class DotEqualizerView(context: Context) : View(context) {
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFD71921.toInt()
        }
        private var phase = 0f
        private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
        }
        private var running = false

        fun setAnimating(animate: Boolean) {
            if (animate == running) return
            running = animate
            if (animate) animator.start() else {
                animator.cancel()
                phase = 0f
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val colStep = width / 5f
            val rowStep = height / 4f
            val r = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1.6f, resources.displayMetrics)
            for (c in 0 until 5) {
                val activeRows = if (running) {
                    val wave = (sin(phase * 2 * PI + c * 1.1) + 1.0) / 2.0
                    (1 + (wave * 3).toInt()).coerceIn(1, 4)
                } else {
                    1
                }
                val cx = colStep * (c + 0.5f)
                for (row in 0 until activeRows) {
                    val cy = height - rowStep * (row + 0.5f)
                    canvas.drawCircle(cx, cy, r, dotPaint)
                }
            }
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
