package com.example.campussystem.Data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

data class ItemReport(
    val id: String,
    val ownerId: String,
    val ownerName: String,
    val kind: String,
    val itemName: String,
    val category: String,
    val location: String,
    val happenedOn: String,
    val description: String,
    val hasPhoto: Boolean,
    val photo: ByteArray? = null,
    val createdAt: String
)

data class ItemMatchNotification(
    val id: String,
    val lostReportId: String,
    val foundReportId: String,
    val lostItemName: String,
    val foundItemName: String,
    val isRead: Boolean
)

object ItemReportRepository {
    private val accounts = RegisteredAccountRepository

    suspend fun list(kind: String? = null): List<ItemReport> {
        val args = accounts.tokenBody().put("p_kind", kind ?: JSONObject.NULL)
        val rows = JSONArray(accounts.rpc("list_item_reports", args))
        return (0 until rows.length()).map { parseReport(rows.getJSONObject(it)) }
    }

    suspend fun get(id: String): ItemReport = parseReport(JSONObject(accounts.rpc(
        "get_item_report", accounts.tokenBody().put("p_id", id)
    )))

    suspend fun save(
        id: String?, kind: String, itemName: String, category: String,
        location: String, happenedOn: String, description: String, photo: ByteArray?
    ): ItemReport {
        val args = accounts.tokenBody()
            .put("p_id", id ?: JSONObject.NULL)
            .put("p_kind", kind)
            .put("p_item_name", itemName)
            .put("p_category", category)
            .put("p_location", location)
            .put("p_happened_on", happenedOn)
            .put("p_description", description)
            .put("p_photo_base64", photo?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                ?: JSONObject.NULL)
        return parseReport(JSONObject(accounts.rpc("save_item_report", args)))
    }

    suspend fun delete(id: String) {
        accounts.rpc("delete_item_report", accounts.tokenBody().put("p_id", id))
    }

    suspend fun notifications(): List<ItemMatchNotification> {
        val rows = JSONArray(accounts.rpc("list_item_notifications", accounts.tokenBody()))
        return (0 until rows.length()).map { row ->
            rows.getJSONObject(row).let {
                ItemMatchNotification(
                    id = it.getString("id"),
                    lostReportId = it.getString("lost_report_id"),
                    foundReportId = it.getString("found_report_id"),
                    lostItemName = it.getString("lost_item_name"),
                    foundItemName = it.getString("found_item_name"),
                    isRead = it.getBoolean("is_read")
                )
            }
        }
    }

    suspend fun markRead(id: String) {
        accounts.rpc("mark_item_notification_read", accounts.tokenBody().put("p_id", id))
    }

    private fun parseReport(row: JSONObject): ItemReport {
        val photo = row.optString("photo_base64")
            .takeIf { !row.isNull("photo_base64") && it.isNotEmpty() }
            ?.let { Base64.decode(it, Base64.DEFAULT) }
        return ItemReport(
            id = row.getString("id"),
            ownerId = row.getString("owner_id"),
            ownerName = row.getString("owner_name"),
            kind = row.getString("kind"),
            itemName = row.getString("item_name"),
            category = row.getString("category"),
            location = row.getString("location"),
            happenedOn = row.getString("happened_on"),
            description = row.getString("description"),
            hasPhoto = row.getBoolean("has_photo"),
            photo = photo,
            createdAt = row.getString("created_at")
        )
    }
}
