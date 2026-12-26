package com.hosseinpira.ccloud

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// رنگ‌های تیره و طلایی هم‌خوان با ظاهر OSHub Flix
internal val OSHUB_DIALOG_BG = 0xff111116.toInt()
internal val OSHUB_DIALOG_PANEL = 0xff1b1b22.toInt()
internal val OSHUB_DIALOG_TEXT = 0xfff3f3f6.toInt()
internal val OSHUB_DIALOG_MUTED = 0xffb1b1bd.toInt()
internal val OSHUB_DIALOG_ERROR = 0xffff6b6b.toInt()

private fun appBook(context: Context): Typeface? = (context.applicationContext as? CCloud)?.book

private fun appBold(context: Context): Typeface? = (context.applicationContext as? CCloud)?.bold

internal fun oshubDarkText(context: Context, text: String, sp: Float, color: Int, bold: Boolean): TextView =
    TextView(context).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        typeface = if (bold) appBold(context) else appBook(context)
        gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        includeFontPadding = false
    }

// نشان طلایی کنار عنوان پنجره‌ها (چون mark فقط داخل Stage تعریف شده است)
internal fun TextView.oshubGoldIcon(context: Context, icon: Icon, size: Int = 20): TextView =
    apply {
        compoundDrawablePadding = context.dp(6)
        setCompoundDrawablesRelative(Mark(icon, GOLD_MID, context.dp(size)), null, null, null)
    }

internal fun oshubDarkDialog(context: Context): Pair<Dialog, LinearLayout> {
    val dialog = Dialog(context, android.R.style.Theme_Material_Dialog_NoActionBar)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val root =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = context.shape(OSHUB_DIALOG_BG, 20, GOLD_MID, 1)
            setPadding(context.dp(18), context.dp(16), context.dp(18), context.dp(16))
        }
    dialog.setContentView(root)
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setDimAmount(0.78f)
        decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    return dialog to root
}

internal fun Dialog.oshubShowSized(context: Context) {
    show()
    val metrics = context.resources.displayMetrics
    val width =
        minOf(metrics.widthPixels - context.dp(32), context.dp(430)).coerceAtLeast(context.dp(250))
    window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
}

internal fun oshubDarkButton(
    context: Context,
    text: String,
    primary: Boolean = false,
    danger: Boolean = false,
    click: () -> Unit,
): TextView =
    TextView(context).apply {
        this.text = text
        textSize = 14.5f
        gravity = Gravity.CENTER
        setTextColor(
            when {
                primary -> 0xff14140f.toInt()
                danger -> OSHUB_DIALOG_ERROR
                else -> OSHUB_DIALOG_TEXT
            }
        )
        typeface = appBold(context)
        minHeight = context.dp(46)
        setPadding(context.dp(14), context.dp(10), context.dp(14), context.dp(10))
        background =
            StateListDrawable().apply {
                addState(
                    intArrayOf(android.R.attr.state_pressed),
                    context.shape(if (primary) 0xffffe082.toInt() else 0x44d4af37, 13, GOLD_MID, 1),
                )
                addState(
                    intArrayOf(android.R.attr.state_focused),
                    context.shape(
                        if (primary) 0xffffe082.toInt() else 0x33d4af37,
                        13,
                        GOLD_MID,
                        2,
                    ),
                )
                addState(
                    intArrayOf(),
                    if (primary) context.shape(GOLD_MID, 13)
                    else
                        context.shape(
                            0x1affffff,
                            13,
                            if (danger) OSHUB_DIALOG_ERROR else GOLD_MID,
                            1,
                        ),
                )
            }
        isFocusable = true
        isClickable = true
        setOnClickListener { click() }
    }

internal fun oshubDarkCheckBox(context: Context, text: String, checked: Boolean): CheckBox =
    CheckBox(context).apply {
        this.text = text
        textSize = 15f
        setTextColor(OSHUB_DIALOG_TEXT)
        typeface = appBook(context)
        buttonTintList = ColorStateList.valueOf(GOLD_MID)
        isChecked = checked
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(6), context.dp(8), context.dp(6), context.dp(8))
        minHeight = context.dp(48)
    }

internal fun oshubDarkInput(context: Context, value: String, hintText: String): EditText =
    EditText(context).apply {
        hint = hintText
        setText(value)
        setTextColor(OSHUB_DIALOG_TEXT)
        setHintTextColor(OSHUB_DIALOG_MUTED)
        textSize = 16f
        typeface = appBook(context)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        setSingleLine()
        setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
        background = context.shape(OSHUB_DIALOG_PANEL, 12, GOLD_MID, 1)
    }

private fun LinearLayout.addFull(view: View, top: Int = 0, bottom: Int = 0) {
    addView(
        view,
        LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, top, 0, bottom) },
    )
}

private fun LinearLayout.addWeighted(view: View, weight: Float, margin: Int = 0) {
    addView(
        view,
        LinearLayout.LayoutParams(0, WRAP, weight).apply { setMargins(margin, 0, margin, 0) },
    )
}

internal fun oshubButtonRow(context: Context): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        gravity = Gravity.CENTER_VERTICAL
    }

/**
 * پنجرهٔ «افزودن به پوشه‌ها» با ظاهر تیره و طلایی (#D4AF37):
 * چک‌باکس چندگانهٔ پوشه‌ها همراه با تعداد موارد، «ذخیره»، «+ پوشه جدید» و «انصراف».
 * «+ پوشه جدید» پوشه را می‌سازد و همان مورد را بلافاصله به آن اضافه می‌کند.
 */
fun showAddToFolderDialog(
    context: Context,
    itemId: String,
    itemTitle: String,
    onUpdated: () -> Unit = {},
): Dialog {
    val manager = WatchlistFolderManager(context)
    val (dialog, root) = oshubDarkDialog(context)

    root.addView(
        oshubDarkText(context, "افزودن به پوشه‌ها", 18f, GOLD_MID, true).oshubGoldIcon(context, Icon.Folder)
    )
    root.addFull(
        oshubDarkText(context, itemTitle, 13f, OSHUB_DIALOG_MUTED, false).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, context.dp(6), 0, context.dp(10))
        }
    )

    val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    val boxes = mutableListOf<Pair<WatchlistFolder, CheckBox>>()
    fun render() {
        list.removeAllViews()
        boxes.clear()
        val folders = manager.getFolders()
        if (folders.isEmpty())
            list.addView(oshubDarkText(context, "هنوز پوشه‌ای ساخته نشده است", 14f, OSHUB_DIALOG_MUTED, false))
        folders.forEach { folder ->
            val count = folder.itemIds.size.toString().persianDigits()
            val box =
                oshubDarkCheckBox(
                    context,
                    "${folder.name}  (${count} مورد)",
                    manager.isItemInFolder(folder.id, itemId),
                )
            boxes.add(folder to box)
            list.addView(box, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }
    render()

    val scroll =
        ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(list, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    val many = boxes.size > 6
    root.addView(
        scroll,
        LinearLayout.LayoutParams(
            MATCH,
            if (many) context.dp(282) else WRAP,
        ),
    )

    val first = oshubButtonRow(context)
    first.setPadding(0, context.dp(12), 0, 0)
    val save =
        oshubDarkButton(context, "ذخیره", primary = true) {
            boxes.forEach { (folder, box) ->
                if (box.isChecked) manager.addItemToFolder(folder.id, itemId)
                else manager.removeItemFromFolder(folder.id, itemId)
            }
            onUpdated()
            dialog.dismiss()
        }
    val addNew =
        oshubDarkButton(context, "+ پوشه جدید") {
            showCreateFolderDialog(context) { folder ->
                manager.addItemToFolder(folder.id, itemId)
                render()
                onUpdated()
                scroll.layoutParams =
                    LinearLayout.LayoutParams(
                        MATCH,
                        if (boxes.size > 6) context.dp(282) else WRAP,
                    )
            }
        }
    first.addWeighted(save, 1f, context.dp(4))
    first.addWeighted(addNew, 1.15f, context.dp(4))
    root.addView(first, LinearLayout.LayoutParams(MATCH, WRAP))

    root.addView(
        oshubDarkButton(context, "انصراف") { dialog.dismiss() },
        LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, context.dp(8), 0, 0) },
    )

    dialog.oshubShowSized(context)
    return dialog
}

/**
 * پنجرهٔ «پوشهٔ جدید» با ظاهر تیره و طلایی؛ متن ورودی روشن و خوانا روی زمینهٔ تیره است.
 * پس از ساخت، پوشهٔ ساخته‌شده به [onFolderCreated] داده می‌شود.
 */
fun showCreateFolderDialog(
    context: Context,
    onFolderCreated: (WatchlistFolder) -> Unit = {},
): Dialog {
    val manager = WatchlistFolderManager(context)
    val (dialog, root) = oshubDarkDialog(context)

    root.addView(
        oshubDarkText(context, "پوشهٔ جدید", 18f, GOLD_MID, true).oshubGoldIcon(context, Icon.Plus)
    )
    root.addFull(
        oshubDarkText(
                context,
                "نامی برای دسته‌بندی فیلم‌ها و سریال‌های فهرست من انتخاب کنید.",
                13f,
                OSHUB_DIALOG_MUTED,
                false,
            )
            .apply {
                maxLines = 2
                setPadding(0, context.dp(6), 0, context.dp(10))
            }
    )

    val input = oshubDarkInput(context, "", "نام پوشه")
    input.imeOptions = EditorInfo.IME_ACTION_DONE
    root.addView(input, LinearLayout.LayoutParams(MATCH, WRAP))

    val error =
        oshubDarkText(context, "", 12.5f, OSHUB_DIALOG_ERROR, true).apply {
            visibility = View.GONE
            setPadding(0, context.dp(6), 0, 0)
        }
    root.addFull(error)

    fun submit() {
        val name = input.text.toString().trim()
        if (name.isEmpty()) {
            error.text = "نام پوشه را وارد کنید"
            error.visibility = View.VISIBLE
            input.requestFocus()
            return
        }
        val folder = manager.createFolder(name)
        dialog.dismiss()
        onFolderCreated(folder)
    }
    input.setOnEditorActionListener { _, action, _ ->
        if (action == EditorInfo.IME_ACTION_DONE) {
            submit()
            true
        } else false
    }

    val buttons = oshubButtonRow(context)
    buttons.setPadding(0, context.dp(12), 0, 0)
    buttons.addWeighted(oshubDarkButton(context, "ساخت", primary = true) { submit() }, 1f, context.dp(4))
    buttons.addWeighted(oshubDarkButton(context, "انصراف") { dialog.dismiss() }, 1f, context.dp(4))
    root.addView(buttons, LinearLayout.LayoutParams(MATCH, WRAP))

    dialog.window?.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
    )
    dialog.oshubShowSized(context)
    return dialog
}

/**
 * پنجرهٔ «مدیریت پوشه» برای تغییر نام یا حذف پوشه از صفحهٔ «فهرست من».
 * [onUpdated] با true یعنی پوشه حذف شد و با false یعنی فقط تغییر نام داد.
 */
fun showManageFolderDialog(
    context: Context,
    folderId: String,
    onUpdated: (Boolean) -> Unit = {},
): Dialog? {
    val manager = WatchlistFolderManager(context)
    val folder = manager.getFolders().firstOrNull { it.id == folderId } ?: return null
    val (dialog, root) = oshubDarkDialog(context)

    root.addView(
        oshubDarkText(context, "مدیریت پوشه", 18f, GOLD_MID, true).oshubGoldIcon(context, Icon.Folder)
    )
    root.addFull(
        oshubDarkText(
                context,
                "${folder.itemIds.size.toString().persianDigits()} مورد در این پوشه",
                13f,
                OSHUB_DIALOG_MUTED,
                false,
            )
            .apply { setPadding(0, context.dp(6), 0, context.dp(10)) }
    )

    val input = oshubDarkInput(context, folder.name, "نام پوشه")
    input.imeOptions = EditorInfo.IME_ACTION_DONE
    root.addView(input, LinearLayout.LayoutParams(MATCH, WRAP))

    val error =
        oshubDarkText(context, "", 12.5f, OSHUB_DIALOG_ERROR, true).apply {
            visibility = View.GONE
            setPadding(0, context.dp(6), 0, 0)
        }
    root.addFull(error)

    fun saveName() {
        val name = input.text.toString().trim()
        if (name.isEmpty()) {
            error.text = "نام پوشه را وارد کنید"
            error.visibility = View.VISIBLE
            input.requestFocus()
            return
        }
        manager.renameFolder(folderId, name)
        dialog.dismiss()
        onUpdated(false)
    }
    input.setOnEditorActionListener { _, action, _ ->
        if (action == EditorInfo.IME_ACTION_DONE) {
            saveName()
            true
        } else false
    }

    val first = oshubButtonRow(context)
    first.setPadding(0, context.dp(12), 0, 0)
    first.addWeighted(oshubDarkButton(context, "ذخیرهٔ نام", primary = true) { saveName() }, 1f, context.dp(4))
    first.addWeighted(oshubDarkButton(context, "انصراف") { dialog.dismiss() }, 1f, context.dp(4))
    root.addView(first, LinearLayout.LayoutParams(MATCH, WRAP))

    root.addView(
        oshubDarkButton(context, "حذف پوشه", danger = true) {
            if (manager.getFolders().size <= 1) {
                error.text = "حداقل یک پوشه باید باقی بماند"
                error.visibility = View.VISIBLE
                return@oshubDarkButton
            }
            manager.deleteFolder(folderId)
            dialog.dismiss()
            onUpdated(true)
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, context.dp(8), 0, 0) },
    )

    dialog.oshubShowSized(context)
    return dialog
}
