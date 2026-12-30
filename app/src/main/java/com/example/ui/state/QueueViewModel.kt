package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.DownloadTask
import com.example.core.InstallerEngine
import com.example.core.TaskStatus
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.LocalRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QueueViewModel(
    private val installerEngine: InstallerEngine,
    private val localRepo: LocalRepository,
) : ViewModel() {

    val tasks: StateFlow<List<DownloadTask>> = installerEngine.tasks

    val activeCount: StateFlow<Int> = installerEngine.tasks
        .map { list ->
            list.count {
                it.status == TaskStatus.QUEUED ||
                    it.status == TaskStatus.RESOLVING ||
                    it.status == TaskStatus.DOWNLOADING ||
                    it.status == TaskStatus.EXTRACTING
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val history: StateFlow<List<DownloadRecordEntity>> = localRepo.recentDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun cancelTask(taskId: String) = installerEngine.cancelTask(taskId)

    fun retryTask(taskId: String) = installerEngine.retryTask(taskId)

    fun clearFinished() = installerEngine.clearFinished()

    fun clearHistory() {
        viewModelScope.launch { localRepo.clearDownloadHistory() }
    }

    class Factory(
        private val installerEngine: InstallerEngine,
        private val localRepo: LocalRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QueueViewModel(installerEngine, localRepo) as T
    }
}
