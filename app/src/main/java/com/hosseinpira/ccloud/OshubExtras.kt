package com.hosseinpira.ccloud

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Toast
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** پالت رنگ AMOLED Black + Gold برای یکدست‌سازی کل برنامه */
object OshubTheme {
    val AmoledBlack = Color.parseColor("#000000")
    val DarkSurface = Color.parseColor("#121212")
    val GoldPrimary = Color.parseColor("#D4AF37")
    val GoldLight = Color.parseColor("#FFE082")
    val GoldDark = Color.parseColor("#B8860B")
}

/** مدل ساده برای فیلتر پیشرفته و دکمهٔ «چی ببینم؟» */
data class FilterableItem(
    val id: String,
    val title: String,
    val genre: String,
    val year: Int,
    val imdb: Double,
    val isDubbed: Boolean,
    val hasHardsub: Boolean,
)

/** تبدیل فیلم/سریال واقعی کاتالوگ برنامه به مدل قابل‌فیلتر. */
fun Film.filterable(): FilterableItem =
    FilterableItem(
        id = key,
        title = name,
        genre = genres.joinToString("، ") { it.title },
        year = year,
        imdb = score.toDoubleOrNull() ?: 0.0,
        isDubbed = desc.contains("دوبله") || title.contains("دوبله"),
        hasHardsub = desc.contains("زیرنویس چسبیده") || title.contains("زیرنویس چسبیده"),
    )

object OshubDiscoveryHelper {

    /**
     * پنجرهٔ «🎲 چی ببینم؟» با ظاهر تیره و طلایی: انتخاب ژانر از میان ژانرهای واقعی کاتالوگ،
     * سپس انتخاب تصادفی یک فیلم/سریال با امتیاز IMDb ۶٫۵ به بالا (و در صورت نبودن، از کل فهرست).
     */
    fun showWhatToWatchDialog(
        context: Context,
        items: List<FilterableItem>,
        onItemSelected: (FilterableItem) -> Unit,
    ): Dialog {
        val (dialog, root) = oshubDarkDialog(context)
        val genres = mutableListOf("همه ژانرها")
        items.forEach { item ->
            item.genre
                .split("،", ",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it !in genres }
                .forEach { genres.add(it) }
        }
        var selected = 0
        var showChoice: () -> Unit = {}
        var showPick: (FilterableItem) -> Unit = {}

        showPick = { picked ->
            root.removeAllViews()
            root.addView(
                oshubDarkText(context, "پیشنهاد OSHub Flix", 18f, GOLD_MID, true)
                    .oshubGoldIcon(context, Icon.Star)
            )
            root.addView(
                oshubDarkText(context, picked.title, 17f, OSHUB_DIALOG_TEXT, true).apply {
                    maxLines = 3
                    setPadding(0, context.dp(10), 0, context.dp(4))
                },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            val badge =
                when {
                    picked.isDubbed -> "🎙 دوبله فارسی"
                    picked.hasHardsub -> "📝 زیرنویس چسبیده"
                    else -> "▶️ پخش آنلاین"
                }
            val meta =
                buildList {
                        if (picked.year > 0) add(picked.year.toString().persianDigits())
                        if (picked.imdb > 0)
                            add("⭐ IMDb " + String.format(Locale.US, "%.1f", picked.imdb))
                        if (picked.genre.isNotBlank()) add(picked.genre)
                        add(badge)
                    }
                    .joinToString("\n")
            root.addView(
                oshubDarkText(context, meta, 14f, OSHUB_DIALOG_MUTED, false).apply {
                    maxLines = 6
                    setPadding(0, 0, 0, context.dp(12))
                },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            root.addView(
                oshubDarkButton(context, "باز کردن فیلم", primary = true) {
                    dialog.dismiss()
                    onItemSelected(picked)
                },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            val row = oshubButtonRow(context)
            row.addView(
                oshubDarkButton(context, "یکی دیگه 🎲") { showChoice() },
                LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    setMargins(context.dp(4), context.dp(8), context.dp(4), 0)
                },
            )
            row.addView(
                oshubDarkButton(context, "بستن") { dialog.dismiss() },
                LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    setMargins(context.dp(4), context.dp(8), context.dp(4), 0)
                },
            )
            root.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
            root.requestLayout()
        }

        showChoice = {
            root.removeAllViews()
            selected = 0
            root.addView(
                oshubDarkText(context, "🎲 چی ببینم؟", 18f, GOLD_MID, true)
                    .oshubGoldIcon(context, Icon.Star)
            )
            root.addView(
                oshubDarkText(
                        context,
                        "ژانر دلخواه را انتخاب کنید و «پیشنهاد بده!» را بزنید.",
                        13f,
                        OSHUB_DIALOG_MUTED,
                        false,
                    )
                    .apply { setPadding(0, context.dp(6), 0, context.dp(8)) },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            val group =
                RadioGroup(context).apply {
                    orientation = RadioGroup.VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
            genres.forEachIndexed { index, name ->
                val radio =
                    RadioButton(context).apply {
                        id = View.generateViewId()
                        text = name
                        textSize = 15f
                        setTextColor(OSHUB_DIALOG_TEXT)
                        typeface = (context.applicationContext as? CCloud)?.book
                        buttonTintList = ColorStateList.valueOf(GOLD_MID)
                        layoutDirection = View.LAYOUT_DIRECTION_RTL
                        setPadding(context.dp(4), context.dp(8), context.dp(4), context.dp(8))
                        minHeight = context.dp(46)
                    }
                radio.setOnCheckedChangeListener { _, checked -> if (checked) selected = index }
                group.addView(radio, LinearLayout.LayoutParams(MATCH, WRAP))
                if (index == 0) radio.isChecked = true
            }
            val scroll =
                ScrollView(context).apply {
                    isVerticalScrollBarEnabled = false
                    addView(group, LinearLayout.LayoutParams(MATCH, WRAP))
                }
            root.addView(
                scroll,
                LinearLayout.LayoutParams(MATCH, if (genres.size > 7) context.dp(300) else WRAP),
            )
            root.addView(
                oshubDarkButton(context, "پیشنهاد بده!", primary = true) {
                    val target = genres.getOrNull(selected) ?: "همه ژانرها"
                    fun matches(item: FilterableItem) =
                        selected == 0 || item.genre.contains(target, ignoreCase = true)
                    val pool =
                        items.filter { matches(it) && it.imdb >= 6.5 }
                            .ifEmpty { items.filter { matches(it) } }
                            .ifEmpty { items }
                    val picked = pool.randomOrNull()
                    if (picked == null)
                        Toast.makeText(context, "فیلمی در لیست پیدا نشد", Toast.LENGTH_SHORT)
                            .show()
                    else showPick(picked)
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, context.dp(12), 0, 0) },
            )
            root.addView(
                oshubDarkButton(context, "انصراف") { dialog.dismiss() },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, context.dp(8), 0, 0) },
            )
            root.requestLayout()
        }

        showChoice()
        dialog.oshubShowSized(context)
        return dialog
    }

    /** فیلتر پیشرفتهٔ ترکیبی (سال + امتیاز + دوبله + ژانر) */
    fun applyAdvancedFilter(
        items: List<FilterableItem>,
        minYear: Int = 2000,
        minImdb: Double = 0.0,
        onlyDubbed: Boolean = false,
        genreKeyword: String = "",
    ): List<FilterableItem> =
        items.filter { item ->
            item.year >= minYear &&
                item.imdb >= minImdb &&
                (!onlyDubbed || item.isDubbed) &&
                (genreKeyword.isBlank() || item.genre.contains(genreKeyword, ignoreCase = true))
        }
}

/**
 * پشتیبان‌گیری و بازیابی پوشه‌های «فهرست من» (کپی و پیست کد بکاپ).
 * پیش از هر نوشتنی در SharedPreferences، ساختار JSON و بخش «folders» به‌عنوان JSONArray معتبر بررسی می‌شود.
 */
object OshubBackupManager {

    const val PREFS_NAME = "oshub_watchlist_folders"
    const val KEY_FOLDERS = "folders_json"

    fun exportBackupToClipboard(context: Context): Boolean {
        // اگر هنوز پوشه‌ای ذخیره نشده باشد، مدیر پوشه پوشهٔ پیش‌فرض را می‌سازد تا بکاپ خالی نباشد.
        WatchlistFolderManager(context).getFolders()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val foldersJson = prefs.getString(KEY_FOLDERS, "[]") ?: "[]"
        val backup =
            JSONObject()
                .put("app", "OSHub Flix")
                .put("version", 1)
                .put("folders", foldersJson)
        val clipboard =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText("OSHub Flix Backup", backup.toString()))
        Toast.makeText(
                context,
                "کد پشتیبان در حافظه کپی شد. آن را در جای امنی ذخیره کنید.",
                Toast.LENGTH_LONG,
            )
            .show()
        return true
    }

    /**
     * اعتبارسنجی متن بکاپ پیش از بازیابی؛ فقط اگر شیء JSON دارای «folders» باشد که به‌طور تمیز
     * به JSONArray با پوشه‌های معتبر (شناسه و نام و موارد رشته‌ای) تبدیل شود، متن آرایه برگردانده می‌شود.
     */
    fun parseBackupFolders(raw: String): String? {
        return try {
            val obj = JSONObject(raw.trim())
            val foldersJson = obj.getString("folders")
            val array = JSONArray(foldersJson)
            for (i in 0 until array.length()) {
                val folder = array.optJSONObject(i) ?: return null
                if (folder.optString("id").isBlank() || folder.optString("name").isBlank()) return null
                val items = folder.optJSONArray("items")
                if (items != null)
                    for (j in 0 until items.length()) if (items.optString(j).isBlank()) return null
            }
            foldersJson
        } catch (_: Exception) {
            null
        }
    }

    fun showRestoreDialog(context: Context, onRestored: () -> Unit = {}): Dialog {
        val (dialog, root) = oshubDarkDialog(context)
        root.addView(
            oshubDarkText(context, "بازیابی پوشه‌های فهرست من", 18f, GOLD_MID, true)
                .oshubGoldIcon(context, Icon.Refresh)
        )
        root.addView(
            oshubDarkText(
                    context,
                    "کد پشتیبان (Backup) را اینجا بچسبانید.",
                    13f,
                    OSHUB_DIALOG_MUTED,
                    false,
                )
                .apply { setPadding(0, context.dp(6), 0, context.dp(10)) },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        val input =
            oshubDarkInput(context, "", "کد پشتیبان (Backup)").apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 3
                maxLines = 6
                gravity = Gravity.RIGHT or Gravity.TOP
                setTextIsSelectable(true)
            }
        root.addView(input, LinearLayout.LayoutParams(MATCH, WRAP))
        val error =
            oshubDarkText(context, "", 12.5f, OSHUB_DIALOG_ERROR, true).apply {
                visibility = View.GONE
                setPadding(0, context.dp(6), 0, 0)
            }
        root.addView(error, LinearLayout.LayoutParams(MATCH, WRAP))
        val row = oshubButtonRow(context)
        row.setPadding(0, context.dp(12), 0, 0)
        row.addView(
            oshubDarkButton(context, "بازیابی", primary = true) {
                val foldersJson = parseBackupFolders(input.text.toString())
                if (foldersJson == null) {
                    error.text =
                        "کد پشتیبان نامعتبر است! باید یک JSON معتبر با بخش «folders» باشد."
                    error.visibility = View.VISIBLE
                    input.requestFocus()
                    return@oshubDarkButton
                }
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_FOLDERS, foldersJson)
                    .apply()
                Toast.makeText(context, "پوشه‌ها با موفقیت بازیابی شدند!", Toast.LENGTH_SHORT)
                    .show()
                dialog.dismiss()
                onRestored()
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
}
