package com.example.focuslock2o.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.focuslock2o.data.model.AppInfo
import com.example.focuslock2o.data.repository.AppRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(private val repository: AppRepository) : ViewModel() {

    val apps: StateFlow<List<AppInfo>> = repository.getAppsWithLockStatus()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun toggleAppLock(app: AppInfo) {
        viewModelScope.launch {
            repository.toggleAppLock(app.packageName)
        }
    }
}
