package com.hosseinpira.ccloud

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.InputType
import android.view.*
import android.widget.*
import java.util.Locale
import org.json.*

fun MainActivity.details(f: Film) {
    hero(f)
    if (f.series) episodes(f)
    else {
        section("کیفیت و دانلود")
        if (f.links.isEmpty()) note("هنوز لینک پخش منتشر نشده است")
        f.links.forEachIndexed { i, link ->
            val item = f.item(i)
            val start = btn(link.label, Icon.Play) { play(listOf(item)) }.applyTextRight()
            start.tag = if (i == 0) "sources" else "link:$i"
            val choices =
                mutableListOf<View>(
                    start,
                    btn("پخش در VLC", Icon.External, Skin.Bare, true) { vlc(link.url, item.title) },
                    btn("کپی لینک", Icon.Copy, Skin.Bare, true) { copy(link.url) },
                )
            if (link.direct)
                choices.add(
                    btn("دانلود", Icon.Download, Skin.Bare, true) { download(item.title, link) }
                )
            choices.add(
                btn("باز کردن با برنامهٔ دیگر", Icon.External, Skin.Bare, true) {
                    track(ExternalToolsHelper.showExternalOptionsDialog(this, link.url, item.title))
                }
            )
            val row = row().apply { pad(gap, 5) }
            row.add(start, 0, WRAP, 1f)
            choices.drop(1).forEach { row.add(it, WRAP) }
            band(*choices.toTypedArray())
            body.add(row)
        }
    }
    if (f.synopsis.isNotBlank()) note("داستان", f.synopsis)
    val panel = col().apply { pad(gap, 8) }
    val info =
        listOf(
            "محصول" to f.countries.joinToString("، ") { it.title },
            "کارگردان" to field(f.desc, "کارگردان", "سازنده"),
            "بازیگران" to field(f.desc, "ستارگان", "بازیگران"),
        )
    for ((k, v) in info) if (v.isNotBlank()) {
        panel.add(label(k, 13, muted, true))
        panel.add(label(v, 15, ink, lines = 12))
        panel.space(10)
    }
    body.add(panel)
    val copy =
        btn(if (f.series) "کپی متن سریال" else "کپی متن فیلم", Icon.Copy) { copy(f.clipboard()) }
    if (f.desc.isNotBlank())
        actions(
            btn("توضیحات کامل", Icon.Info) {
                sheet(f.name) { d ->
                    val text =
                        label(f.desc, 15, ink, lines = Int.MAX_VALUE).apply {
                            setTextIsSelectable(true)
                            pad(6)
                        }
                    add(text)
                    space(10)
                    option(d, "کپی متن", Icon.Copy) { copy(f.clipboard()) }
                }
            },
            copy,
        )
    else actions(copy)
}

private fun TextView.applyTextRight() = apply { gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL }

private fun MainActivity.episodes(f: Film) {
    val s = screen
    val refresh = btn("بازخوانی", Icon.Refresh) { load(true) }.apply { tag = "sources" }
    if (s.seasons.isEmpty()) {
        actions(refresh)
        if (s.busy.isNotEmpty()) loading()
        else if (s.errors.isEmpty()) note("هنوز قسمتی منتشر نشده است")
        return
    }
    val season = s.seasons[s.season]
    actions(
        btn(season.title, Icon.Series, Skin.Active) {
            sheet("انتخاب فصل") { d ->
                s.seasons.forEachIndexed { i, a ->
                    option(d, "${a.title}  ·  ${a.episodes.size} قسمت", active = i == s.season) {
                        s.season = i
                        draw()
                    }
                }
            }
        },
        btn("دانلود کل فصل", Icon.Download) { downloadSeason(season) },
        refresh,
    )
    if (s.busy.isNotEmpty()) loading()
    if (season.episodes.isEmpty()) note("این فصل هنوز قسمتی ندارد")
    val items = queue(f, s.seasons)
    season.episodes.forEachIndexed { i, e ->
        val key = if (e.id > 0) e.id.toString() else "${s.season}-$i"
        val at = items.indexOfFirst { it.key == "${f.key}:episode:$key" }
        val card =
            row().apply {
                pad(9)
                contentDescription = e.title
                tag = "ep:$key"
            }
        val pic =
            frame().apply {
                background = shape(BASE, 7)
                clipToOutline = true
            }
        pic.layer(art(e.image.ifBlank { f.backdrop }))
        if (at >= 0) {
            pic.layer(
                label("", 12).apply {
                    pad(9)
                    mark(this, Icon.Play, WHITE, 20)
                    background = shape(0x88000000.toInt(), 24)
                },
                WRAP,
                WRAP,
            )
            val pct = library.history.firstOrNull { it.item.key == items[at].key }?.percent
            if (pct != null) pic.layer(progressBar(pct), MATCH, dp(5), Gravity.BOTTOM)
        }
        card.add(pic, dp(if (wide) 150 else 91), dp(if (wide) 86 else 65))
        card.space(11)
        val words = col()
        words.add(label(e.title, 16, ink, true, 2))
        words.add(
            label(
                if (at < 0) "فعلاً در دسترس نیست"
                else
                    listOf(e.duration, "${e.links.size} کیفیت")
                        .filter { it.isNotBlank() }
                        .joinToString("  •  "),
                13,
                muted,
            )
        )
        if (wide && e.desc.isNotBlank()) words.add(label(e.desc, 13, muted, lines = 2))
        card.add(words, 0, WRAP, 1f)
        focus(card, panel, 10, 1.012f) {
            if (at >= 0) play(items, at) else say("لینک این قسمت هنوز منتشر نشده است")
        }
        val line = row().apply { pad(gap, 6) }
        line.add(card, 0, WRAP, 1f)
        if (at >= 0) {
            val choices =
                btn("کیفیت و دانلود", Icon.More, Skin.Bare, !wide) {
                    sheet(e.title) { d ->
                        if (e.desc.isNotEmpty()) {
                            add(label(e.desc, 14, muted, lines = 10))
                            space(10)
                        }
                        e.links.forEachIndexed { j, link ->
                            option(d, link.label, Icon.Play) {
                                sourceOptions(items[at].title, link) {
                                    val list = items.toMutableList()
                                    list[at] = items[at].copy(selected = j)
                                    play(list, at)
                                }
                            }
                        }
                    }
                }
            line.space(6)
            line.add(choices, WRAP)
            band(card, choices)
        } else band(card)
        body.add(line)
    }
}

fun MainActivity.sourceOptions(title: String, link: Source, start: () -> Unit) {
    sheet(link.label) { d ->
        option(d, "پخش در برنامه", Icon.Play, true, start)
        option(d, "پخش در VLC", Icon.External) { vlc(link.url, title) }
        option(d, "کپی لینک", Icon.Copy) { copy(link.url) }
        if (link.direct) option(d, "دانلود", Icon.Download) { download(title, link) }
        option(d, "باز کردن با برنامهٔ دیگر", Icon.External) {
            this@sourceOptions.track(
                ExternalToolsHelper.showExternalOptionsDialog(this@sourceOptions, link.url, title)
            )
        }
    }
}

// دانلود یک‌جای همهٔ قسمت‌های یک فصل که لینک مستقیم دارند؛ پس از تأیید کاربر به صف دانلود داخلی می‌روند.
private fun MainActivity.downloadSeason(season: Season) {
    val direct =
        season.episodes.mapNotNull { e ->
            e.links.firstOrNull { it.direct }?.let { episode -> e.title to episode }
        }
    val links = direct.map { (title, src) -> title to src.url }
    track(
        ExternalToolsHelper.downloadSeasonBatch(this, links) { title, url ->
            val src = direct.firstOrNull { it.second.url == url }?.second ?: Source(url)
            val name = safeName("$title ${src.quality}").take(100).trim() + "." + videoExtension(url)
            cloud.transfers.enqueue(title, src, name)
        }
    )
}

private fun videoExtension(url: String): String =
    Uri.parse(url)
        .lastPathSegment
        .orEmpty()
        .substringAfterLast('.', "")
        .lowercase(Locale.ROOT)
        .takeIf { it in listOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts") } ?: "mp4"

fun MainActivity.favorites() {
    val manager = watchFolders
    val folders = manager.getFolders()
    if (screen.folder != null && folders.none { it.id == screen.folder }) screen.folder = null

    fun manageFolder(id: String) {
        val dialog =
            showManageFolderDialog(this, id) { deleted ->
                if (deleted && screen.folder == id) screen.folder = null
                draw(false)
            } ?: return
        modal = dialog
        dialog.setOnDismissListener { if (modal === dialog) modal = null }
    }
    fun createFolder() {
        val dialog = showCreateFolderDialog(this) { draw(false) }
        modal = dialog
        dialog.setOnDismissListener { if (modal === dialog) modal = null }
    }

    actions(
        btn("ورود فهرست", Icon.Folder) { pick(2, "*/*") },
        btn("خروجی فهرست", Icon.Download) {
            exportText = library.export()
            pick(3, "application/json", "OSHub-Flix-favorites.json")
        },
        btn("مدیریت پوشه‌ها", Icon.Settings) {
            sheet("مدیریت پوشه‌ها") { d ->
                manager.getFolders().forEach { folder ->
                    option(
                        d,
                        "${folder.name}  ·  ${folder.itemIds.size.toString().persianDigits()} مورد",
                        Icon.Folder,
                    ) { manageFolder(folder.id) }
                }
                option(d, "+ پوشه جدید", Icon.Plus) { createFolder() }
            }
        },
        btn("پاک کردن همه", Icon.Trash) {
            confirm("همهٔ علاقه‌مندی‌ها و محتوای پوشه‌ها پاک شوند؟") {
                library.favorites.clear()
                library.saveFavorites()
                manager.clearAllItems()
                draw()
            }
        },
    )

    // نوار پوشه‌ها: «همه» + پوشه‌ها با تعداد موارد + «+ پوشه جدید»؛ برگزیده با طلایی #D4AF37
    fun chipBackground(active: Boolean) =
        android.graphics.drawable.StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                shape(0x55d4af37, 22, GOLD_MID, 2),
            )
            addState(
                intArrayOf(android.R.attr.state_focused),
                shape(if (active) 0x40d4af37 else 0x2effffff, 22, GOLD_MID, 2),
            )
            addState(
                intArrayOf(),
                if (active) shape(0x33d4af37, 22, GOLD_MID, 2)
                else shape(0x14ffffff, 22, 0x556c6c77, 1),
            )
        }
    val chips = row().apply { pad(gap - 4, 4) }
    val chipViews = mutableListOf<View>()
    fun addChip(view: View) {
        if (chips.childCount > 0) chips.space(8)
        chips.add(view, WRAP)
        chipViews.add(view)
    }
    fun folderChip(
        text: String,
        active: Boolean,
        tag: String,
        select: () -> Unit,
        hold: (() -> Unit)? = null,
    ): TextView =
        label(text, 13, if (active) GOLD_MID else ink, true).apply {
            this.tag = tag
            contentDescription = text
            gravity = Gravity.CENTER
            pad(13, 7)
            minHeight = dp(36)
            focus(this, 0, 22, 1.035f, select)
            background = chipBackground(active)
            if (hold != null) setOnLongClickListener { hold(); true }
        }
    addChip(
        folderChip(
            "همه  ·  ${library.favorites.size.toString().persianDigits()}",
            screen.folder == null,
            "folder:all",
            select = {
                screen.folder = null
                screen.limit = 60
                draw()
            },
        )
    )
    folders.forEach { folder ->
        addChip(
            folderChip(
                "${folder.name}  ·  ${folder.itemIds.size.toString().persianDigits()}",
                screen.folder == folder.id,
                "folder:${folder.id}",
                select = {
                    screen.folder = folder.id
                    screen.limit = 60
                    draw()
                },
                hold = { manageFolder(folder.id) },
            )
        )
    }
    addChip(
        btn("+ پوشه جدید", Icon.Plus, Skin.Bare) { createFolder() }.apply {
            tag = "folder:new"
            setTextColor(GOLD_MID)
            textSize = 13f
            minHeight = dp(36)
            pad(11, 6)
        }
    )
    band(*chipViews.toTypedArray())
    body.add(strip(chips))

    val all = library.favorites
    val selected = screen.folder
    val visible =
        if (selected == null) all
        else {
            val ids = manager.getItemIdsInFolder(selected).toSet()
            all.filter { it.key in ids }
        }
    if (all.isEmpty())
        note("فهرست شما خالی است", "با لمس قلب روی پوستر، فیلم‌ها و سریال‌ها را اینجا نگه دارید.")
    else if (visible.isEmpty())
        note(
            "این پوشه خالی است",
            "با دکمهٔ «فهرست من» روی فیلم‌ها و سریال‌ها، آن‌ها را به این پوشه اضافه کنید.",
        )
    else grid(visible)
}

fun MainActivity.resume(r: Resume) {
    val i = r.item
    if (i.parent <= 0) {
        play(listOf(i))
        return
    }
    val s = screen
    cloud.catalog.request(Request(Kind.SEASONS, i.parent)) { result ->
        if (screen !== s || isDestroyed) return@request
        val base = i.key.substringBefore(":episode:")
        val f =
            Film.read(
                JSONObject()
                    .put("id", i.parent)
                    .put("type", base.substringBefore(':'))
                    .put("title", "Series")
                    .put("description", "نام فارسی: " + i.title.substringBefore(" · "))
                    .put("cover", i.art)
            )
        val list =
            if (f != null) queue(f, result.getOrNull()?.seasons.orEmpty()).toMutableList()
            else mutableListOf()
        val at = list.indexOfFirst { it.key == i.key }
        if (at < 0) play(listOf(i))
        else {
            list[at] =
                list[at].copy(
                    selected =
                        list[at]
                            .links
                            .indexOfFirst { it.quality == i.source?.quality }
                            .coerceAtLeast(0)
                )
            play(list, at)
        }
    }
}

fun MainActivity.history() {
    if (library.history.isEmpty()) {
        note("هنوز چیزی تماشا نکرده‌اید")
        return
    }
    actions(
        btn("پاک کردن تاریخچه", Icon.Trash) {
            confirm("تاریخچه و موقعیت پخش پاک شود؟") {
                library.history.clear()
                library.saveHistory()
                draw()
            }
        }
    )
    library.history.forEach { r ->
        val row = row().apply { pad(gap, 5) }
        val box =
            col().apply {
                pad(14, 11)
                contentDescription = r.item.title
                tag = "resume:${r.item.key}"
            }
        box.add(label(r.item.title, 16, ink, true, 2))
        box.add(label("${clock(r.position)}  /  ${clock(r.duration)}", 13, muted))
        box.add(progressBar(r.percent), MATCH, dp(6))
        focus(box, panel, 10, 1.012f) { resume(r) }
        val del =
            btn("حذف از تاریخچه", Icon.Close, Skin.Bare, true) {
                library.history.remove(r)
                library.saveHistory()
                draw()
            }
        row.add(box, 0, WRAP, 1f)
        row.add(del, WRAP)
        body.add(row)
        band(box, del)
    }
}

fun MainActivity.direct() {
    sheet("پخش فایل یا لینک") { d ->
        val url = input("", "نشانی مستقیم ویدیو")
        url.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        add(url)
        space(10)
        fun useUrl(open: (String) -> Unit) {
            val s = url.text.toString().trim()
            if (!web(s)) {
                url.error = "نشانی معتبر وارد کنید"
                return
            }
            d.dismiss()
            open(s)
        }
        add(
            btn("پخش در برنامه", Icon.Play, Skin.Red) {
                useUrl {
                    play(
                        listOf(
                            Item(
                                "url:$it",
                                Uri.parse(it).lastPathSegment ?: "پخش مستقیم",
                                listOf(Source(it)),
                            )
                        )
                    )
                }
            }
        )
        space(8)
        add(btn("باز کردن در VLC", Icon.External) { useUrl { vlc(it, "OSHub Flix") } })
        space(8)
        add(
            btn("دانلود لینک مستقیم", Icon.Download) {
                useUrl { download(Uri.parse(it).lastPathSegment ?: "OSHub Flix", Source(it)) }
            }
        )
        space(8)
        option(d, "انتخاب فایل از دستگاه", Icon.Folder) { pick(1, "video/*") }
    }
}

fun MainActivity.pick(code: Int, mime: String, name: String? = null) {
    val intent =
        Intent(if (name == null) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mime)
    if (name != null) intent.putExtra(Intent.EXTRA_TITLE, name)
    try {
        startActivityForResult(intent, code)
    } catch (_: Exception) {
        say("انتخاب فایل روی این دستگاه در دسترس نیست")
    }
}

fun MainActivity.picked(code: Int, uri: Uri) {
    if (uri.scheme != "content") {
        say("نشانی فایل معتبر نیست")
        return
    }
    if (code == 1) {
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name =
            runCatching {
                    contentResolver.query(uri, arrayOf("_display_name"), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }
                .getOrNull() ?: "ویدیوی محلی"
        play(listOf(Item("file:$uri", name, emptyList(), local = uri.toString())))
        return
    }
    val job = exportJob
    val text = exportText
    cloud.io.execute {
        val result = runCatching {
            if (code == 2) {
                val raw =
                    checkNotNull(contentResolver.openInputStream(uri))
                        .use { it.bounded(16_000_000) }
                        .toString(Charsets.UTF_8)
                        .trim()
                val array =
                    if (raw.startsWith("{")) JSONObject(raw).getJSONArray("favorites")
                    else JSONArray(raw)
                films(array)
            } else {
                checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { out ->
                    if (code == 4)
                        checkNotNull(job).file.inputStream().use { it.copyTo(out, 65536) }
                    else out.write(text.toByteArray())
                }
                null
            }
        }
        cloud.main.post {
            if (!isDestroyed)
                result
                    .onSuccess { records ->
                        if (records != null) {
                            val count = library.merge(records)
                            val manager = watchFolders
                            records.forEach { film ->
                                if (manager.getFolderIdsForItem(film.key).isEmpty())
                                    manager.addItemToFolder(
                                        WatchlistFolderManager.DEFAULT_FOLDER_ID,
                                        film.key,
                                    )
                            }
                            draw()
                            say("$count مورد اضافه شد")
                        } else say("فایل ذخیره شد")
                    }
                    .onFailure { say("خواندن یا ذخیرهٔ فایل انجام نشد") }
        }
    }
}

fun MainActivity.download(title: String, src: Source) {
    if (!src.direct) {
        say("این منبع فقط برای پخش آنلاین است")
        return
    }
    sheet("روش دانلود") { d ->
        option(d, "دانلود با برنامه (داخلی)", Icon.Download) { downloadInApp(title, src) }
        option(d, "ارسال به 1DM / ADM / کست / MX Player", Icon.External) {
            this@download.track(
                ExternalToolsHelper.showExternalOptionsDialog(this@download, src.url, title)
            )
        }
        option(d, "دانلود با IDM", Icon.External) {
            externalDownload(title, src, "برنامهٔ IDM در دسترس نیست") { openIdm(src.url) }
        }
        option(d, "دانلود با Gopeed", Icon.External) {
            externalDownload(title, src, "برنامهٔ Gopeed در دسترس نیست") { openGopeed(src.url) }
        }
        option(d, "دانلود با AB Download Manager", Icon.External) {
            externalDownload(title, src, "برنامهٔ AB Download Manager در دسترس نیست") {
                openAbDownloadManager(src.url)
            }
        }
    }
}

private fun MainActivity.externalDownload(
    title: String,
    src: Source,
    missing: String,
    open: () -> Boolean,
) {
    if (open()) return
    sheet(missing) { f ->
        option(f, "کپی لینک", Icon.Copy) { copy(src.url) }
        option(f, "دانلود در برنامه", Icon.Download) { downloadInApp(title, src) }
    }
}

private fun MainActivity.openIdm(url: String): Boolean {
    if (!web(url)) return false
    val packages =
        listOf("idm.app", "com.dv.adm", "com.dv.adm.pay", "com.dv.get", "com.dv.adm.old")
    for (pkg in packages)
        if (launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg))) return true
    return launch(Intent(Intent.ACTION_VIEW, Uri.parse("adm://$url")))
}

private fun MainActivity.openGopeed(url: String): Boolean {
    if (!web(url)) return false
    return launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.gopeed.gopeed"))
}

private fun MainActivity.openAbDownloadManager(url: String): Boolean {
    if (!web(url)) return false
    for (pkg in listOf("com.abdownloadmanager", "com.abdownloadmanager.debug")) {
        val intent =
            Intent(Intent.ACTION_SEND)
                .setPackage(pkg)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, url)
        if (launch(intent)) return true
    }
    return false
}

private fun MainActivity.downloadInApp(title: String, src: Source) {
    // فقط وقتی کاربر خودش دانلود داخلی را شروع می‌کند، تنظیم «فقط با Wi-Fi» بررسی می‌شود.
    if (!ExternalToolsHelper.canStartDownload(this)) return
    val ext = videoExtension(src.url)
    sheet("نام فایل دانلود") { d ->
        val name = input(safeName("$title ${src.quality}").take(100).trim() + ".$ext", "نام فایل")
        add(name)
        space(10)
        add(
            btn("افزودن به صف", Icon.Download, Skin.Red) {
                val error = cloud.transfers.enqueue(title, src, name.text.toString())
                if (error != null) name.error = error
                else {
                    d.dismiss()
                    say("«$title» به صف دانلود اضافه شد")
                    if (
                        Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0
                    )
                        requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 78)
                }
            }
        )
    }
}

fun MainActivity.downloads() {
    val t = cloud.transfers
    val s = screen
    searchBar("عنوان یا نام فایل") {
        s.term = it
        draw()
    }
    actions(
        btn(s.filter?.title ?: "همه", Icon.Settings) {
            sheet("وضعیت دانلود") { d ->
                option(d, "همه", active = s.filter == null) {
                    s.filter = null
                    draw()
                }
                listOf(Status.RUN, Status.PAUSE, Status.WAIT, Status.DONE, Status.ERROR).forEach {
                    state ->
                    option(d, state.title, active = s.filter == state) {
                        s.filter = state
                        draw()
                    }
                }
            }
        },
        btn("توقف همه", Icon.Pause) { t.pause(null) },
        btn("ادامهٔ همه", Icon.Play) { t.resume(null) },
    )
    val jobs =
        t.jobs.filter {
            (s.filter == null || s.filter == it.state) &&
                (it.title.contains(s.term, true) || it.file.name.contains(s.term, true))
        }
    if (jobs.isEmpty())
        note("دانلودی برای نمایش نیست", "از بخش کیفیت، فایل دلخواه را به صف اضافه کنید.")
    jobs.forEach { j ->
        val line = row().apply { pad(gap, 5) }
        val box =
            col().apply {
                pad(12)
                tag = "job:${j.id}"
                contentDescription = j.title
            }
        box.add(label(j.title, 16, ink, true, 2))
        box.add(label(j.file.name, 12, muted))
        val info = label(j.summary(), 13, muted, lines = 3)
        box.add(info)
        val bar = progressBar(j.progress)
        box.add(bar, MATCH, dp(8))
        progress[j] = info to bar
        fun options() {
            sheet(j.title) { d ->
                if (j.state == Status.DONE) {
                    option(d, "پخش", Icon.Play, true) { play(listOf(j.item(cloud))) }
                    option(d, "پخش در VLC", Icon.External) { vlc(j.item(cloud).address, j.title) }
                    option(d, "ذخیرهٔ یک نسخه در پوشهٔ دلخواه", Icon.Folder) {
                        exportJob = j
                        pick(4, "video/*", j.file.name)
                    }
                    option(d, "حذف از فهرست و نگه‌داشتن فایل", Icon.Close) {
                        confirm("فایل در پوشهٔ برنامه باقی می‌ماند. از فهرست حذف شود؟") {
                            t.remove(j, false)
                        }
                    }
                } else if (j.state == Status.RUN || j.state == Status.WAIT)
                    option(d, "توقف", Icon.Pause) { t.pause(j) }
                else if (!j.busy)
                    option(d, if (j.state == Status.ERROR) "تلاش دوباره" else "ادامه", Icon.Play) {
                        t.resume(j)
                    }
                option(d, "پاک کردن فایل", Icon.Trash) {
                    confirm("فایل «${j.file.name}» برای همیشه حذف شود؟") {
                        if (!t.remove(j, true)) say("حذف فایل انجام نشد")
                    }
                }
            }
        }
        focus(box, panel, 12, 1.012f) { options() }
        val action = btn("گزینه‌های دانلود", Icon.More, Skin.Bare, true) { options() }
        line.add(box, 0, WRAP, 1f)
        line.add(action, WRAP)
        body.add(line)
        band(box, action)
    }
    val known = t.jobs.map { it.file.name }.toSet()
    val retained =
        t.dir
            .listFiles()
            ?.filter { it.isFile && !it.name.startsWith(".") && it.name !in known }
            .orEmpty()
    if (retained.isNotEmpty())
        actions(
            btn("فایل‌های نگه‌داشته‌شده", Icon.Folder) {
                sheet("پوشهٔ برنامه") { d ->
                    retained.forEach { file ->
                        option(d, file.name, Icon.Play) {
                            play(
                                listOf(
                                    Job("kept-" + file.name, file.name, "", "", file, Status.DONE)
                                        .item(cloud)
                                )
                            )
                        }
                    }
                }
            }
        )
}

fun MainActivity.settings() {
    fun setting(title: String, value: String, icon: Icon, action: () -> Unit) {
        val line =
            row().apply {
                pad(16, 14)
                contentDescription = title
            }
        val titleView = label(title, 15, ink, true, 2).apply { mark(this, icon, muted) }
        line.add(titleView, 0, WRAP, 1f)
        line.add(label(value, 14, accent, true), WRAP)
        focus(line, panel, 11, 1.01f, action)
        body.add(
            col().apply {
                pad(gap, 4)
                add(line)
            }
        )
        band(line)
    }
    fun toggle(key: String, title: String, icon: Icon) {
        val current = prefs.getBoolean(key, true)
        setting(title, if (current) "روشن" else "خاموش", icon) {
            prefs.edit().putBoolean(key, !current).apply()
            draw()
        }
    }
    section("نمایش")
    val themes = mapOf("dark" to "تیره", "light" to "روشن", "system" to "دستگاه")
    val theme = prefs.getString("theme", "dark")
    setting("ظاهر برنامه", themes[theme].orEmpty(), Icon.Settings) {
        sheet("ظاهر برنامه") { d ->
            themes.forEach { (k, v) ->
                option(d, v, active = theme == k) {
                    prefs.edit().putString("theme", k).apply()
                    draw()
                }
            }
        }
    }
    section("پخش و عملکرد")
    toggle("resume", "ادامه از آخرین موقعیت", Icon.History)
    toggle("autoplay", "پخش خودکار قسمت بعدی", Icon.Next)
    toggle("fullscreen", "شروع تمام‌صفحه", Icon.Expand)
    toggle("hardware", "اولویت رمزگشایی سخت‌افزاری", Icon.Films)
    val max = prefs.getInt("height", 0)
    setting("حد کیفیت تطبیقی", if (max == 0) "خودکار" else "${max}p", Icon.Series) {
        sheet("حد کیفیت در پخش تطبیقی") { d ->
            listOf(0, 480, 720, 1080, 2160).forEach {
                option(d, if (it == 0) "خودکار" else "${it}p", active = max == it) {
                    prefs.edit().putInt("height", it).apply()
                    draw()
                }
            }
        }
    }
    setting("رنگ و اندازهٔ زیرنویس", "تنظیم", Icon.CC) { subtitleStyle(update = {}) }
    section("دانلود و ابزارهای بیرونی")
    setting(
        "دانلود فقط با Wi-Fi",
        if (ExternalToolsHelper.isWifiOnlyEnabled(this)) "روشن" else "خاموش",
        Icon.Globe,
    ) {
        ExternalToolsHelper.setWifiOnlyEnabled(this, !ExternalToolsHelper.isWifiOnlyEnabled(this))
        draw()
    }
    section("پشتیبان‌گیری فهرست من")
    setting("پشتیبان‌گیری از پوشه‌ها", "کپی کد", Icon.Copy) {
        OshubBackupManager.exportBackupToClipboard(this)
    }
    setting("بازیابی پوشه‌ها از کد", "چسباندن کد", Icon.Refresh) {
        track(
            OshubBackupManager.showRestoreDialog(this) {
                draw(false)
                say("پوشه‌های فهرست من بازیابی شدند")
            }
        )
    }
    section("اتصال به فهرست")
    val config = cloud.config()
    setting("سرور و شناسه", if (config.root.isEmpty()) "اصلی" else "سفارشی", Icon.Globe) {
        sheet("اتصال به فهرست") { d ->
            val root = input(config.root, "آدرس سرویس، خالی برای سرور اصلی")
            val key =
                input(config.key, "شناسهٔ اختیاری").apply {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
            val mirror =
                CheckBox(this@settings).apply {
                    rtl()
                    text = "استفاده از سرورهای جایگزین اصلی"
                    setTextColor(ink)
                    isChecked = config.mirrors
                    typeface = cloud.book
                }
            add(root)
            space(10)
            add(key)
            add(mirror)
            add(label("با آدرس یا شناسهٔ شخصی، سرور جایگزین غیرفعال است.", 13, muted, lines = 3))
            space(8)
            add(
                btn("ذخیره و اتصال دوباره", Icon.Refresh, Skin.Red) {
                    val c =
                        Connection(
                            root.text.toString().trim(),
                            key.text.toString().trim(),
                            mirror.isChecked,
                        )
                    if (!c.valid()) root.error = "نشانی معتبر وارد کنید"
                    else {
                        prefs
                            .edit()
                            .putString("root", c.root)
                            .putString("key", c.key)
                            .putBoolean("mirrors", c.mirrors)
                            .apply()
                        cloud.reconnect()
                        genres = emptyList()
                        stack.clear()
                        stack.add(Screen(Tab.HOME))
                        d.dismiss()
                        load()
                        fetchGenres()
                    }
                }
            )
        }
    }
    section("ارتباط با توسعه‌دهنده")
    setting("تلگرام", "@oshub_ir", Icon.External) { browse("https://t.me/oshub_ir") }
    section("راهنما و درباره")
    setting("راهنمای کنترل تلویزیون", "", Icon.Info) {
        sheet("کنترل تلویزیون") { d ->
            add(
                label(
                    "در ابتدای هر ردیف با راست به منو و با چپ به محتوا برگردید. انتخاب را روی پوستر نگه دارید تا به فهرست اضافه شود.\n\nهنگام پخش با انتخاب، پخش را متوقف یا ادامه دهید. در حالت مخفی، چپ و راست ده ثانیه جابه‌جا می‌شوند. با پایین کنترل‌ها را ببینید. بازگشت ابتدا کنترل‌ها و سپس پخش را می‌بندد.",
                    15,
                    ink,
                    lines = 20,
                )
            )
            space(8)
            option(d, "متوجه شدم", Icon.Check) {}
        }
    }
    setting("بررسی به‌روزرسانی", BuildConfig.VERSION_NAME.persianDigits(), Icon.Refresh) {
        checkForUpdate()
    }
    note(
        "OSHub Flix   ·   ${BuildConfig.VERSION_NAME.persianDigits()}",
        "ساختهٔ OSHub   •   اندروید و تلویزیون\nقلم وزیرمتن   •   پخش با مدیا ۳",
    )
}
