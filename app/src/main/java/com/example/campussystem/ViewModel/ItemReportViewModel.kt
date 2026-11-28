package com.example.campussystem.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campussystem.Data.ItemMatchNotification
import com.example.campussystem.Data.ItemReport
import com.example.campussystem.Data.ItemReportRepository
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
    val selected: ItemReport? = null,
    val draftKind: String = "lost",
    val draftPhoto: ByteArray? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null
) {
    val unreadCount: Int get() = notifications.count { !it.isRead }
}

class ItemReportViewModel : ViewModel() {
    private val _state = MutableStateFlow(ItemReportUiState())
    val state = _state.asStateFlow()
    private val loadingPhotoIds = mutableSetOf<String>()

    fun refresh() = runTask {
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
            page = "list", selected = null, draftPhoto = null, error = null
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
        _state.value = _state.value.copy(page = "detail", selected = report)
    }

    fun showNotifications() = runTask {
        refreshData()
        _state.value = _state.value.copy(page = "notifications")
    }

    fun showNotificationsList() {
        _state.value = _state.value.copy(page = "list", selected = null, error = null)
    }

    fun openMatch(notification: ItemMatchNotification) {
        _state.value = _state.value.copy(page = "list", selected = null)
        runTask {
            val report = ItemReportRepository.get(notification.foundReportId)
            ItemReportRepository.markRead(notification.id)
            refreshData()
            _state.value = _state.value.copy(page = "matchDetail", selected = report)
        }
    }

    fun saveReport(
        kind: String, itemName: String, category: String,
        location: String, happenedOn: String, description: String, photo: ByteArray?
    ) = runTask {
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
            message = "Report deleted."
        )
    }

    private suspend fun refreshData() {
        val reports = ItemReportRepository.list()
        val notifications = ItemReportRepository.notifications()
        val reportIds = reports.map { it.id }.toSet()
        _state.value = _state.value.copy(
            reports = reports,
            notifications = notifications,
            reportPhotos = _state.value.reportPhotos.filterKeys { it in reportIds },
            photoLoadFinishedIds = _state.value.photoLoadFinishedIds.filterTo(mutableSetOf()) {
                it in reportIds
            }
        )
    }

    private fun runTask(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null)
            try {
                block()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    error = e.message ?: "Could not complete the request. Please try again."
                )
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }
}
