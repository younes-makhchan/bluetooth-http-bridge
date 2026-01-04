package com.example.bluetoothbridge

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.*

data class LogEntry(
    val timestamp: String,
    val level: String,
    val tag: String,
    val message: String,
    val stackTrace: String? = null
)

class AppLogger private constructor() {
    
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()
    
    private val maxLogs = 1000 // Keep only last 1000 log entries
    
    companion object {
        @Volatile
        private var instance: AppLogger? = null
        
        fun getInstance(): AppLogger {
            return instance ?: synchronized(this) {
                instance ?: AppLogger().also { instance = it }
            }
        }
        
        const val TAG = "BluetoothBridge"
    }
    
    fun log(level: String, tag: String, message: String, throwable: Throwable? = null) {
        val timestamp = dateFormat.format(Date())
        val stackTrace = throwable?.let { Log.getStackTraceString(it) }
        
        val logEntry = LogEntry(
            timestamp = timestamp,
            level = level,
            tag = tag,
            message = message,
            stackTrace = stackTrace
        )
        
        // Add to our internal log
        val currentLogs = _logs.value.toMutableList()
        currentLogs.add(logEntry)
        
        // Keep only recent logs
        if (currentLogs.size > maxLogs) {
            currentLogs.removeAt(0)
        }
        
        _logs.value = currentLogs
        
        // Also log to Android system log
        when (level) {
            "ERROR" -> Log.e(tag, message, throwable)
            "WARN" -> Log.w(tag, message, throwable)
            "INFO" -> Log.i(tag, message, throwable)
            "DEBUG" -> Log.d(tag, message, throwable)
            else -> Log.v(tag, message, throwable)
        }
    }
    
    fun error(tag: String, message: String, throwable: Throwable? = null) {
        log("ERROR", tag, message, throwable)
    }
    
    fun warn(tag: String, message: String, throwable: Throwable? = null) {
        log("WARN", tag, message, throwable)
    }
    
    fun info(tag: String, message: String, throwable: Throwable? = null) {
        log("INFO", tag, message, throwable)
    }
    
    fun debug(tag: String, message: String, throwable: Throwable? = null) {
        log("DEBUG", tag, message, throwable)
    }
    
    fun clear() {
        _logs.value = emptyList()
    }
    
    fun getFormattedLogs(): String {
        return _logs.value.joinToString("\n") { entry ->
            val stackTracePart = entry.stackTrace?.let { "\n$it" } ?: ""
            "${entry.timestamp} ${entry.level}/${entry.tag}: ${entry.message}$stackTracePart"
        }
    }
}

// Global logger instance
val logger = AppLogger.getInstance()
