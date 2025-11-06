package com.cognitech.longjump.vm

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * LJ/VM: Login ViewModel
 * Manages user credentials (saved in SharedPreferences)
 */
class LoginViewModel(application: Application) : AndroidViewModel(application) {
    
    private val TAG = "LJ/LoginVM"
    
    private val prefs = application.getSharedPreferences("longjump_prefs", Context.MODE_PRIVATE)
    
    private val _credentials = MutableStateFlow<SavedCredentials?>(null)
    val credentials: StateFlow<SavedCredentials?> = _credentials
    
    init {
        loadCredentials()
    }
    
    private fun loadCredentials() {
        val ip = prefs.getString("ip", null)
        val userId = prefs.getString("userId", null)
        val password = prefs.getString("password", null)
        
        if (ip != null && userId != null && password != null) {
            _credentials.value = SavedCredentials(ip, userId, password)
        }
    }
    
    fun saveCredentials(ip: String, userId: String, password: String) {
        viewModelScope.launch {
            prefs.edit().apply {
                putString("ip", ip)
                putString("userId", userId)
                putString("password", password)
                apply()
            }
            _credentials.value = SavedCredentials(ip, userId, password)
        }
    }
    
    fun clearCredentials() {
        viewModelScope.launch {
            prefs.edit().clear().apply()
            _credentials.value = null
        }
    }
}

data class SavedCredentials(
    val ip: String,
    val userId: String,
    val password: String
)
