# Bluetooth HTTP Proxy - Android App

A Bluetooth-based HTTP proxy application that allows your Android device to send HTTP requests through a laptop via Bluetooth connection.

## 📱 Overview

This Android app connects to your laptop via Bluetooth and sends HTTP request details (URL, method, headers) over the Bluetooth connection. The laptop application receives these requests, performs the actual HTTP call over the internet, and sends the response back to the mobile device for display.

**Architecture:**
```
Android App → Bluetooth → Laptop App → Internet (HTTP Request) → Laptop App → Bluetooth → Android App
```

## ✨ Features

- ✅ Bluetooth Classic (SPP - Serial Port Profile) connection
- ✅ JSON-based communication protocol
- ✅ Modern Material 3 UI with Jetpack Compose
- ✅ Device selection from paired Bluetooth devices
- ✅ HTTP GET request support
- ✅ Response display with scrollable viewer
- ✅ Connection status indicator
- ✅ Error handling and loading states
- ✅ Runtime permission handling (Android 12+ compatible)

## 🚀 Setup Instructions

### Prerequisites

1. **Android Device Requirements:**
   - Android 7.0 (API 24) or higher
   - Bluetooth hardware support
   - Bluetooth enabled

2. **Laptop Requirements:**
   - Bluetooth adapter
   - Bluetooth enabled
   - Companion laptop application (see below)

### Installation Steps

1. **Build and Install the Android App:**
   ```bash
   # Open the project in Android Studio
   # Build and run the app on your device
   ```

2. **Pair Your Devices:**
   - Enable Bluetooth on both Android device and laptop
   - Go to Android Settings → Connected Devices → Pair new device
   - Select your laptop from the list and complete pairing

3. **Grant Permissions:**
   - When you first launch the app, grant Bluetooth permissions
   - On Android 12+, you'll need to grant BLUETOOTH_CONNECT and BLUETOOTH_SCAN permissions

4. **Connect in the App:**
   - Open the Bluetooth HTTP Proxy app
   - Select your laptop from the paired devices dropdown
   - Tap "Connect"
   - Wait for the green "Connected" status

5. **Send HTTP Requests:**
   - Enter a URL in the "Enter API URL" field (e.g., `https://api.github.com/users/octocat`)
   - Tap "Send Request"
   - View the response in the Response section

## 🖥️ Laptop Application (Required)

You need to create a companion application for your laptop that:

1. **Accepts Bluetooth connections** using the same SPP UUID: `00001101-0000-1000-8000-00805F9B34FB`
2. **Listens for JSON requests** in this format:
   ```json
   {
     "type": "http_request",
     "url": "https://api.example.com/data",
     "method": "GET",
     "timestamp": 1234567890
   }
   ```
3. **Performs the HTTP request** using the URL and method provided
4. **Sends back a JSON response**:
   ```json
   {
     "status": 200,
     "body": "{\"data\": \"example\"}",
     "headers": {"Content-Type": "application/json"}
   }
   ```

### Sample Laptop Application (Python)

Here's a basic example using Python:

```python
import bluetooth
import requests
import json
import threading

SERVER_UUID = "00001101-0000-1000-8000-00805F9B34FB"

def handle_client(client_socket):
    try:
        while True:
            # Receive request
            data = client_socket.recv(4096).decode('utf-8')
            if not data:
                break
            
            print(f"Received: {data}")
            request = json.loads(data.strip())
            
            if request['type'] == 'http_request':
                # Perform HTTP request
                url = request['url']
                method = request.get('method', 'GET')
                
                try:
                    response = requests.request(method, url, timeout=10)
                    
                    # Send response back
                    result = {
                        "status": response.status_code,
                        "body": response.text,
                        "headers": dict(response.headers)
                    }
                    
                    client_socket.send((json.dumps(result) + "\n").encode('utf-8'))
                    print(f"Response sent: {response.status_code}")
                    
                except Exception as e:
                    error_response = {
                        "status": 500,
                        "body": f"Error: {str(e)}",
                        "headers": {}
                    }
                    client_socket.send((json.dumps(error_response) + "\n").encode('utf-8'))
    
    except Exception as e:
        print(f"Error: {e}")
    finally:
        client_socket.close()

def main():
    server_socket = bluetooth.BluetoothSocket(bluetooth.RFCOMM)
    server_socket.bind(("", bluetooth.PORT_ANY))
    server_socket.listen(1)
    
    port = server_socket.getsockname()[1]
    
    bluetooth.advertise_service(
        server_socket,
        "BluetoothHTTPProxy",
        service_id=SERVER_UUID,
        service_classes=[SERVER_UUID, bluetooth.SERIAL_PORT_CLASS],
        profiles=[bluetooth.SERIAL_PORT_PROFILE]
    )
    
    print(f"Waiting for Bluetooth connection on RFCOMM channel {port}")
    
    while True:
        client_socket, client_info = server_socket.accept()
        print(f"Accepted connection from {client_info}")
        
        client_thread = threading.Thread(target=handle_client, args=(client_socket,))
        client_thread.start()

if __name__ == "__main__":
    main()
```

**Required Python packages:**
```bash
pip install pybluez requests
```

## 📋 Communication Protocol

### Request Format (Android → Laptop)
```json
{
  "type": "http_request",
  "url": "https://api.example.com/endpoint",
  "method": "GET",
  "timestamp": 1234567890
}
```

### Response Format (Laptop → Android)
```json
{
  "status": 200,
  "body": "Response body content",
  "headers": {
    "Content-Type": "application/json",
    "Content-Length": "123"
  }
}
```

## 🔧 Technical Details

### Android Components

1. **MainActivity.kt** - Main UI and permission handling
2. **MainViewModel.kt** - State management and business logic
3. **BluetoothManager.kt** - Bluetooth connection and communication
4. **AppState** - Data class holding app state

### Bluetooth Connection

- **Profile:** SPP (Serial Port Profile)
- **UUID:** `00001101-0000-1000-8000-00805F9B34FB`
- **Protocol:** RFCOMM
- **Data Format:** JSON with newline delimiter

### Permissions

The app requires the following permissions:

- **Android 12+:**
  - `BLUETOOTH_CONNECT`
  - `BLUETOOTH_SCAN`

- **Android 10-11:**
  - `ACCESS_FINE_LOCATION`
  - `BLUETOOTH`
  - `BLUETOOTH_ADMIN`

- **All versions:**
  - `INTERNET` (declared but not strictly required for this use case)

## 🐛 Troubleshooting

### Connection Issues

1. **Can't see paired devices:**
   - Ensure Bluetooth permissions are granted
   - Check that Bluetooth is enabled on both devices
   - Try unpairing and re-pairing the devices

2. **Connection fails:**
   - Make sure the laptop application is running
   - Verify the laptop is discoverable
   - Check that no other app is using the Bluetooth connection
   - Try restarting Bluetooth on both devices

3. **No response received:**
   - Check laptop application logs
   - Ensure the laptop has internet connectivity
   - Verify the URL is correct and accessible
   - Check firewall settings on laptop

### Permission Issues

- On Android 12+, you must manually grant Bluetooth permissions in Settings if denied initially
- Location permission is required on Android 10-11 for Bluetooth scanning

## 🔐 Security Considerations

- Bluetooth connection is encrypted by the OS
- No additional encryption layer implemented (consider adding for sensitive data)
- Validates that device is paired before connecting
- No authentication mechanism currently implemented

## 🚧 Future Enhancements

- [ ] Support for POST, PUT, DELETE methods
- [ ] Custom headers support
- [ ] Request body support
- [ ] Response formatting (JSON prettification)
- [ ] Request history
- [ ] Multiple device connections
- [ ] Connection persistence
- [ ] Additional security layer (encryption/authentication)

## 📄 License

This project is for educational and development purposes.

## 🤝 Contributing

Feel free to submit issues and enhancement requests!
