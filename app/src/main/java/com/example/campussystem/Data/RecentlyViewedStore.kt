package com.example.campussystem.Data

import android.content.Context

object RecentlyViewedStore {
    private const val PREFS_NAME = "recently_viewed_items_prefs"

    fun recordView(context: Context, userId: String?, itemId: String) {
        if (userId.isNullOrBlank() || itemId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "views_$userId"
        val existing = prefs.getString(key, "") ?: ""
        val list = existing.split(",").filter { it.isNotBlank() }.toMutableList()
        list.remove(itemId)
        list.add(0, itemId)
        val truncated = list.take(3)
        prefs.edit().putString(key, truncated.joinToString(",")).apply()
    }

    fun getRecentIds(context: Context, userId: String?): List<String> {
        if (userId.isNullOrBlank()) return emptyList()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "views_$userId"
        val existing = prefs.getString(key, "") ?: ""
        return existing.split(",").filter { it.isNotBlank() }
    }
}
