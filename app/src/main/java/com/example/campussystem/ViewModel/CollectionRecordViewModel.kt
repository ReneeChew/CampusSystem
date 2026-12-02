package com.example.campussystem.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campussystem.Data.CollectionRecord
import com.example.campussystem.Data.CollectionRecordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CollectionRecordUiState(
    val records: List<CollectionRecord> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class CollectionRecordViewModel : ViewModel() {
    private val _state = MutableStateFlow(CollectionRecordUiState())
    val state = _state.asStateFlow()

    fun loadCollectionRecords() = runTask {
        val records = CollectionRecordRepository.listCollectionRecords()
        _state.value = _state.value.copy(records = records)
    }

    fun createCollectionRecord(
        reportId: String,
        collectorName: String,
        collectorEmail: String,
        collectorPhone: String,
        notes: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.createCollectionRecord(
            reportId = reportId,
            collectorName = collectorName,
            collectorEmail = collectorEmail,
            collectorPhone = collectorPhone,
            notes = notes
        )
        val records = CollectionRecordRepository.listCollectionRecords()
        _state.value = _state.value.copy(
            records = records,
            message = "Collection record saved successfully."
        )
        onSuccess()
    }

    fun updateCollectionRecord(
        recordId: String,
        collectorName: String,
        collectorEmail: String,
        collectorPhone: String,
        notes: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.updateCollectionRecord(
            recordId = recordId,
            collectorName = collectorName,
            collectorEmail = collectorEmail,
            collectorPhone = collectorPhone,
            notes = notes
        )
        val records = CollectionRecordRepository.listCollectionRecords()
        _state.value = _state.value.copy(
            records = records,
            message = "Collection record updated successfully."
        )
        onSuccess()
    }

    fun deleteCollectionRecord(
        recordId: String,
        onSuccess: () -> Unit
    ) = runTask {
        CollectionRecordRepository.deleteCollectionRecord(recordId)
        val records = CollectionRecordRepository.listCollectionRecords()
        _state.value = _state.value.copy(
            records = records,
            message = "Collection record deleted."
        )
        onSuccess()
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(error = null, message = null)
    }

    private fun runTask(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, error = null)
            try {
                block()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    error = e.message ?: "Could not complete request. Please try again."
                )
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }
}
