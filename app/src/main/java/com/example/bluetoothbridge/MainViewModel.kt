package com.example.bluetoothbridge

import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val pairedDevices: List<BluetoothDevice> = emptyList(),
    val selectedDevice: BluetoothDevice? = null,
    val url: String = "",
    val response: String = "",
    val errorMessage: String = "",
    val statusMessage: String = "Not connected",
    val hasBluetoothPermissions: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val bluetoothManager = BluetoothManager(application)
    private val logger = AppLogger.getInstance()

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    // Exception handler for coroutines
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            logger.error("MainViewModel", "Uncaught exception in coroutine", throwable)
            _state.value = _state.value.copy(
                isLoading = false,
                errorMessage = "An unexpected error occurred: ${throwable.message}",
                statusMessage = "Error occurred"
            )
        }
    }

    init {
        logger.info("MainViewModel", "ViewModel initialized")
        checkPermissionsAndLoadDevices()
    }
    
    /**
     * Check permissions and load paired devices
     */
    fun checkPermissionsAndLoadDevices() {
        val hasPermissions = bluetoothManager.hasRequiredPermissions()
        _state.value = _state.value.copy(
            hasBluetoothPermissions = hasPermissions
        )
        
        if (hasPermissions && bluetoothManager.isBluetoothAvailable()) {
            loadPairedDevices()
        } else if (!bluetoothManager.isBluetoothAvailable()) {
            _state.value = _state.value.copy(
                errorMessage = "Bluetooth is not available or disabled",
                statusMessage = "Bluetooth disabled"
            )
        }
    }
    
    /**
     * Load list of paired Bluetooth devices
     */
    fun loadPairedDevices() {
        val devices = bluetoothManager.getPairedDevices()
        _state.value = _state.value.copy(
            pairedDevices = devices,
            statusMessage = if (devices.isEmpty()) {
                "No paired devices found"
            } else {
                "Found ${devices.size} paired device(s)"
            }
        )
    }
    
    /**
     * Select a device to connect to
     */
    fun selectDevice(device: BluetoothDevice) {
        _state.value = _state.value.copy(
            selectedDevice = device,
            errorMessage = ""
        )
    }
    
    /**
     * Connect to the selected device
     */
    fun connectToDevice() {
        val device = _state.value.selectedDevice
        if (device == null) {
            logger.warn("MainViewModel", "connectToDevice called but no device selected")
            _state.value = _state.value.copy(
                errorMessage = "Please select a device first"
            )
            return
        }

        logger.info("MainViewModel", "Attempting to connect to device: ${device.name} (${device.address})")

        viewModelScope.launch(exceptionHandler) {
            try {
                _state.value = _state.value.copy(
                    isLoading = true,
                    statusMessage = "Connecting to ${device.name}...",
                    errorMessage = ""
                )

                logger.debug("MainViewModel", "Calling bluetoothManager.connect()")
                val result = bluetoothManager.connect(device)

                result.onSuccess {
                    logger.info("MainViewModel", "Successfully connected to ${device.name}")
                    _state.value = _state.value.copy(
                        isConnected = true,
                        isLoading = false,
                        statusMessage = "Connected to ${device.name}",
                        errorMessage = ""
                    )
                }.onFailure { error ->
                    logger.error("MainViewModel", "Failed to connect to ${device.name}", error)
                    _state.value = _state.value.copy(
                        isConnected = false,
                        isLoading = false,
                        statusMessage = "Connection failed",
                        errorMessage = "Failed to connect: ${error.message}"
                    )
                }
            } catch (e: Exception) {
                logger.error("MainViewModel", "Unexpected error during connection", e)
                _state.value = _state.value.copy(
                    isConnected = false,
                    isLoading = false,
                    statusMessage = "Connection failed",
                    errorMessage = "Unexpected error: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Disconnect from current device
     */
    fun disconnect() {
        bluetoothManager.disconnect()
        _state.value = _state.value.copy(
            isConnected = false,
            statusMessage = "Disconnected",
            response = ""
        )
    }
    
    /**
     * Update the URL field
     */
    fun updateUrl(url: String) {
        _state.value = _state.value.copy(url = url)
    }
    
    /**
     * Send HTTP request via Bluetooth
     */
    fun sendRequest() {
        val url = _state.value.url.trim()
        
        if (url.isEmpty()) {
            _state.value = _state.value.copy(
                errorMessage = "Please enter a URL"
            )
            return
        }
        
        if (!_state.value.isConnected) {
            _state.value = _state.value.copy(
                errorMessage = "Not connected to any device"
            )
            return
        }
        
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isLoading = true,
                statusMessage = "Sending request...",
                errorMessage = "",
                response = ""
            )
            
            val result = bluetoothManager.sendHttpRequest(url)
            
            result.onSuccess { response ->
                _state.value = _state.value.copy(
                    isLoading = false,
                    response = response,
                    statusMessage = "Response received",
                    errorMessage = ""
                )
            }.onFailure { error ->
                _state.value = _state.value.copy(
                    isLoading = false,
                    statusMessage = "Request failed",
                    errorMessage = "Error: ${error.message}",
                    response = ""
                )
            }
        }
    }
    
    /**
     * Clear error message
     */
    fun clearError() {
        _state.value = _state.value.copy(errorMessage = "")
    }
    
    /**
     * Clear response
     */
    fun clearResponse() {
        _state.value = _state.value.copy(response = "")
    }

    /**
     * Get logs for display
     */
    val logs = logger.logs

    /**
     * Clear all logs
     */
    fun clearLogs() {
        logger.clear()
    }
    
    override fun onCleared() {
        super.onCleared()
        bluetoothManager.disconnect()
    }
}
