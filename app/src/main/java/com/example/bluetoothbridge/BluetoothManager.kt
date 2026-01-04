package com.example.bluetoothbridge

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothManager(private val context: android.content.Context) {
    
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var bluetoothSocket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    
    // Standard SPP UUID for Bluetooth Serial Port Profile
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    
    companion object {
        private const val TAG = "BluetoothManager"
    }
    
    /**
     * Check if Bluetooth is available and enabled
     */
    fun isBluetoothAvailable(): Boolean {
        return bluetoothAdapter != null && bluetoothAdapter.isEnabled
    }
    
    /**
     * Check if we have the required permissions
     */
    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true // Permissions are granted at install time for older versions
        }
    }
    
    /**
     * Get list of paired devices
     */
    fun getPairedDevices(): List<BluetoothDevice> {
        if (!hasRequiredPermissions() || bluetoothAdapter == null) {
            return emptyList()
        }
        
        return try {
            bluetoothAdapter.bondedDevices?.toList() ?: emptyList()
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception getting paired devices", e)
            emptyList()
        }
    }
    
    /**
     * Connect to a Bluetooth device
     */
    suspend fun connect(device: BluetoothDevice): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasRequiredPermissions()) {
            return@withContext Result.failure(SecurityException("Missing Bluetooth permissions"))
        }
        
        try {
            // Close any existing connection
            disconnect()
            
            Log.d(TAG, "Connecting to device: ${device.name}")
            
            // Create socket
            bluetoothSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            
            // Cancel discovery to improve connection speed
            bluetoothAdapter?.cancelDiscovery()
            
            // Connect to the device
            bluetoothSocket?.connect()
            
            // Get input and output streams
            inputStream = bluetoothSocket?.inputStream
            outputStream = bluetoothSocket?.outputStream
            
            Log.d(TAG, "Connected successfully to ${device.name}")
            Result.success(Unit)
            
        } catch (e: IOException) {
            Log.e(TAG, "Connection failed", e)
            disconnect()
            Result.failure(e)
        } catch (e: SecurityException) {
            Log.e(TAG, "Security exception during connection", e)
            Result.failure(e)
        }
    }
    
    /**
     * Disconnect from the current device
     */
    fun disconnect() {
        try {
            inputStream?.close()
            outputStream?.close()
            bluetoothSocket?.close()
        } catch (e: IOException) {
            Log.e(TAG, "Error closing connection", e)
        } finally {
            inputStream = null
            outputStream = null
            bluetoothSocket = null
        }
    }
    
    /**
     * Check if currently connected
     */
    fun isConnected(): Boolean {
        return bluetoothSocket?.isConnected == true
    }
    
    /**
     * Send HTTP request to laptop via Bluetooth
     */
    suspend fun sendHttpRequest(url: String): Result<String> = withContext(Dispatchers.IO) {
        if (!isConnected()) {
            return@withContext Result.failure(IOException("Not connected to any device"))
        }
        
        try {
            // Create JSON request
            val request = JSONObject().apply {
                put("type", "http_request")
                put("url", url)
                put("method", "GET")
                put("timestamp", System.currentTimeMillis())
            }
            
            val requestString = request.toString()
            Log.d(TAG, "Sending request: $requestString")
            
            // Send request with newline delimiter
            outputStream?.write((requestString + "\n").toByteArray(Charsets.UTF_8))
            outputStream?.flush()
            
            // Read response
            val response = readResponse()
            
            Log.d(TAG, "Received response: $response")
            Result.success(response)
            
        } catch (e: IOException) {
            Log.e(TAG, "Error sending/receiving data", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error", e)
            Result.failure(e)
        }
    }
    
    /**
     * Read response from input stream
     */
    private fun readResponse(): String {
        val buffer = ByteArray(4096)
        val stringBuilder = StringBuilder()
        
        var attempts = 0
        val maxAttempts = 100 // Wait up to ~10 seconds (100 * 100ms)
        
        while (attempts < maxAttempts) {
            try {
                if (inputStream?.available() ?: 0 > 0) {
                    val bytesRead = inputStream?.read(buffer) ?: 0
                    if (bytesRead > 0) {
                        val chunk = String(buffer, 0, bytesRead, Charsets.UTF_8)
                        stringBuilder.append(chunk)
                        
                        // Check if we have a complete JSON response
                        if (chunk.contains("\n") || chunk.contains("}")) {
                            break
                        }
                    }
                } else {
                    Thread.sleep(100)
                    attempts++
                }
            } catch (e: IOException) {
                Log.e(TAG, "Error reading response", e)
                break
            }
        }
        
        return stringBuilder.toString().trim()
    }
}
