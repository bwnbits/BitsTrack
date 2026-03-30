package com.ar.bitstrack

import android.Manifest
import android.app.ActivityManager
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val statsState = mutableStateOf(NetworkStats())
    private val isRunningState = mutableStateOf(false)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NetworkService.ACTION_STATS_UPDATE) {
                statsState.value = NetworkStats(
                    down = intent.getStringExtra(NetworkService.EXTRA_SPEED_DOWN) ?: "0 B/s",
                    up = intent.getStringExtra(NetworkService.EXTRA_SPEED_UP) ?: "0 B/s",
                    today = intent.getStringExtra(NetworkService.EXTRA_TODAY_USAGE) ?: "0 KB"
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkServiceStatus()

        setContent {
            BitsTrackTheme {
                BitsTrackUI(
                    stats = statsState.value,
                    isRunning = isRunningState.value,
                    onStart = { handleStartClick() },
                    onStop = { stopNetworkService() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkServiceStatus()
        ContextCompat.registerReceiver(
            this, 
            receiver, 
            IntentFilter(NetworkService.ACTION_STATS_UPDATE), 
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    private fun checkServiceStatus() {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        @Suppress("DEPRECATION")
        isRunningState.value = manager.getRunningServices(Integer.MAX_VALUE)
            .any { it.service.className == NetworkService::class.java.name }
    }

    private fun handleStartClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        } else {
            startNetworkService()
        }
    }

    private fun startNetworkService() {
        val intent = Intent(this, NetworkService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        isRunningState.value = true
        Toast.makeText(this, "Monitoring Started 🚀", Toast.LENGTH_SHORT).show()
    }

    private fun stopNetworkService() {
        stopService(Intent(this, NetworkService::class.java))
        isRunningState.value = false
        statsState.value = NetworkStats()
        Toast.makeText(this, "Monitoring Stopped 🛑", Toast.LENGTH_SHORT).show()
    }
}

data class NetworkStats(
    val down: String = "0 B/s",
    val up: String = "0 B/s",
    val today: String = "0 KB"
)

@Composable
fun BitsTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF64B5F6),
            secondary = Color(0xFF81C784),
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E)
        ),
        content = content
    )
}

@Composable
fun BitsTrackUI(
    stats: NetworkStats,
    isRunning: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "BitsTrack 🚀",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = if (isRunning) "Monitoring Active" else "Service Stopped",
                color = if (isRunning) Color(0xFF81C784) else Color(0xFFE57373),
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(32.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatRow("Download", stats.down, Color(0xFF64B5F6))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color.Gray.copy(alpha = 0.2f))
                    StatRow("Upload", stats.up, Color(0xFFBA68C8))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color.Gray.copy(alpha = 0.2f))
                    StatRow("Today Usage", stats.today, Color(0xFF81C784))
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            if (!isRunning) {
                GradientButton("Start Monitoring", listOf(Color(0xFF2196F3), Color(0xFF00BCD4)), onStart)
            } else {
                GradientButton("Stop Monitoring", listOf(Color(0xFFF44336), Color(0xFFE91E63)), onStop)
            }
        }
    }
}

@Composable
fun StatRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.Gray, fontSize = 14.sp)
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GradientButton(text: String, colors: List<Color>, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        contentPadding = PaddingValues(),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(colors))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
