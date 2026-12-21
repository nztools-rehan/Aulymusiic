package com.auralis.music.service

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import com.auralis.music.data.service.AuralisAudioPlayer
import com.auralis.music.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Optional edge-snapping mini player. Android 9+ requires the user to grant overlay permission.
 * The overlay deliberately snaps only to top corners or the left/right edges, never the lower
 * half or centre of the display.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class DynamicIslandService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var player: AuralisAudioPlayer
    private var island: LinearLayout? = null
    private var titleView: TextView? = null
    private var subtitleView: TextView? = null
    private var playView: TextView? = null
    private var vinylView: View? = null
    private var cassetteReelView: CassetteReelView? = null
    private var params: WindowManager.LayoutParams? = null
    private var lastTrack: Track? = null
    private var isPlaying = false
    private var lyricLines: List<com.auralis.music.domain.model.LyricLine> = emptyList()
        private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var dragged = false

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        player = AuralisAudioPlayer.getInstance(applicationContext)
        createIsland()
        scope.launch {
            player.currentTrack.collectLatest { track ->
                lastTrack = track
                titleView?.text = track?.title ?: "AulyMusic"
                subtitleView?.text = track?.artist.orEmpty()
                lyricLines = emptyList()
                if (track != null && showLyricsPreview()) {
                    scope.launch {
                        val result = runCatching {
                            com.auralis.music.data.network.LyricsClient().getLyrics(track.title, track.artist, track.duration.takeIf { it > 0 })
                        }.getOrNull()
                        if (lastTrack?.id == track.id) {
                            lyricLines = result?.lines.orEmpty()
                            updateSubtitle(0L)
                        }
                    }
                }
                if (track == null) stopSelf()
            }
        }
        scope.launch {
            player.isPlaying.collectLatest { playing ->
                isPlaying = playing
                playView?.text = if (playing) "Ⅱ" else "▶"
                vinylView?.alpha = if (playing) 1f else .72f
                cassetteReelView?.setPlaying(playing)
            }
        }
        scope.launch {
            player.playbackPositionMs.collectLatest { position -> updateSubtitle(position) }
        }
    }

    private fun pref() = getSharedPreferences("auly_dynamic_island", Context.MODE_PRIVATE)
    private fun showLyricsPreview() = pref().getBoolean("show_lyrics", false)
    private fun updateSubtitle(positionMs: Long) {
        val lyric = if (showLyricsPreview()) lyricLines.lastOrNull { it.time <= positionMs }?.text else null
        subtitleView?.text = lyric?.takeIf { it.isNotBlank() } ?: lastTrack?.artist.orEmpty()
    }
    private fun createIsland() {
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val style = pref().getString("shape", "pill") ?: "pill"
        val radius = when (style) { "card" -> dp(18).toFloat(); "cassette" -> dp(12).toFloat(); else -> dp(40).toFloat() }
        val savedPosition = pref().getString("position", "top") ?: "top"
        val vertical = savedPosition == "left" || savedPosition == "right"
        val root = LinearLayout(this).apply {
            orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(9), dp(12), dp(9))
            setBackgroundColor(Color.TRANSPARENT)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(12, 17, 24))
                cornerRadius = radius
                setStroke(dp(1), Color.argb(70, 255, 255, 255))
            }
            elevation = dp(8).toFloat()
        }
        val vinyl: View = if (style == "cassette") {
            CassetteReelView(this).also { cassetteReelView = it }
        } else {
            TextView(this).apply {
                text = "◉"
                textSize = 22f
                setTextColor(Color.rgb(69, 221, 202))
                typeface = Typeface.DEFAULT_BOLD
            }
        }
        vinylView = vinyl
        root.addView(vinyl, LinearLayout.LayoutParams(dp(38), dp(32)))
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(7), 0, dp(8), 0) }
        val title = TextView(this).apply {
            text = lastTrack?.title ?: "AulyMusic"
            textSize = 12f
            maxLines = 1
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        val subtitle = TextView(this).apply {
            text = lastTrack?.artist.orEmpty()
            textSize = 10f
            maxLines = 1
            setTextColor(Color.LTGRAY)
        }
        titleView = title
        subtitleView = subtitle
        labels.addView(title)
        labels.addView(subtitle)
        labels.visibility = if (vertical) View.GONE else View.VISIBLE
        root.addView(labels, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val play = TextView(this).apply {
            text = if (isPlaying) "Ⅱ" else "▶"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener { player.togglePlayPause() }
        }
        playView = play
        root.addView(play, LinearLayout.LayoutParams(dp(38), dp(38)))
        val next = TextView(this).apply {
            text = "»"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setOnClickListener { player.next() }
        }
        root.addView(next, LinearLayout.LayoutParams(dp(30), dp(38)))
        root.setOnTouchListener(::handleDrag)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val p = WindowManager.LayoutParams(
            if (vertical) dp(62) else dp(270), if (vertical) dp(166) else dp(58), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val display = resources.displayMetrics
            val maxX = (display.widthPixels - width).coerceAtLeast(0)
            val maxY = (display.heightPixels - height - dp(24)).coerceAtLeast(0)
            when (savedPosition) {
                "bottom" -> { x = (display.widthPixels - width) / 2; y = maxY }
                "left" -> { x = 0; y = (display.heightPixels - height) / 2 }
                "right" -> { x = maxX; y = (display.heightPixels - height) / 2 }
                else -> { x = (display.widthPixels - width) / 2; y = statusBarHeight() }
            }
        }
        params = p
        island = root
        runCatching { windowManager.addView(root, p) }.onFailure { stopSelf() }
    }

    private fun handleDrag(view: View, event: MotionEvent): Boolean {
        val p = params ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX; downY = event.rawY
                startX = p.x; startY = p.y; dragged = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - downX).toInt()
                val dy = (event.rawY - downY).toInt()
                if (abs(dx) + abs(dy) > 8) dragged = true
                if (dragged) {
                    p.x = (startX + dx).coerceAtLeast(0)
                    p.y = (startY + dy).coerceAtLeast(statusBarHeight())
                    runCatching { windowManager.updateViewLayout(view, p) }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (dragged) {
                    snapToAllowedEdge(view, p)
                } else {
                    val density = resources.displayMetrics.density
                    when {
                        event.x >= view.width - 34 * density -> player.next()
                        event.x >= view.width - 82 * density -> player.togglePlayPause()
                        else -> {
                            val launch = packageManager.getLaunchIntentForPackage(packageName)
                            launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            if (launch != null) startActivity(launch)
                        }
                    }
                }
                return true
            }
        }
        return false
    }

    private fun snapToAllowedEdge(view: View, p: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val density = dm.density
        val horizontalWidth = (270 * density).toInt()
        val horizontalHeight = (58 * density).toInt()
        val verticalWidth = (62 * density).toInt()
        val verticalHeight = (166 * density).toInt()
        val topY = statusBarHeight()
        val bottomY = (dm.heightPixels - horizontalHeight - 24 * density).toInt().coerceAtLeast(topY)
        val sideY = ((dm.heightPixels - verticalHeight) / 2).coerceAtLeast(topY)
        val anchors = listOf(
            Triple("top", (dm.widthPixels - horizontalWidth) / 2, topY),
            Triple("bottom", (dm.widthPixels - horizontalWidth) / 2, bottomY),
            Triple("left", 0, sideY),
            Triple("right", dm.widthPixels - verticalWidth, sideY)
        )
        val currentCenterX = p.x + view.width / 2f
        val currentCenterY = p.y + view.height / 2f
        val chosen = anchors.minByOrNull { anchor ->
            val side = anchor.first == "left" || anchor.first == "right"
            val targetWidth = if (side) verticalWidth else horizontalWidth
            val targetHeight = if (side) verticalHeight else horizontalHeight
            val dx = currentCenterX - (anchor.second + targetWidth / 2f)
            val dy = currentCenterY - (anchor.third + targetHeight / 2f)
            dx * dx + dy * dy
        } ?: anchors.first()
        val vertical = chosen.first == "left" || chosen.first == "right"
        island?.apply {
            orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            getChildAt(1)?.visibility = if (vertical) View.GONE else View.VISIBLE
        }
        p.width = if (vertical) verticalWidth else horizontalWidth
        p.height = if (vertical) verticalHeight else horizontalHeight
        p.x = chosen.second.coerceAtLeast(0)
        p.y = chosen.third.coerceAtLeast(topY)
        pref().edit().putString("position", chosen.first).putInt("x", p.x).putInt("y", p.y).apply()
        runCatching { windowManager.updateViewLayout(view, p) }
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).toInt()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        val channelId = "auly_dynamic_island"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Dynamic Island", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Keeps the AulyMusic floating player available outside the app."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(com.auralis.music.R.drawable.ic_notification_auralis)
            .setContentTitle("AulyMusic Dynamic Island")
            .setContentText("Floating music controls are active")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        startForeground(1002, notification)
        return START_STICKY
    }

    override fun onDestroy() {
        island?.let { runCatching { windowManager.removeView(it) } }
        island = null
        cassetteReelView?.setPlaying(false)
        cassetteReelView = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}


/** A tiny cassette illustration with two independently drawn spinning reels. */
private class CassetteReelView(context: Context) : View(context) {
    private val shell = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(35, 43, 58) }
    private val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(82, 96, 118) }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(14, 20, 32) }
    private val reel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(205, 222, 232) }
    private val hub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(36, 194, 190) }
    private val tape = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 28, 42); strokeWidth = 2.2f; style = Paint.Style.STROKE }
    private var angle = 0f
    private var animator: ValueAnimator? = null

    fun setPlaying(playing: Boolean) {
        if (playing) {
            if (animator == null) {
                animator = ValueAnimator.ofFloat(0f, 360f).apply {
                    duration = 1900L
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = LinearInterpolator()
                    addUpdateListener {
                        angle = it.animatedValue as Float
                        invalidate()
                    }
                }
            }
            if (animator?.isStarted != true) animator?.start() else animator?.resume()
        } else animator?.pause()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val outer = RectF(w * .035f, h * .07f, w * .965f, h * .93f)
        canvas.drawRoundRect(outer, h * .16f, h * .16f, shell)
        val inner = RectF(w * .09f, h * .14f, w * .91f, h * .86f)
        canvas.drawRoundRect(inner, h * .11f, h * .11f, face)
        canvas.drawRoundRect(w * .22f, h * .22f, w * .78f, h * .39f, h * .045f, h * .045f, label)
        canvas.drawCircle(w * .50f, h * .30f, h * .025f, hub)
        val cy = h * .61f
        val radius = h * .19f
        val centers = listOf(w * .32f, w * .68f)
        centers.forEach { cx ->
            canvas.drawCircle(cx, cy, radius * 1.18f, label)
            canvas.drawCircle(cx, cy, radius, reel)
            canvas.drawCircle(cx, cy, radius * .29f, hub)
            canvas.save()
            canvas.rotate(angle, cx, cy)
            val spoke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(48, 65, 82)
                strokeWidth = h * .035f
                strokeCap = Paint.Cap.ROUND
            }
            repeat(3) { index ->
                val a = Math.toRadians((index * 120.0))
                val x1 = cx + kotlin.math.cos(a).toFloat() * radius * .34f
                val y1 = cy + kotlin.math.sin(a).toFloat() * radius * .34f
                val x2 = cx + kotlin.math.cos(a).toFloat() * radius * .78f
                val y2 = cy + kotlin.math.sin(a).toFloat() * radius * .78f
                canvas.drawLine(x1, y1, x2, y2, spoke)
            }
            canvas.restore()
        }
        canvas.drawLine(w * .32f, cy, w * .68f, cy, tape)
        canvas.drawRoundRect(w * .40f, h * .78f, w * .60f, h * .84f, h * .025f, h * .025f, label)
    }
}
