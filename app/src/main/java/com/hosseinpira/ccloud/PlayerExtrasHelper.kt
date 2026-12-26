package com.hosseinpira.ccloud

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * افزودنی‌های پخش‌کننده:
 * - کنترل تأخیر زیرنویس (±۰٫۵ ثانیه و صفر کردن) که مستقیماً روی زمان‌بندی نمایش زیرنویس اثر می‌گذارد
 *   (با همان مکانیزم ForwardingRenderer و textDelay در CinemaActivity)
 * - دکمهٔ شناور طلایی «قسمت بعدی ⏭» در ۳۰ ثانیهٔ پایانی یک قسمت سریال
 */
class PlayerExtrasHelper(
    private val context: Context,
    private val rootContainer: FrameLayout,
) {
    private val goldColor = Color.parseColor("#D4AF37")
    private val density = context.resources.displayMetrics.density

    private fun dp(value: Int) = (value * density).roundToInt()

    /** تأخیر زیرنویس به میلی‌ثانیه؛ مثبت یعنی زیرنویس دیرتر و منفی یعنی زودتر نمایش داده می‌شود. */
    var subtitleOffsetMs: Long = 0L
        private set

    private var nextAction: (() -> Unit)? = null

    private val nextEpisodeBtn =
        Button(context).apply {
            text = "قسمت بعدی ⏭"
            setTextColor(Color.parseColor("#14140F"))
            textSize = 15f
            typeface = (context.applicationContext as? CCloud)?.bold
            setPadding(dp(18), dp(10), dp(18), dp(10))
            minimumHeight = dp(46)
            minWidth = dp(46)
            isAllCaps = false
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            visibility = View.GONE
            background =
                GradientDrawable().apply {
                    setColor(goldColor)
                    cornerRadius = dp(24).toFloat()
                }
            elevation = dp(6).toFloat()
            setOnClickListener {
                visibility = View.GONE
                nextAction?.invoke()
            }
        }

    init {
        val params =
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END,
            ).apply { setMargins(0, 0, dp(14), dp(106)) }
        rootContainer.addView(nextEpisodeBtn, params)
    }

    fun shiftSubtitleDelay(deltaMs: Long, onDelayChanged: (Long) -> Unit) {
        subtitleOffsetMs = (subtitleOffsetMs + deltaMs).coerceIn(-30_000L, 30_000L)
        announceDelay(onDelayChanged)
    }

    fun resetSubtitleDelay(onDelayChanged: (Long) -> Unit) {
        subtitleOffsetMs = 0L
        Toast.makeText(context, "تأخیر زیرنویس صفر شد", Toast.LENGTH_SHORT).show()
        onDelayChanged(0L)
    }

    /** هم‌گام‌سازی با مقدار فعلی textDelay وقتی از اسلایدر پنجرهٔ زیرنویس عوض می‌شود. */
    fun syncSubtitleDelay(ms: Long) {
        subtitleOffsetMs = ms.coerceIn(-30_000L, 30_000L)
    }

    /**
     * دکمهٔ «قسمت بعدی ⏭» فقط وقتی [hasNextEpisode] درست است و به ۳۰ ثانیهٔ پایانی رسیده‌ایم دیده می‌شود.
     * اگر پخش‌کننده قفل باشد یا قسمت بعدی وجود نداشته باشد، [hasNextEpisode] را false بدهید تا پنهان شود.
     */
    fun updateNextEpisodeVisibility(
        currentPosMs: Long,
        durationMs: Long,
        hasNextEpisode: Boolean,
        onNextClick: () -> Unit,
    ) {
        val remaining = durationMs - currentPosMs
        val show = hasNextEpisode && durationMs > 60_000L && remaining in 1..30_000L
        nextAction = onNextClick
        val wanted = if (show) View.VISIBLE else View.GONE
        if (nextEpisodeBtn.visibility != wanted) nextEpisodeBtn.visibility = wanted
    }

    fun hideNextEpisode() {
        nextAction = null
        if (nextEpisodeBtn.visibility != View.GONE) nextEpisodeBtn.visibility = View.GONE
    }

    private fun announceDelay(onDelayChanged: (Long) -> Unit) {
        val seconds = subtitleOffsetMs / 1000.0
        val sign = if (seconds > 0) "+" else if (seconds < 0) "-" else ""
        val amount = String.format(Locale.US, "%.1f", abs(seconds))
        Toast.makeText(context, "تأخیر زیرنویس: $sign$amount ثانیه", Toast.LENGTH_SHORT).show()
        onDelayChanged(subtitleOffsetMs)
    }
}
