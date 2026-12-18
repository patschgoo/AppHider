package com.patschgoo.apphider.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.patschgoo.apphider.AppHiderApp
import com.patschgoo.apphider.data.AppEntry
import com.patschgoo.apphider.shizuku.ShizukuStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppFilter(val label: String) {
    ALL("All"),
    SYSTEM("Pre-installed"),
    USER("Downloaded"),
    HIDDEN("Hidden"),
}

data class UiState(
    val apps: List<AppEntry> = emptyList(),
    val loading: Boolean = true,
    val query: String = "",
    val filter: AppFilter = AppFilter.SYSTEM,
    val showProtected: Boolean = true,
    /** Packages with a hide/show command in flight. */
    val busy: Set<String> = emptySet(),
    val restoring: Boolean = false,
) {
    val visibleApps: List<AppEntry>
        get() {
            val q = query.trim()
            return apps.filter { app ->
                val matchesFilter = when (filter) {
                    AppFilter.ALL -> true
                    AppFilter.SYSTEM -> app.isSystem
                    AppFilter.USER -> !app.isSystem
                    AppFilter.HIDDEN -> app.isHidden
                }
                val matchesQuery = q.isEmpty() ||
                    app.label.contains(q, ignoreCase = true) ||
                    app.packageName.contains(q, ignoreCase = true)
                matchesFilter && matchesQuery && (showProtected || !app.isProtected)
            }
        }

    val hiddenCount: Int get() = apps.count { it.isHidden }
}

data class UiMessage(val text: String, val undo: (() -> Unit)? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AppHiderApp
    private val repository = app.repository
    private val shizuku = app.shizuku

    val shizukuStatus: StateFlow<ShizukuStatus> = shizuku.status

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        reload()
    }

    fun onResume() {
        shizuku.refresh()
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val apps = repository.loadApps()
            _state.update { it.copy(apps = apps, loading = false) }
        }
    }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun setFilter(filter: AppFilter) = _state.update { it.copy(filter = filter) }

    fun setShowProtected(show: Boolean) = _state.update { it.copy(showProtected = show) }

    fun requestShizukuPermission() = shizuku.requestPermission()

    fun refreshShizuku() = shizuku.refresh()

    fun setHidden(entry: AppEntry, hidden: Boolean, offerUndo: Boolean = true) {
        if (entry.packageName in _state.value.busy) return
        if (hidden && entry.isProtected) {
            sendMessage("${entry.label} is protected: ${entry.protectedReason}")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + entry.packageName) }
            val result = repository.setHidden(entry.packageName, hidden)
            _state.update { s ->
                s.copy(
                    busy = s.busy - entry.packageName,
                    apps = if (result.isSuccess) {
                        s.apps.map {
                            if (it.packageName == entry.packageName) it.copy(isHidden = hidden) else it
                        }
                    } else s.apps,
                )
            }
            if (result.isSuccess) {
                val verb = if (hidden) "Hid" else "Restored"
                val undo: (() -> Unit)? = if (offerUndo) {
                    ({ setHidden(entry.copy(isHidden = hidden), !hidden, offerUndo = false) })
                } else null
                sendMessage("$verb ${entry.label}", undo)
            } else {
                val verb = if (hidden) "hide" else "restore"
                sendMessage("Couldn't $verb ${entry.label}: ${result.output.take(160)}")
            }
        }
    }

    fun setUserProtected(entry: AppEntry, protect: Boolean) {
        repository.setUserProtected(entry.packageName, protect)
        sendMessage(
            if (protect) "${entry.label} added to your don't-touch list"
            else "${entry.label} removed from your don't-touch list"
        )
        reload()
    }

    /** Re-enables every app that AppHider hid. */
    fun restoreAll() {
        if (_state.value.restoring) return
        viewModelScope.launch {
            _state.update { it.copy(restoring = true) }
            val hidden = _state.value.apps.filter { it.isHidden }.map { it.packageName }.toSet()
            val targets = repository.hiddenByUs().intersect(hidden)
            var failed = 0
            for (pkg in targets) {
                if (!repository.setHidden(pkg, false).isSuccess) failed++
            }
            val apps = repository.loadApps()
            _state.update { it.copy(apps = apps, restoring = false) }
            sendMessage(
                when {
                    targets.isEmpty() -> "Nothing to restore"
                    failed == 0 -> "Restored ${targets.size} apps"
                    else -> "Restored ${targets.size - failed} apps, $failed failed"
                }
            )
        }
    }

    private fun sendMessage(text: String, undo: (() -> Unit)? = null) {
        _messages.trySend(UiMessage(text, undo))
    }
}
