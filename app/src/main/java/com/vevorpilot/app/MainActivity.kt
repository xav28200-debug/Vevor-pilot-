
package com.vevorpilot.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

data class BleDevice(
    val name: String,
    val address: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                VevorPilotHome()
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun VevorPilotHome() {
    val context = androidx.compose.ui.platform.LocalContext.current

    val devices = remember { mutableStateListOf<BleDevice>() }
    var scanning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Bluetooth déconnecté") }

    val manager = remember {
        context.getSystemService(Context.BLUETOOTH_SERVICE)
                as BluetoothManager
    }
    val adapter = remember { manager.adapter }

    val scanCallback = remember {
        object : ScanCallback() {
            override fun onScanResult(
                callbackType: Int,
                result: ScanResult
            ) {
                val device = result.device
                val address = device.address

                val name = try {
                    result.scanRecord?.deviceName
                        ?: device.name
                        ?: "Appareil sans nom"
                } catch (e: SecurityException) {
                    "Appareil Bluetooth"
                }

                val item = BleDevice(name, address)
                val index = devices.indexOfFirst {
                    it.address == address
                }

                if (index >= 0) {
                    devices[index] = item
                } else {
                    devices.add(item)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                scanning = false
                status = "Erreur de recherche : $errorCode"
            }
        }
    }

    fun startScan() {
        try {
            if (adapter == null) {
                status = "Bluetooth indisponible"
                return
            }

            if (!adapter.isEnabled) {
                status = "Active le Bluetooth du téléphone"
                return
            }

            devices.clear()
            status = "Recherche des appareils..."
            scanning = true

            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                scanning = false
                status = "Scanner Bluetooth indisponible"
                return
            }

            scanner.startScan(scanCallback)

        } catch (e: SecurityException) {
            scanning = false
            status = "Autorisation Bluetooth manquante"
        } catch (e: Exception) {
            scanning = false
            status = "Erreur : ${e.message}"
        }
    }

    fun stopScan() {
        try {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        }
        scanning = false
        status = "Recherche arrêtée"
    }

    val permissions = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            if (results.values.all { it }) {
                startScan()
            } else {
                status = "Autorisation Bluetooth refusée"
            }
        }

    DisposableEffect(Unit) {
        onDispose {
            try {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "VEVOR PILOT",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text("Commande de chauffage Bluetooth LE")

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "ÉTAT BLUETOOTH",
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(status)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val missing = permissions.filter {
                    ContextCompat.checkSelfPermission(
                        context,
                        it
                    ) != PackageManager.PERMISSION_GRANTED
                }

                if (missing.isEmpty()) {
                    startScan()
                } else {
                    permissionLauncher.launch(
                        missing.toTypedArray()
                    )
                }
            },
            enabled = !scanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("RECHERCHER LES CHAUFFAGES")
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { stopScan() },
            enabled = scanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("ARRÊTER LA RECHERCHE")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "APPAREILS DÉTECTÉS : ${devices.size}",
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(
                items = devices,
                key = { it.address }
            ) { device ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            device.name,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            device.address,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        Text(
            text = "VEVORPILOT • XMZ-FD5",
            style = MaterialTheme.typography.labelSmall
        )
    }
}
