package com.example.campussystem.Data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

data class ItemReport(
    val id: String,
    val ownerId: String,
    val ownerName: String,
    val ownerEmail: String = "",
    val kind: String,
    val itemName: String,
    val category: String,
    val location: String,
    val happenedOn: String,
    val description: String,
    val status: String = "active",
    val hasPhoto: Boolean,
    val photo: ByteArray? = null,
    val createdAt: String,
    val bookingUserId: String? = null
)

data class ItemMatchNotification(
    val id: String,
    val lostReportId: String,
    val foundReportId: String,
    val lostItemName: String,
    val foundItemName: String,
    val isRead: Boolean,
    val createdAt: String,
    val matchedFields: List<String> = emptyList()
) {
    val matchLabel: String get() = when (matchedFields.size) {
        1 -> "Half match (1/3)"
        2 -> "Strong match (2/3)"
        3 -> "Full match (3/3)"
        else -> "Possible match"
    }
    val matchDescription: String get() =
        "Found item: $foundItemName\nLost report: $lostItemName" +
            if (matchedFields.isEmpty()) "" else "\nMatched: ${matchedFields.joinToString(", ")}."
}

data class SavedItem(
    val id: String,
    val itemName: String,
    val category: String,
    val location: String,
    val kind: String,
    val happenedOn: String,
    val description: String,
    val hasPhoto: Boolean,
    val note: String = "",
    val status: String = "active",
    val bookingUserId: String? = null
)

data class Appointment(
    val id: String,
    val reportId: String,
    val itemName: String,
    val location: String,
    val scheduledDate: String,
    val scheduledTime: String,
    val status: String = "Scheduled",
    val userName: String = "",
    val userEmail: String = "",
    val userId: String = ""
)

data class TimeSlotAvailability(
    val time: String,
    val maxCapacity: Int,
    val bookedCount: Int,
    val available: Boolean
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
                    isRead = it.getBoolean("is_read"),
                    createdAt = it.getString("created_at"),
                    matchedFields = it.optJSONArray("matched_fields")?.let { fields ->
                        (0 until fields.length()).map { index -> fields.getString(index) }
                    }.orEmpty()
                )
            }
        }
    }

    suspend fun markRead(id: String) {
        accounts.rpc("mark_item_notification_read", accounts.tokenBody().put("p_id", id))
    }

    suspend fun listSavedItems(): List<SavedItem> {
        val rows = JSONArray(accounts.rpc("list_saved_items", accounts.tokenBody()))
        return (0 until rows.length()).map { parseSavedItem(rows.getJSONObject(it)) }
    }

    suspend fun saveItemToWatchlist(reportId: String, note: String): SavedItem {
        val args = accounts.tokenBody()
            .put("p_report_id", reportId)
            .put("p_note", note)
        return parseSavedItem(JSONObject(accounts.rpc("save_item_to_watchlist", args)))
    }

    suspend fun updateSavedNote(reportId: String, note: String) {
        val args = accounts.tokenBody()
            .put("p_report_id", reportId)
            .put("p_note", note)
        accounts.rpc("update_saved_item_note", args)
    }

    suspend fun removeFromSaved(reportId: String) {
        val args = accounts.tokenBody().put("p_report_id", reportId)
        accounts.rpc("remove_from_saved_items", args)
    }

    suspend fun listAppointments(): List<Appointment> {
        val rows = JSONArray(accounts.rpc("list_appointments", accounts.tokenBody()))
        return (0 until rows.length()).map { parseAppointment(rows.getJSONObject(it)) }
    }

    suspend fun getSlotAvailability(date: String): List<TimeSlotAvailability> {
        val args = accounts.tokenBody().put("p_date", date)
        val rows = JSONArray(accounts.rpc("get_slot_availability", args))
        return (0 until rows.length()).map { i ->
            val obj = rows.getJSONObject(i)
            TimeSlotAvailability(
                time = obj.getString("time"),
                maxCapacity = obj.getInt("max_capacity"),
                bookedCount = obj.getInt("booked_count"),
                available = obj.getBoolean("available")
            )
        }
    }

    suspend fun scheduleAppointment(
        reportId: String, itemName: String, location: String, date: String, time: String
    ): Appointment {
        val args = accounts.tokenBody()
            .put("p_report_id", reportId)
            .put("p_item_name", itemName)
            .put("p_location", location)
            .put("p_scheduled_date", date)
            .put("p_scheduled_time", time)
        return parseAppointment(JSONObject(accounts.rpc("schedule_appointment", args)))
    }

    suspend fun rescheduleAppointment(
        appointmentId: String, newDate: String, newTime: String
    ): Appointment {
        val args = accounts.tokenBody()
            .put("p_appointment_id", appointmentId)
            .put("p_new_date", newDate)
            .put("p_new_time", newTime)
        return parseAppointment(JSONObject(accounts.rpc("reschedule_appointment", args)))
    }

    suspend fun cancelAppointment(appointmentId: String): Appointment {
        val args = accounts.tokenBody().put("p_appointment_id", appointmentId)
        return parseAppointment(JSONObject(accounts.rpc("cancel_appointment", args)))
    }

    suspend fun confirmAppointment(appointmentId: String): Appointment {
        val args = accounts.tokenBody().put("p_appointment_id", appointmentId)
        return parseAppointment(JSONObject(accounts.rpc("confirm_appointment", args)))
    }

    private fun parseSavedItem(row: JSONObject): SavedItem = SavedItem(
        id = row.getString("id"),
        itemName = row.getString("item_name"),
        category = row.getString("category"),
        location = row.getString("location"),
        kind = row.getString("kind"),
        happenedOn = row.getString("happened_on"),
        description = row.optString("description", ""),
        hasPhoto = row.optBoolean("has_photo", false),
        note = row.optString("note", ""),
        status = row.optString("status", "active"),
        bookingUserId = row.optString("booking_user_id").takeIf { !row.isNull("booking_user_id") && it.isNotBlank() }
    )

    private fun parseAppointment(row: JSONObject): Appointment = Appointment(
        id = row.getString("id"),
        reportId = row.getString("report_id"),
        itemName = row.getString("item_name"),
        location = row.getString("location"),
        scheduledDate = row.getString("scheduled_date"),
        scheduledTime = row.getString("scheduled_time"),
        status = row.optString("status", "Scheduled"),
        userName = row.optString("user_name", ""),
        userEmail = row.optString("user_email", ""),
        userId = row.optString("user_id", "")
    )

    private fun parseReport(row: JSONObject): ItemReport {
        val photo = row.optString("photo_base64")
            .takeIf { !row.isNull("photo_base64") && it.isNotEmpty() }
            ?.let { Base64.decode(it, Base64.DEFAULT) }
        return ItemReport(
            id = row.getString("id"),
            ownerId = row.getString("owner_id"),
            ownerName = row.getString("owner_name"),
            ownerEmail = row.optString("owner_email", ""),
            kind = row.getString("kind"),
            itemName = row.getString("item_name"),
            category = row.getString("category"),
            location = row.getString("location"),
            happenedOn = row.getString("happened_on"),
            description = row.getString("description"),
            hasPhoto = row.getBoolean("has_photo"),
            photo = photo,
            createdAt = row.getString("created_at"),
            status = row.optString("status", "active"),
            bookingUserId = row.optString("booking_user_id").takeIf { !row.isNull("booking_user_id") && it.isNotBlank() }
        )
    }
}
