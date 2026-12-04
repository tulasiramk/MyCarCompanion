package com.carcoststats.app.data.catalogue

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import com.carcoststats.app.data.model.ExpenseCategory

data class CustomCatalogueItem(
    val id: String,
    val name: String,
    val mainCategory: CatalogueMainCategory,
    val subcategory: String,
    val accountingClass: AccountingClassification,
    val legacyCategory: ExpenseCategory
) {
    fun toCatalogueItem() = CostCatalogueItem(
        id = id,
        name = name,
        mainCategory = mainCategory,
        subcategoryCode = CostCatalogue.subcategoriesFor(mainCategory).firstOrNull { it.label == subcategory }?.code.orEmpty(),
        subcategory = subcategory.ifBlank { name },
        accountingClass = accountingClass,
        legacyCategory = legacyCategory
    )
}

/**
 * Local offline persistence for catalogue favourites, recently used items, usage counts,
 * and user-created custom cost items.
 */
object CataloguePrefs {
    private const val KEY_FAVOURITES = "cat_favourites_v1"
    private const val KEY_RECENTS = "cat_recents_v1"
    private const val KEY_COUNTS = "cat_counts_v1"
    private const val KEY_CUSTOM = "cat_custom_items_v1"
    private const val MAX_RECENTS = 10

    fun getFavourites(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()

    fun toggleFavourite(prefs: SharedPreferences, itemId: String): Set<String> {
        val next = getFavourites(prefs).toMutableSet()
        if (!next.add(itemId)) next.remove(itemId)
        prefs.edit().putStringSet(KEY_FAVOURITES, next).apply()
        return next
    }

    fun getRecentIds(prefs: SharedPreferences): List<String> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    fun getUsageCounts(prefs: SharedPreferences): Map<String, Int> {
        val raw = prefs.getString(KEY_COUNTS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optInt(k, 0)) }
            }
        }.getOrDefault(emptyMap())
    }

    fun recordUse(prefs: SharedPreferences, itemId: String) {
        if (itemId.isBlank()) return
        val recents = (listOf(itemId) + getRecentIds(prefs).filter { it != itemId }).take(MAX_RECENTS)
        val counts = getUsageCounts(prefs).toMutableMap()
        counts[itemId] = (counts[itemId] ?: 0) + 1
        val countsObj = JSONObject().apply { counts.forEach { (k, v) -> put(k, v) } }
        prefs.edit()
            .putString(KEY_RECENTS, JSONArray(recents).toString())
            .putString(KEY_COUNTS, countsObj.toString())
            .apply()
    }

    fun getCustomItems(prefs: SharedPreferences): List<CustomCatalogueItem> {
        val raw = prefs.getString(KEY_CUSTOM, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val main = runCatching { CatalogueMainCategory.valueOf(o.optString("mainCategory")) }.getOrNull() ?: continue
                    val acc = runCatching { AccountingClassification.valueOf(o.optString("accountingClass")) }.getOrNull() ?: continue
                    val leg = runCatching { ExpenseCategory.valueOf(o.optString("legacyCategory")) }.getOrDefault(ExpenseCategory.OTHER)
                    val id = o.optString("id")
                    val name = o.optString("name")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        add(CustomCatalogueItem(id, name, main, o.optString("subcategory", name), acc, leg))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addCustomItem(prefs: SharedPreferences, item: CustomCatalogueItem): List<CustomCatalogueItem> {
        val existing = getCustomItems(prefs).filter { !it.name.equals(item.name, ignoreCase = true) }
        val next = existing + item
        val arr = JSONArray().apply {
            next.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("mainCategory", c.mainCategory.name)
                    put("subcategory", c.subcategory)
                    put("accountingClass", c.accountingClass.name)
                    put("legacyCategory", c.legacyCategory.name)
                })
            }
        }
        prefs.edit().putString(KEY_CUSTOM, arr.toString()).apply()
        return next
    }
}
