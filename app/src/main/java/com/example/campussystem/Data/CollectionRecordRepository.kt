package com.example.campussystem.Data

import org.json.JSONArray
import org.json.JSONObject

data class CollectionRecord(
    val id: String,
    val reportId: String,
    val itemName: String,
    val category: String,
    val location: String,
    val collectorName: String,
    val collectorEmail: String,
    val collectorPhone: String = "",
    val notes: String = "",
    val adminName: String = "",
    val collectedAt: String
)

object CollectionRecordRepository {
    private val accounts = RegisteredAccountRepository
    private val localCollectionRecords = mutableListOf<CollectionRecord>()

    suspend fun listCollectionRecords(): List<CollectionRecord> {
        val remote = runCatching {
            val rows = JSONArray(accounts.rpc("list_collection_records", accounts.tokenBody()))
            (0 until rows.length()).map { parseCollectionRecord(rows.getJSONObject(it)) }
        }.getOrNull()

        val rawList = remote ?: localCollectionRecords.toList()

        // Dynamically resolve updated item name/category/location from ItemReportRepository
        return rawList.map { record ->
            val report = runCatching { ItemReportRepository.get(record.reportId) }.getOrNull()
            if (report != null && report.itemName.isNotBlank() && report.itemName != record.itemName) {
                record.copy(
                    itemName = report.itemName,
                    category = report.category,
                    location = report.location
                )
            } else {
                record
            }
        }
    }

    suspend fun createCollectionRecord(
        reportId: String,
        collectorName: String,
        collectorEmail: String,
        collectorPhone: String,
        notes: String
    ): CollectionRecord {
        val args = accounts.tokenBody()
            .put("p_report_id", reportId)
            .put("p_collector_name", collectorName)
            .put("p_collector_email", collectorEmail)
            .put("p_collector_phone", collectorPhone)
            .put("p_notes", notes)

        val remote = runCatching {
            val res = JSONObject(accounts.rpc("create_collection_record", args))
            parseCollectionRecord(res)
        }.getOrNull()

        if (remote != null) {
            return remote
        }

        val report = runCatching { ItemReportRepository.get(reportId) }.getOrNull()
        val nowStr = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

        val localRecord = CollectionRecord(
            id = java.util.UUID.randomUUID().toString(),
            reportId = reportId,
            itemName = report?.itemName ?: "Found Item",
            category = report?.category ?: "General",
            location = report?.location ?: "Counter",
            collectorName = collectorName,
            collectorEmail = collectorEmail,
            collectorPhone = collectorPhone,
            notes = notes,
            adminName = "Admin",
            collectedAt = nowStr
        )
        localCollectionRecords.add(0, localRecord)
        return localRecord
    }

    suspend fun updateCollectionRecord(
        recordId: String,
        collectorName: String,
        collectorEmail: String,
        collectorPhone: String,
        notes: String
    ): CollectionRecord {
        val args = accounts.tokenBody()
            .put("p_record_id", recordId)
            .put("p_collector_name", collectorName)
            .put("p_collector_email", collectorEmail)
            .put("p_collector_phone", collectorPhone)
            .put("p_notes", notes)

        val remote = runCatching {
            val res = JSONObject(accounts.rpc("update_collection_record", args))
            parseCollectionRecord(res)
        }.getOrNull()

        if (remote != null) {
            val idx = localCollectionRecords.indexOfFirst { it.id == recordId }
            if (idx != -1) localCollectionRecords[idx] = remote
            return remote
        }

        val idx = localCollectionRecords.indexOfFirst { it.id == recordId }
        if (idx != -1) {
            val old = localCollectionRecords[idx]
            val updated = old.copy(
                collectorName = collectorName,
                collectorEmail = collectorEmail,
                collectorPhone = collectorPhone,
                notes = notes
            )
            localCollectionRecords[idx] = updated
            return updated
        }
        error("Collection record not found.")
    }

    suspend fun deleteCollectionRecord(recordId: String) {
        val args = accounts.tokenBody().put("p_record_id", recordId)
        runCatching {
            accounts.rpc("delete_collection_record", args)
        }
        localCollectionRecords.removeIf { it.id == recordId }
    }

    private fun parseCollectionRecord(row: JSONObject): CollectionRecord = CollectionRecord(
        id = row.getString("id"),
        reportId = row.getString("report_id"),
        itemName = row.getString("item_name"),
        category = row.optString("category", ""),
        location = row.optString("location", ""),
        collectorName = row.getString("collector_name"),
        collectorEmail = row.getString("collector_email"),
        collectorPhone = row.optString("collector_phone", ""),
        notes = row.optString("notes", ""),
        adminName = row.optString("admin_name", "Admin"),
        collectedAt = row.optString("collected_at", "")
    )
}

