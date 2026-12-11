package com.example.campussystem.ViewModel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campussystem.Data.Appointment
import com.example.campussystem.Data.CollectionRecord
import com.example.campussystem.Data.CollectionRecordRepository
import com.example.campussystem.Data.ItemMatchNotification
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.Data.ItemReportRepository
import com.example.campussystem.Data.RecentlyViewedStore
import com.example.campussystem.Data.SavedItem
import com.example.campussystem.Screen.HomeItem
import com.example.campussystem.Screen.getItemStatusInfo
import com.example.campussystem.Screen.isCollectedItemStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ItemReportUiState(
    val page: String = "list",
    val listFilter: String = "Lost",
    val reports: List<ItemReport> = emptyList(),
    val reportPhotos: Map<String, ByteArray> = emptyMap(),
    val photoLoadFinishedIds: Set<String> = emptySet(),
    val notifications: List<ItemMatchNotification> = emptyList(),
    val savedItems: List<SavedItem> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val collectionRecords: List<CollectionRecord> = emptyList(),
    val selected: ItemReport? = null,
    val draftKind: String = "lost",
    val draftPhoto: ByteArray? = null,
    val busy: Boolean = false,
    val savingReport: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val fromNotifications: Boolean = false,
    val recentlyViewedIds: List<String> = emptyList(),
    val recentlyViewedItems: List<HomeItem> = emptyList()
) {
    val unreadCount: Int get() = notifications.count { !it.isRead }
    val currentUserId: String? get() = com.example.campussystem.Data.RegisteredAccountRepository.currentId()
}

class ItemReportViewModel : ViewModel() {
    private val _state = MutableStateFlow(ItemReportUiState())
    val state = _state.asStateFlow()
    private val loadingPhotoIds = mutableSetOf<String>()

    fun refresh() = runTask(clearError = _state.value.page != "form") {
        refreshData()
    }

    fun clear() {
        loadingPhotoIds.clear()
        _state.value = ItemReportUiState()
    }

    fun loadReportPhotos(reports: List<ItemReport>) {
        reports.filter { it.hasPhoto }.forEach { report ->
            if (_state.value.reportPhotos.containsKey(report.id) ||
                _state.value.photoLoadFinishedIds.contains(report.id) ||
                !loadingPhotoIds.add(report.id)) return@forEach
            viewModelScope.launch {
                try {
                    val photo = ItemReportRepository.get(report.id).photo
                    if (photo != null && _state.value.reports.any { it.id == report.id }) {
                        _state.value = _state.value.copy(
                            reportPhotos = _state.value.reportPhotos + (report.id to photo)
                        )
                    }
                } catch (_: Exception) {
                    // Keep the no-photo placeholder if this image cannot be loaded.
                } finally {
                    loadingPhotoIds.remove(report.id)
                    _state.value = _state.value.copy(
                        photoLoadFinishedIds = _state.value.photoLoadFinishedIds + report.id
                    )
                    resolveRecentItems(_state.value.recentlyViewedIds)
                }
            }
        }
    }

    fun loadSavedItemPhotos(savedItems: List<SavedItem>) {
        savedItems.filter { it.hasPhoto }.forEach { item ->
            if (_state.value.reportPhotos.containsKey(item.id) ||
                _state.value.photoLoadFinishedIds.contains(item.id) ||
                !loadingPhotoIds.add(item.id)) return@forEach
            viewModelScope.launch {
                try {
                    val photo = ItemReportRepository.get(item.id).photo
                    if (photo != null && _state.value.savedItems.any { it.id == item.id }) {
                        _state.value = _state.value.copy(
                            reportPhotos = _state.value.reportPhotos + (item.id to photo)
                        )
                    }
                } catch (_: Exception) {
                    // Keep the no-photo placeholder if this image cannot be loaded.
                } finally {
                    loadingPhotoIds.remove(item.id)
                    _state.value = _state.value.copy(
                        photoLoadFinishedIds = _state.value.photoLoadFinishedIds + item.id
                    )
                    resolveRecentItems(_state.value.recentlyViewedIds)
                }
            }
        }
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(error = null, message = null)
    }

    fun setListFilter(filter: String) {
        if (filter == "Lost" || filter == "Found") {
            _state.value = _state.value.copy(listFilter = filter)
        }
    }

    fun showList() {
        _state.value = _state.value.copy(
            page = "list", selected = null, draftPhoto = null, error = null, fromNotifications = false
        )
        refresh()
    }

    fun newReport(kind: String) {
        _state.value = _state.value.copy(
            page = "form", selected = null, draftKind = kind, draftPhoto = null,
            error = null, message = null
        )
    }

    fun editReport() {
        val report = _state.value.selected ?: return
        _state.value = _state.value.copy(
            page = "form", draftKind = report.kind, draftPhoto = null,
            error = null, message = null
        )
    }

    fun showSelectedDetail() {
        if (_state.value.selected == null) return
        _state.value = _state.value.copy(
            page = "detail", draftPhoto = null, error = null, message = null
        )
    }

    fun setDraftPhoto(bytes: ByteArray) {
        _state.value = _state.value.copy(draftPhoto = bytes)
    }

    fun openReport(id: String) = runTask {
        val report = ItemReportRepository.get(id)
        _state.value = _state.value.copy(page = "detail", selected = report, fromNotifications = false)
    }

    fun showNotifications() = runTask {
        refreshData()
        _state.value = _state.value.copy(page = "notifications")
    }

    fun showNotificationsList() {
        _state.value = _state.value.copy(page = "list", selected = null, error = null, fromNotifications = false)
    }

    fun openMatch(notification: ItemMatchNotification) {
        _state.value = _state.value.copy(page = "list", selected = null, fromNotifications = false)
        runTask {
            val report = ItemReportRepository.get(notification.foundReportId)
            ItemReportRepository.markRead(notification.id)
            refreshData()
            _state.value = _state.value.copy(page = "detail", selected = report, fromNotifications = true)
        }
    }

    fun saveReport(
        kind: String, itemName: String, category: String,
        location: String, happenedOn: String, description: String, photo: ByteArray?
    ) = runTask(reportSave = true) {
        val editing = _state.value.selected?.takeIf { _state.value.page == "form" }
        val saved = ItemReportRepository.save(
            editing?.id, kind, itemName, category, location, happenedOn, description, photo
        )
        refreshData()
        val returnToList = editing == null
        _state.value = _state.value.copy(
            page = if (returnToList) "list" else "detail",
            selected = if (returnToList) null else ItemReportRepository.get(saved.id),
            draftPhoto = null,
            listFilter = if (editing == null) kind.replaceFirstChar { it.uppercase() }
                         else _state.value.listFilter,
            reportPhotos = if (photo == null) _state.value.reportPhotos
                           else _state.value.reportPhotos + (saved.id to photo),
            message = if (editing == null) "Report submitted successfully."
                      else "Report updated successfully."
        )
    }

    fun deleteReport() = runTask {
        val report = _state.value.selected ?: error("Select a report first.")
        ItemReportRepository.delete(report.id)
        refreshData()
        _state.value = _state.value.copy(
            page = "list", selected = null,
            reportPhotos = _state.value.reportPhotos - report.id,
            message = "Report deleted successfully."
        )
    }

    fun saveItemToWatchlist(report: ItemReport, note: String) = runTask {
        val saved = ItemReportRepository.saveItemToWatchlist(report.id, note)
        val existing = _state.value.savedItems.find { it.id == report.id }
        val updated = if (existing != null) {
            _state.value.savedItems.map { if (it.id == report.id) saved else it }
        } else {
            _state.value.savedItems + saved
        }
        _state.value = _state.value.copy(
            savedItems = updated,
            message = "Added to watchlist successfully"
        )
    }

    fun updateSavedNote(reportId: String, newNote: String) = runTask {
        runCatching { ItemReportRepository.updateSavedNote(reportId, newNote) }
        val updated = _state.value.savedItems.map {
            if (it.id == reportId) it.copy(note = newNote) else it
        }
        _state.value = _state.value.copy(
            savedItems = updated,
            message = "Watchlist updated successfully"
        )
    }

    fun removeFromSaved(reportId: String) = runTask {
        runCatching { ItemReportRepository.removeFromSaved(reportId) }
        val updated = _state.value.savedItems.filter { it.id != reportId }
        _state.value = _state.value.copy(
            savedItems = updated,
            message = "Removed from watchlist successfully"
        )
    }

    fun scheduleAppointment(reportId: String, itemName: String, location: String, date: String, time: String) = runTask {
        ItemReportRepository.scheduleAppointment(reportId, itemName, location, date, time)
        refreshData()
        val currentSelected = _state.value.selected
        val refreshedSelected = if (currentSelected != null && currentSelected.id == reportId) {
            runCatching { ItemReportRepository.get(reportId) }.getOrNull() ?: currentSelected.copy(status = "reserved")
        } else currentSelected
        _state.value = _state.value.copy(
            selected = refreshedSelected,
            message = "Appointment scheduled successfully."
        )
    }

    fun rescheduleAppointment(appointmentId: String, newDate: String, newTime: String) = runTask {
        val appt = ItemReportRepository.rescheduleAppointment(appointmentId, newDate, newTime)
        refreshData()
        val currentSelected = _state.value.selected
        val refreshedSelected = if (currentSelected != null && currentSelected.id == appt.reportId) {
            runCatching { ItemReportRepository.get(appt.reportId) }.getOrNull() ?: currentSelected.copy(status = "reserved")
        } else currentSelected
        _state.value = _state.value.copy(
            selected = refreshedSelected,
            message = "Appointment rescheduled successfully."
        )
    }

    fun cancelAppointment(appointmentId: String) = runTask {
        val appt = ItemReportRepository.cancelAppointment(appointmentId)
        refreshData()
        val currentSelected = _state.value.selected
        val refreshedSelected = if (currentSelected != null && currentSelected.id == appt.reportId) {
            runCatching { ItemReportRepository.get(appt.reportId) }.getOrNull() ?: currentSelected.copy(status = "Available")
        } else currentSelected
        _state.value = _state.value.copy(
            selected = refreshedSelected,
            message = "Appointment cancelled."
        )
    }

    fun confirmAppointment(appointmentId: String) = runTask {
        val appt = ItemReportRepository.confirmAppointment(appointmentId)
        refreshData()
        val currentSelected = _state.value.selected
        val refreshedSelected = if (currentSelected != null && currentSelected.id == appt.reportId) {
            val fetched = runCatching { ItemReportRepository.get(appt.reportId) }.getOrNull()
            val hasActiveAppts = _state.value.appointments.any { it.reportId == appt.reportId && (it.status.equals("Scheduled", ignoreCase = true) || it.status.equals("Rescheduled", ignoreCase = true)) }
            fetched?.copy(status = if (hasActiveAppts) "reserved" else "Available") ?: currentSelected.copy(status = "Available")
        } else currentSelected
        _state.value = _state.value.copy(
            selected = refreshedSelected,
            message = "Appointment completed successfully."
        )
    }

    fun loadRecentlyViewed(context: Context, userId: String?) {
        val ids = RecentlyViewedStore.getRecentIds(context, userId)
        _state.value = _state.value.copy(recentlyViewedIds = ids)
        resolveRecentItems(ids)
    }

    fun recordRecentlyViewed(context: Context, userId: String?, itemId: String) {
        RecentlyViewedStore.recordView(context, userId, itemId)
        val ids = RecentlyViewedStore.getRecentIds(context, userId)
        _state.value = _state.value.copy(recentlyViewedIds = ids)
        resolveRecentItems(ids)
    }

    private fun resolveRecentItems(ids: List<String>) {
        viewModelScope.launch {
            val items = mutableListOf<HomeItem>()
            val currentUserId = _state.value.currentUserId
            val appointments = _state.value.appointments
            for (id in ids) {
                val existingReport = _state.value.reports.find { it.id == id }
                val existingSaved = _state.value.savedItems.find { it.id == id }
                if (existingReport != null && existingReport.kind.equals("found", ignoreCase = true) &&
                    !isCollectedItemStatus(existingReport.status)) {
                    val statusInfo = getItemStatusInfo(
                        reportKind = existingReport.kind,
                        reportStatus = existingReport.status,
                        reportId = existingReport.id,
                        bookingUserId = existingReport.bookingUserId,
                        appointments = appointments,
                        currentUserId = currentUserId
                    )
                    items.add(
                        HomeItem(
                            id = existingReport.id,
                            title = existingReport.itemName,
                            location = existingReport.location,
                            photo = _state.value.reportPhotos[existingReport.id],
                            photoLoading = existingReport.hasPhoto &&
                                !_state.value.reportPhotos.containsKey(existingReport.id) &&
                                existingReport.id !in _state.value.photoLoadFinishedIds,
                            statusInfo = statusInfo,
                            report = existingReport
                        )
                    )
                } else if (existingSaved != null && existingSaved.kind.equals("found", ignoreCase = true) &&
                    !isCollectedItemStatus(existingSaved.status) && existingReport == null) {
                    val statusInfo = getItemStatusInfo(
                        reportKind = existingSaved.kind,
                        reportStatus = existingSaved.status,
                        reportId = existingSaved.id,
                        bookingUserId = existingSaved.bookingUserId,
                        appointments = appointments,
                        currentUserId = currentUserId
                    )
                    val reportObj = ItemReport(
                        id = existingSaved.id,
                        ownerId = "",
                        ownerName = "",
                        kind = existingSaved.kind,
                        itemName = existingSaved.itemName,
                        category = existingSaved.category,
                        location = existingSaved.location,
                        happenedOn = existingSaved.happenedOn,
                        description = existingSaved.description,
                        status = existingSaved.status,
                        hasPhoto = existingSaved.hasPhoto,
                        photo = _state.value.reportPhotos[existingSaved.id],
                        createdAt = "",
                        bookingUserId = existingSaved.bookingUserId
                    )
                    items.add(
                        HomeItem(
                            id = existingSaved.id,
                            title = existingSaved.itemName,
                            location = existingSaved.location,
                            photo = _state.value.reportPhotos[existingSaved.id],
                            photoLoading = existingSaved.hasPhoto &&
                                !_state.value.reportPhotos.containsKey(existingSaved.id) &&
                                existingSaved.id !in _state.value.photoLoadFinishedIds,
                            statusInfo = statusInfo,
                            report = reportObj
                        )
                    )
                } else if (existingReport == null && existingSaved == null) {
                    runCatching {
                        val report = ItemReportRepository.get(id)
                        if (report.kind.equals("found", ignoreCase = true) &&
                            !isCollectedItemStatus(report.status)) {
                            val statusInfo = getItemStatusInfo(
                                reportKind = report.kind,
                                reportStatus = report.status,
                                reportId = report.id,
                                bookingUserId = report.bookingUserId,
                                appointments = appointments,
                                currentUserId = currentUserId
                            )
                            items.add(
                                HomeItem(
                                    id = report.id,
                                    title = report.itemName,
                                    location = report.location,
                                    photo = report.photo,
                                    photoLoading = false,
                                    statusInfo = statusInfo,
                                    report = report
                                )
                            )
                        }
                    }.onFailure {
                        // Handle safely without crashing if item no longer exists
                    }
                }
            }
            _state.value = _state.value.copy(recentlyViewedItems = items)
        }
    }

    private suspend fun refreshData() {
        val reports = ItemReportRepository.list()
        val notifications = ItemReportRepository.notifications()
        val savedItems = runCatching { ItemReportRepository.listSavedItems() }.getOrElse { _state.value.savedItems }
        val appointments = runCatching { ItemReportRepository.listAppointments() }.getOrElse { _state.value.appointments }
        val collections = runCatching { CollectionRecordRepository.listCollectionRecords() }.getOrElse { _state.value.collectionRecords }
        val reportIds = (reports.map { it.id } + savedItems.map { it.id }).toSet()
        _state.value = _state.value.copy(
            reports = reports,
            notifications = notifications,
            savedItems = savedItems,
            appointments = appointments,
            collectionRecords = collections,
            reportPhotos = _state.value.reportPhotos.filterKeys { it in reportIds },
            photoLoadFinishedIds = _state.value.photoLoadFinishedIds.filterTo(mutableSetOf()) {
                it in reportIds
            }
        )
        resolveRecentItems(_state.value.recentlyViewedIds)
    }

    fun loadCollectionRecords() = runTask {
        val records = CollectionRecordRepository.listCollectionRecords()
        _state.value = _state.value.copy(collectionRecords = records)
    }

    fun createCollectionRecord(
        reportId: String,
        collectorName: String,
        collectorEmail: String,
        collectorId: String,
        notes: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.createCollectionRecord(
            reportId = reportId,
            collectorName = collectorName,
            collectorEmail = collectorEmail,
            collectorId = collectorId,
            notes = notes
        )
        refreshData()
        _state.value = _state.value.copy(
            message = "Collection record saved successfully."
        )
        onSuccess()
    }

    fun updateCollectionRecord(
        recordId: String,
        collectorName: String,
        collectorEmail: String,
        collectorId: String,
        notes: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.updateCollectionRecord(
            recordId = recordId,
            collectorName = collectorName,
            collectorEmail = collectorEmail,
            collectorId = collectorId,
            notes = notes
        )
        refreshData()
        _state.value = _state.value.copy(
            message = "Collection record updated successfully."
        )
        onSuccess()
    }

    fun deleteCollectionRecord(
        recordId: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.deleteCollectionRecord(recordId)
        refreshData()
        _state.value = _state.value.copy(
            message = "Collection record deleted and item restored."
        )
        onSuccess()
    }

    suspend fun getSlotAvailability(date: String): List<com.example.campussystem.Data.TimeSlotAvailability> {
        return ItemReportRepository.getSlotAvailability(date)
    }

    private fun runTask(
        reportSave: Boolean = false,
        clearError: Boolean = true,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                busy = true,
                savingReport = reportSave || _state.value.savingReport,
                error = if (clearError) null else _state.value.error
            )
            try {
                block()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    error = e.message ?: "Could not complete the request. Please try again."
                )
            } finally {
                _state.value = _state.value.copy(
                    busy = false,
                    savingReport = if (reportSave) false else _state.value.savingReport
                )
            }
        }
    }
}
