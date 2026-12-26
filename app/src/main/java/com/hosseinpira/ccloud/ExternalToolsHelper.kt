package com.hosseinpira.ccloud

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.widget.LinearLayout
import android.widget.Toast

/**
 * ابزارهای بیرونی OSHub Flix:
 * - ارسال لینک به 1DM / ADM / Web Video Caster (کست روی تلویزیون) / MX Player / انتخابگر سیستم
 * - محدودیت «دانلود فقط با Wi-Fi»
 * - دانلود یک‌جای کل یک فصل سریال
 * پنجره‌ها با ظاهر تیره و طلایی (#D4AF37) هم‌خوان با برنامه ساخته می‌شوند.
 */
object ExternalToolsHelper {

    const val PREFS_NAME = "oshub_settings"
    const val KEY_WIFI_ONLY = "download_wifi_only"

    fun isWifiOnlyEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_WIFI_ONLY, false)

    fun setWifiOnlyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WIFI_ONLY, enabled)
            .apply()
    }

    fun isConnectedToWifi(context: Context): Boolean {
        val manager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun canStartDownload(context: Context): Boolean {
        if (isWifiOnlyEnabled(context) && !isConnectedToWifi(context)) {
            Toast.makeText(
                    context,
                    "تنظیم «فقط با Wi-Fi» فعال است. به وای‌فای وصل شوید.",
                    Toast.LENGTH_LONG,
                )
                .show()
            return false
        }
        return true
    }

    /** منوی انتخاب دانلودمنیجر (1DM / ADM) یا پخش در تلویزیون/برنامه‌های دیگر. */
    fun showExternalOptionsDialog(context: Context, url: String, title: String): Dialog {
        val (dialog, root) = oshubDarkDialog(context)
        root.addView(
            oshubDarkText(context, "باز کردن با برنامهٔ دیگر", 18f, GOLD_MID, true)
                .oshubGoldIcon(context, Icon.External)
        )
        root.addView(
            oshubDarkText(context, title, 13f, OSHUB_DIALOG_MUTED, false).apply {
                maxLines = 2
                setPadding(0, context.dp(6), 0, context.dp(10))
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        fun option(text: String, action: () -> Unit) {
            root.addView(
                oshubDarkButton(context, text) {
                    dialog.dismiss()
                    action()
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, context.dp(8)) },
            )
        }
        option("دانلود با 1DM") {
            openInPackage(
                context,
                url,
                title,
                listOf("idm.internet.download.manager.plus", "idm.internet.download.manager"),
                "1DM",
            )
        }
        option("دانلود با ADM") {
            openInPackage(
                context,
                url,
                title,
                listOf("com.dv.adm.pay", "com.dv.adm"),
                "ADM",
            )
        }
        option("پخش در تلویزیون (Web Video Caster)") {
            openInPackage(
                context,
                url,
                title,
                listOf("com.instantbits.cast.webvideo"),
                "Web Video Caster",
                "video/*",
            )
        }
        option("پخش با MX Player") {
            openInPackage(
                context,
                url,
                title,
                listOf("com.mxtech.videoplayer.pro", "com.mxtech.videoplayer.ad"),
                "MX Player",
                "video/*",
            )
        }
        option("باز کردن با سایر برنامه‌ها") { openGeneric(context, url, "video/*") }
        root.addView(
            oshubDarkButton(context, "انصراف") { dialog.dismiss() },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        dialog.oshubShowSized(context)
        return dialog
    }

    /**
     * دانلود یک‌جای کل یک فصل سریال؛ [episodeLinks] جفت‌های (عنوان قسمت، لینک دانلود) هستند.
     * برای هر قسمت [onInternalDownload] صدا زده می‌شود تا به صف دانلود داخلی برنامه اضافه شود.
     */
    fun downloadSeasonBatch(
        context: Context,
        episodeLinks: List<Pair<String, String>>,
        onInternalDownload: (title: String, url: String) -> Unit,
    ): Dialog? {
        if (!canStartDownload(context)) return null
        if (episodeLinks.isEmpty()) {
            Toast.makeText(context, "لینکی برای دانلود این فصل یافت نشد", Toast.LENGTH_SHORT).show()
            return null
        }
        val count = episodeLinks.size.toString().persianDigits()
        var started = false
        val (dialog, root) = oshubDarkDialog(context)
        root.addView(
            oshubDarkText(context, "دانلود یک‌جای فصل", 18f, GOLD_MID, true)
                .oshubGoldIcon(context, Icon.Download)
        )
        root.addView(
            oshubDarkText(
                    context,
                    "آیا هر $count قسمت این فصل به صف دانلود اضافه شود؟",
                    14f,
                    OSHUB_DIALOG_TEXT,
                    false,
                )
                .apply {
                    maxLines = 3
                    setPadding(0, context.dp(8), 0, context.dp(12))
                },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        val row = oshubButtonRow(context)
        row.addView(
            oshubDarkButton(context, "شروع دانلود همه", primary = true) {
                if (started) return@oshubDarkButton
                if (!canStartDownload(context)) {
                    dialog.dismiss()
                    return@oshubDarkButton
                }
                started = true
                episodeLinks.forEach { (epTitle, epUrl) -> onInternalDownload(epTitle, epUrl) }
                Toast.makeText(context, "$count قسمت به صف دانلود اضافه شد", Toast.LENGTH_SHORT)
                    .show()
                dialog.dismiss()
            },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                setMargins(context.dp(4), 0, context.dp(4), 0)
            },
        )
        row.addView(
            oshubDarkButton(context, "انصراف") { dialog.dismiss() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                setMargins(context.dp(4), 0, context.dp(4), 0)
            },
        )
        root.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        dialog.oshubShowSized(context)
        return dialog
    }

    private fun openInPackage(
        context: Context,
        url: String,
        title: String,
        packages: List<String>,
        appName: String,
        mimeType: String? = null,
    ) {
        val pm = context.packageManager
        val installed =
            packages.firstOrNull { pkg ->
                runCatching {
                        pm.getPackageInfo(pkg, 0)
                        true
                    }
                    .getOrDefault(false)
            }
        if (installed == null) {
            Toast.makeText(context, "برنامهٔ $appName روی این دستگاه نصب نیست.", Toast.LENGTH_SHORT)
                .show()
            return
        }
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                if (mimeType != null) setDataAndType(Uri.parse(url), mimeType)
                else data = Uri.parse(url)
                setPackage(installed)
                putExtra("title", title)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            openGeneric(context, url, mimeType)
        }
    }

    private fun openGeneric(context: Context, url: String, mimeType: String?) {
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                if (mimeType != null) setDataAndType(Uri.parse(url), mimeType)
                else data = Uri.parse(url)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        val chooser = Intent.createChooser(intent, "انتخاب برنامه")
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "برنامه‌ای برای باز کردن این لینک پیدا نشد.", Toast.LENGTH_SHORT)
                .show()
        } catch (_: Exception) {
            Toast.makeText(context, "برنامه‌ای برای باز کردن این لینک پیدا نشد.", Toast.LENGTH_SHORT)
                .show()
        }
    }
}
