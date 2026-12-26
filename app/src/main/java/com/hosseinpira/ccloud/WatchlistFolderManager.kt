package com.hosseinpira.ccloud

import android.content.Context
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** یک پوشه در «فهرست من»؛ itemIds همان کلید فیلم/سریال است (مثل «movie:12» یا «serie:7»). */
data class WatchlistFolder(
    val id: String,
    var name: String,
    val itemIds: MutableList<String> = mutableListOf(),
)

/**
 * نگه‌داری پوشه‌های «فهرست من» در SharedPreferences مستقل («oshub_watchlist_folders» / «folders_json»).
 * فهرست علاقه‌مندی‌های قبلی برنامه در همان مخزن «library» دست‌نخورده می‌ماند؛ اگر پوشه‌ای وجود نداشته باشد،
 * پوشهٔ پیش‌فرض «علاقه‌مندی‌ها» ساخته و با کلید علاقه‌مندی‌های موجود پر می‌شود تا هیچ موردی از دست نرود.
 */
class WatchlistFolderManager(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    private val libraryPrefs =
        context.applicationContext.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun getFolders(): MutableList<WatchlistFolder> = load()

    fun createFolder(name: String): WatchlistFolder {
        val folders = load()
        val base = name.trim().ifEmpty { "پوشهٔ جدید" }
        var title = base
        var index = 2
        while (folders.any { it.name == title }) {
            title = "$base $index"
            index++
        }
        val folder =
            WatchlistFolder("folder-" + UUID.randomUUID().toString().take(8), title, mutableListOf())
        folders.add(folder)
        save(folders)
        return folder
    }

    fun deleteFolder(folderId: String): Boolean {
        val folders = load()
        val removed = folders.removeAll { it.id == folderId }
        if (!removed) return false
        if (folders.isEmpty()) seed() else save(folders)
        return true
    }

    fun renameFolder(folderId: String, newName: String): Boolean {
        val name = newName.trim()
        if (name.isEmpty()) return false
        val folders = load()
        val folder = folders.firstOrNull { it.id == folderId } ?: return false
        if (folder.name == name) return false
        folder.name = name
        save(folders)
        return true
    }

    fun addItemToFolder(folderId: String, itemId: String): Boolean {
        if (itemId.isBlank()) return false
        val folders = load()
        val folder = folders.firstOrNull { it.id == folderId } ?: return false
        if (itemId in folder.itemIds) return false
        folder.itemIds.add(0, itemId)
        save(folders)
        return true
    }

    fun removeItemFromFolder(folderId: String, itemId: String): Boolean {
        val folders = load()
        val folder = folders.firstOrNull { it.id == folderId } ?: return false
        if (!folder.itemIds.remove(itemId)) return false
        save(folders)
        return true
    }

    fun isItemInFolder(folderId: String, itemId: String): Boolean =
        getItemIdsInFolder(folderId).contains(itemId)

    fun getItemIdsInFolder(folderId: String): List<String> =
        load().firstOrNull { it.id == folderId }?.itemIds?.toList().orEmpty()

    fun getFolderIdsForItem(itemId: String): List<String> =
        load().filter { itemId in it.itemIds }.map { it.id }

    /** افزودن مورد تازه‌علاقه‌مندشده به پوشهٔ پیش‌فرض، اگر هنوز در هیچ پوشه‌ای نیست. */
    fun ensureInDefaultFolder(itemId: String) {
        if (itemId.isBlank()) return
        val folders = load()
        if (folders.any { itemId in it.itemIds }) return
        val target = folders.firstOrNull { it.id == DEFAULT_FOLDER_ID } ?: folders.first()
        target.itemIds.add(0, itemId)
        save(folders)
    }

    /** حذف مورد از همهٔ پوشه‌ها (هنگام برداشتن قلب/حذف از فهرست من). */
    fun removeItemFromAllFolders(itemId: String) {
        val folders = load()
        var changed = false
        folders.forEach { if (it.itemIds.remove(itemId)) changed = true }
        if (changed) save(folders)
    }

    /** خالی کردن محتوای همهٔ پوشه‌ها (پاک کردن همهٔ علاقه‌مندی‌ها) بدون حذف خود پوشه‌ها. */
    fun clearAllItems() {
        val folders = load()
        var changed = false
        folders.forEach { if (it.itemIds.isNotEmpty()) { it.itemIds.clear(); changed = true } }
        if (changed) save(folders)
    }

    private fun load(): MutableList<WatchlistFolder> {
        val raw = prefs.getString(KEY, null)
        val folders =
            if (raw.isNullOrBlank()) mutableListOf()
            else
                runCatching {
                        JSONArray(raw)
                            .objects()
                            .mapNotNull { o ->
                                val id = o.txt("id")
                                val name = o.txt("name")
                                if (id.isBlank() || name.isBlank()) null
                                else {
                                    val items = mutableListOf<String>()
                                    o.optJSONArray("items")?.let { array ->
                                        for (i in 0 until array.length()) {
                                            val item = array.optString(i)
                                            if (item.isNotBlank() && item !in items) items.add(item)
                                        }
                                    }
                                    WatchlistFolder(id, name, items)
                                }
                            }
                            .toMutableList()
                    }
                    .getOrDefault(mutableListOf())
        if (folders.isNotEmpty()) return folders
        return mutableListOf(seed())
    }

    private fun seed(): WatchlistFolder {
        val folder =
            WatchlistFolder(DEFAULT_FOLDER_ID, DEFAULT_FOLDER_NAME, existingFavoriteKeys().toMutableList())
        save(mutableListOf(folder))
        return folder
    }

    // تنها خواندنِ مخزن علاقه‌مندی‌های قبلی برای انتقال بدون افت داده؛ چیزی در آن تغییر نمی‌دهیم.
    private fun existingFavoriteKeys(): List<String> =
        runCatching {
                JSONArray(libraryPrefs.getString("favorites", "[]"))
                    .objects()
                    .mapNotNull { o ->
                        val type = o.txt("type")
                        val id = o.optLong("id")
                        if (type.isBlank() || id <= 0) null else "$type:$id"
                    }
                    .distinct()
            }
            .getOrDefault(emptyList())

    private fun save(folders: List<WatchlistFolder>) {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(
                JSONObject()
                    .put("id", folder.id)
                    .put("name", folder.name)
                    .put("items", JSONArray(folder.itemIds))
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object {
        const val STORE = "oshub_watchlist_folders"
        const val KEY = "folders_json"
        const val DEFAULT_FOLDER_ID = "default"
        const val DEFAULT_FOLDER_NAME = "علاقه‌مندی‌ها"
    }
}
