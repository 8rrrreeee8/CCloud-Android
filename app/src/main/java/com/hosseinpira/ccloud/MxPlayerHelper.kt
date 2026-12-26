package com.hosseinpira.ccloud

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * ژست‌ها و کنترل‌های اضافی پخش‌کننده به سبک MX Player:
 * - سوایپ عمودی سمت چپ: نور صفحه، سمت راست: صدای موسیقی
 * - سوایپ افقی: پیش‌نمایش جابه‌جایی زمان (۹۰ ثانیه در هر عرض صفحه) و اعمال هنگام رها کردن
 * - دابل‌تپ چپ/راست: ۱۰ ثانیه عقب/جلو (وسط: حالت تمام‌صفحهٔ قبلی پخش‌کننده)
 * - تک‌ضرب: نمایش/پنهان کردن کنترل‌ها (یا نمایش کوتاه دکمهٔ باز کردن قفل)
 * - نگه‌داشتن انگشت: سرعت 2x و با کشیدن به راست 3x / 4x؛ رها کردن: بازگشت به سرعت قبلی
 * - پینچ دو انگشتی: زوم ۱ تا ۳ برابر
 * - قفل صفحه، نسبت تصویر (Fit / Crop / Stretch)، سرعت پخش و اندازهٔ زیرنویس
 */
class MxPlayerHelper(
    private val activity: Activity,
    private val rootContainer: FrameLayout,
    private val textureView: TextureView,
    private val controlsContainer: View,
    private val subtitleView: TextView?,
    private val playerProvider: () -> ExoPlayer?,
    initialSpeed: Float = 1f,
    private val onToggleControls: (() -> Unit)? = null,
    private val onControlsVisibility: ((Boolean) -> Unit)? = null,
    private val onCenterDoubleTap: (() -> Unit)? = null,
    private val onDoubleTapSeek: ((Long) -> Unit)? = null,
    private val onSpeedChanged: ((Float) -> Unit)? = null,
    private val onSubtitleSizeChanged: ((Float) -> Unit)? = null,
    private val onAspectChanged: ((Int) -> Unit)? = null,
) {
    private val audioManager = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val goldColor = Color.parseColor("#D4AF37")
    private val density = activity.resources.displayMetrics.density

    private fun dp(value: Int) = (value * density).roundToInt()

    var isLocked = false
        private set

    // مرحله‌های نسبت تصویر: 0 = Fit، 1 = Crop/Fill، 2 = Stretch
    private val aspectModes = intArrayOf(0, 1, 2)
    private var aspectStep = 0
    private var zoomScale = 1f
    private val speeds = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    private val subtitleSizes = floatArrayOf(16f, 20f, 24f, 28f)

    private var speedIndex =
        speeds.indexOfFirst { abs(it - initialSpeed) < 0.001f }.let { index ->
            if (index >= 0) index else speeds.indexOfLast { it < initialSpeed }.coerceAtLeast(0)
        }
    private var restoreSpeed = initialSpeed
    private var subtitleSizeSp = subtitleView?.let(::spOf) ?: 20f

    // وضعیت‌های سرعت با نگه داشتن انگشت (Long Press 2x / 3x / 4x)
    private var isLongPressSpeedActive = false
    private var longPressStartX = 0f
    private var currentLongPressSpeed = 2.0f

    // Overlay HUD طلایی برای نمایش درصد نور، صدا، زمان، سرعت، زوم و حالت تصویر
    private val hudText =
        TextView(activity).apply {
            setTextColor(goldColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(dp(20), dp(11), dp(20), dp(11))
            gravity = Gravity.CENTER
            includeFontPadding = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            visibility = View.GONE
            background =
                GradientDrawable().apply {
                    setColor(Color.parseColor("#CC121212"))
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(2), goldColor)
                }
        }

    // دکمهٔ شناور دایره‌ای طلایی برای باز کردن قفل صفحه
    private val unlockButton =
        ImageButton(activity).apply {
            setImageResource(android.R.drawable.ic_lock_idle_lock)
            setColorFilter(goldColor)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(14), dp(14), dp(14), dp(14))
            contentDescription = "باز کردن قفل صفحه"
            visibility = View.GONE
            background =
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#CC121212"))
                    setStroke(dp(2), goldColor)
                }
            setOnClickListener { toggleLock() }
        }

    private val hideHudRunnable = Runnable { hudText.visibility = View.GONE }
    private val hideUnlockRunnable = Runnable {
        if (isLocked) unlockButton.visibility = View.GONE
    }

    // وضعیت‌های ژست لمسی
    private enum class GestureMode {
        NONE,
        BRIGHTNESS,
        VOLUME,
        SEEK,
    }

    private var currentMode = GestureMode.NONE
    private var startX = 0f
    private var startY = 0f
    private var startVolume = 0
    private var startBrightness = 0.5f
    private var startPosition = 0L
    private var targetSeekPosition = 0L
    private var multiTouch = false
    private var hadMultiTouch = false

    private val scaleDetector =
        ScaleGestureDetector(
            activity,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                    if (isLocked || isLongPressSpeedActive) return false
                    currentMode = GestureMode.NONE
                    return true
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    if (isLocked || isLongPressSpeedActive) return false
                    zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1.0f, 3.0f)
                    textureView.scaleX = zoomScale
                    textureView.scaleY = zoomScale
                    showHud("زوم: ${(zoomScale * 100).roundToInt()}%")
                    return true
                }
            },
        )

    private val gestureDetector =
        GestureDetector(
            activity,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent) = true

                override fun onLongPress(e: MotionEvent) {
                    if (isLocked || hadMultiTouch) return
                    val player = playerProvider() ?: return
                    isLongPressSpeedActive = true
                    longPressStartX = e.x
                    currentLongPressSpeed = 2.0f
                    player.setPlaybackSpeed(2.0f)
                    showHud("⏩ سرعت: 2.0x  (بکشید برای 3x / 4x)", autoHide = false)
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (isLocked || hadMultiTouch) return true
                    val width = rootContainer.width.toFloat()
                    when {
                        e.x < width * 0.32f -> doubleTapSeek(-10_000L, "⏪ ۱۰ ثانیه عقب")
                        e.x > width * 0.68f -> doubleTapSeek(10_000L, "۱۰ ثانیه جلو ⏩")
                        else -> onCenterDoubleTap?.invoke()
                    }
                    return true
                }

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (hadMultiTouch) return true
                    if (isLocked) {
                        revealUnlock()
                    } else if (onToggleControls != null) {
                        onToggleControls.invoke()
                    } else {
                        controlsContainer.visibility =
                            if (controlsContainer.visibility == View.VISIBLE) View.GONE
                            else View.VISIBLE
                    }
                    return true
                }
            },
        )

    init {
        rootContainer.addView(
            hudText,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        val unlockSize = dp(56)
        val unlockParams =
            FrameLayout.LayoutParams(unlockSize, unlockSize, Gravity.TOP or Gravity.START).apply {
                setMargins(dp(16), dp(16), dp(16), dp(16))
            }
        rootContainer.addView(unlockButton, unlockParams)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachTo(touchView: View) {
        touchView.setOnTouchListener { _, event ->
            val action = event.actionMasked
            if (action == MotionEvent.ACTION_DOWN) {
                hadMultiTouch = false
                multiTouch = false
            } else if (action == MotionEvent.ACTION_POINTER_DOWN || event.pointerCount > 1) {
                // لمس دو انگشتی: ژست تک‌انگشتی جاری (نور/صدا/جابه‌جایی زمان) لغو می‌شود.
                hadMultiTouch = true
                multiTouch = true
                if (isLongPressSpeedActive) endLongPressSpeed()
                currentMode = GestureMode.NONE
                startX = event.x
                startY = event.y
            }

            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)

            if (isLocked) return@setOnTouchListener true

            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    currentMode = GestureMode.NONE
                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    startBrightness =
                        activity.window.attributes.screenBrightness.let {
                            if (it < 0f) 0.5f else it
                        }
                    startPosition = playerProvider()?.currentPosition ?: 0L
                    targetSeekPosition = startPosition
                }

                MotionEvent.ACTION_MOVE -> {
                    if (multiTouch || event.pointerCount > 1 || scaleDetector.isInProgress) {
                        return@setOnTouchListener true
                    }

                    // مدیریت تغییر سرعت 2x / 3x / 4x هنگام نگه داشتن انگشت
                    if (isLongPressSpeedActive) {
                        val dx = event.x - longPressStartX
                        val newSpeed =
                            when {
                                dx > 260f -> 4.0f
                                dx > 120f -> 3.0f
                                else -> 2.0f
                            }
                        if (newSpeed != currentLongPressSpeed) {
                            currentLongPressSpeed = newSpeed
                            playerProvider()?.setPlaybackSpeed(newSpeed)
                            showHud("⏩ سرعت: ${newSpeed}x", autoHide = false)
                        }
                        return@setOnTouchListener true
                    }

                    val dx = event.x - startX
                    val dy = startY - event.y // بالا کشیدن = مثبت
                    val threshold = dp(12)

                    if (
                        currentMode == GestureMode.NONE &&
                            (abs(dx) > threshold || abs(dy) > threshold)
                    ) {
                        currentMode =
                            if (abs(dx) > abs(dy)) {
                                GestureMode.SEEK
                            } else if (startX < touchView.width / 2f) {
                                GestureMode.BRIGHTNESS
                            } else {
                                GestureMode.VOLUME
                            }
                    }

                    when (currentMode) {
                        GestureMode.BRIGHTNESS -> {
                            val delta = dy / (touchView.height * 0.7f)
                            val newB = (startBrightness + delta).coerceIn(0.02f, 1.0f)
                            val lp = activity.window.attributes
                            lp.screenBrightness = newB
                            activity.window.attributes = lp
                            showHud("☀️ نور: ${(newB * 100).toInt()}%")
                        }

                        GestureMode.VOLUME -> {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val delta = (dy / (touchView.height * 0.7f) * maxVol).toInt()
                            val newVol = (startVolume + delta).coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                            val percent = if (maxVol > 0) (newVol * 100 / maxVol) else 0
                            showHud("🔊 صدا: $percent%")
                        }

                        GestureMode.SEEK -> {
                            val player = playerProvider() ?: return@setOnTouchListener true
                            val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                            val seekDeltaMs =
                                if (touchView.width > 0)
                                    ((dx / touchView.width) * 90_000L).toLong()
                                else 0L
                            targetSeekPosition =
                                (startPosition + seekDeltaMs).coerceIn(0L, duration)
                            val sign = if (seekDeltaMs >= 0) "+" else "-"
                            val message =
                                "\u200E${formatTime(targetSeekPosition)}  " +
                                    "(${sign}${formatTime(abs(seekDeltaMs))})\u200E"
                            showHud(message)
                        }

                        GestureMode.NONE -> Unit
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isLongPressSpeedActive) {
                        endLongPressSpeed()
                        return@setOnTouchListener true
                    }
                    if (multiTouch) {
                        multiTouch = false
                        currentMode = GestureMode.NONE
                        return@setOnTouchListener true
                    }
                    if (currentMode == GestureMode.SEEK && action == MotionEvent.ACTION_UP) {
                        playerProvider()?.seekTo(targetSeekPosition)
                    }
                    currentMode = GestureMode.NONE
                }
            }
            true
        }
    }

    fun toggleLock() {
        isLocked = !isLocked
        if (isLongPressSpeedActive) endLongPressSpeed()
        currentMode = GestureMode.NONE
        handler.removeCallbacks(hideUnlockRunnable)
        if (isLocked) {
            setControlsVisible(false)
            unlockButton.visibility = View.VISIBLE
            handler.postDelayed(hideUnlockRunnable, 3000)
        } else {
            unlockButton.visibility = View.GONE
            setControlsVisible(true)
        }
        showHud(if (isLocked) "🔒 صفحه قفل شد" else "🔓 قفل باز شد")
    }

    fun cycleAspectRatio() {
        aspectStep = (aspectStep + 1) % aspectModes.size
        resetZoom()
        val step = aspectModes[aspectStep]
        if (onAspectChanged != null) {
            onAspectChanged.invoke(step)
        } else {
            applyAspectLayout(step)
        }
        showHud(
            when (step) {
                0 -> "نسبت تصویر: عادی (Fit)"
                1 -> "نسبت تصویر: تمام‌صفحه (Crop)"
                else -> "نسبت تصویر: کشیده (Stretch)"
            }
        )
    }

    /** هم‌گام‌سازی مرحلهٔ نسبت تصویر با حالت فعلی پخش‌کننده (۰ Fit، ۱ Crop، ۲ Stretch). */
    fun syncAspect(step: Int) {
        aspectStep =
            if (step in aspectModes.indices) step else aspectModes.lastIndex
    }

    fun cyclePlaybackSpeed() {
        speedIndex = (speedIndex + 1) % speeds.size
        val speed = speeds[speedIndex]
        restoreSpeed = speed
        playerProvider()?.setPlaybackSpeed(speed)
        onSpeedChanged?.invoke(speed)
        showHud("سرعت پخش: ${speed}x")
    }

    /** هم‌گام‌سازی سرعت پایه وقتی از منوی تنظیمات خود پخش‌کننده عوض می‌شود. */
    fun syncSpeed(value: Float) {
        restoreSpeed = value
        val exact = speeds.indexOfFirst { abs(it - value) < 0.001f }
        speedIndex =
            if (exact >= 0) exact else speeds.indexOfLast { it < value }.coerceAtLeast(0)
    }

    fun cycleSubtitleSize() {
        val current = subtitleView?.let(::spOf) ?: subtitleSizeSp
        subtitleSizeSp = subtitleSizes.firstOrNull { it > current + 0.5f } ?: subtitleSizes[0]
        subtitleView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp)
        onSubtitleSizeChanged?.invoke(subtitleSizeSp)
        showHud("سایز زیرنویس: ${subtitleSizeSp.toInt()}sp")
    }

    /** پاک کردن همهٔ callbackهای Handler هنگام بسته شدن پخش‌کننده. */
    fun release() {
        handler.removeCallbacksAndMessages(null)
    }

    private fun spOf(view: TextView): Float =
        view.textSize /
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                1f,
                view.resources.displayMetrics,
            )

    private fun setControlsVisible(visible: Boolean) {
        if (onControlsVisibility != null) onControlsVisibility.invoke(visible)
        else controlsContainer.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun revealUnlock() {
        unlockButton.visibility = View.VISIBLE
        handler.removeCallbacks(hideUnlockRunnable)
        handler.postDelayed(hideUnlockRunnable, 3000)
    }

    private fun endLongPressSpeed() {
        if (!isLongPressSpeedActive) return
        isLongPressSpeedActive = false
        playerProvider()?.setPlaybackSpeed(restoreSpeed)
        handler.removeCallbacks(hideHudRunnable)
        hudText.visibility = View.GONE
    }

    private fun doubleTapSeek(delta: Long, message: String) {
        if (onDoubleTapSeek != null) {
            onDoubleTapSeek.invoke(delta)
        } else {
            val player = playerProvider() ?: return
            val end = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            player.seekTo((player.currentPosition + delta).coerceIn(0L, end))
        }
        showHud(message)
    }

    private fun resetZoom() {
        zoomScale = 1f
        textureView.scaleX = 1f
        textureView.scaleY = 1f
    }

    // پیاده‌سازی جایگزین وقتی میزبان onAspectChanged را ندهد: چیدمان مستقیم روی TextureView
    private fun applyAspectLayout(step: Int) {
        val rootWidth = rootContainer.width.toFloat()
        val rootHeight = rootContainer.height.toFloat()
        if (rootWidth <= 0f || rootHeight <= 0f) return
        val size = playerProvider()?.videoSize
        val videoWidth = size?.width?.toFloat()?.takeIf { it > 0f } ?: 16f
        val videoHeight = size?.height?.toFloat()?.takeIf { it > 0f } ?: 9f
        val pixelRatio = size?.pixelWidthHeightRatio?.takeIf { it > 0f } ?: 1f
        val videoRatio = videoWidth * pixelRatio / videoHeight
        val rootRatio = rootWidth / rootHeight
        val (w, h) =
            when (step) {
                0 ->
                    if (rootRatio > videoRatio) rootHeight * videoRatio to rootHeight
                    else rootWidth to rootWidth / videoRatio
                1 ->
                    if (rootRatio > videoRatio) rootWidth to rootWidth / videoRatio
                    else rootHeight * videoRatio to rootHeight
                else -> rootWidth to rootHeight
            }
        val nw = w.roundToInt()
        val nh = h.roundToInt()
        val params = textureView.layoutParams
        if (params == null || params.width != nw || params.height != nh)
            textureView.layoutParams = FrameLayout.LayoutParams(nw, nh, Gravity.CENTER)
    }

    private fun showHud(text: String, autoHide: Boolean = true) {
        hudText.text = text
        hudText.visibility = View.VISIBLE
        handler.removeCallbacks(hideHudRunnable)
        if (autoHide) {
            handler.postDelayed(hideHudRunnable, 1200)
        }
    }

    private fun formatTime(ms: Long): String {
        val totalSec = ms.coerceAtLeast(0L) / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }
}
