package com.ar.bitstrack

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            BitsTrackUI {
                handleStartClick()
            }
        }
    }

    private fun handleStartClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            // Ask for notification permission — result handled in onRequestPermissionsResult
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATION_PERMISSION
            )
        } else {
            startNetworkService()
        }
    }

    // FIX: Handle permission result so service starts after user grants permission
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startNetworkService()
            } else {
                Toast.makeText(
                    this,
                    "Notification permission denied. Service may not show notification.",
                    Toast.LENGTH_LONG
                ).show()
                // Start anyway — foreground service requires notification, so we still try
                startNetworkService()
            }
        }
    }

    private fun startNetworkService() {
        val intent = Intent(this, NetworkService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Service Started ✅", Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_NOTIFICATION_PERMISSION = 100
    }
}

@Composable
fun BitsTrackUI(onStart: () -> Unit) {
    MaterialTheme {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Button(onClick = onStart) {
                Text("Start Monitoring 🚀")
            }
        }
    }
}
