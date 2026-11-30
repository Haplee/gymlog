package com.franvi.gymlog.wear

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel : ViewModel() {
    private val _currentDestination = MutableStateFlow("")
    val currentDestination = _currentDestination.asStateFlow()

    fun navigateTo(destination: String) {
        _currentDestination.value = destination
    }
}