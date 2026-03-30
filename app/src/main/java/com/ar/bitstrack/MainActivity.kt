package com.ar.bitstrack

import android.Manifest
import android.app.ActivityManager
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, 101)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        } else {
            startNetworkService()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 101) {
            if (Settings.canDrawOverlays(this)) {
                handleStartClick()
            } else {
                Toast.makeText(this, "Overlay permission required", Toast.LENGTH_SHORT).show()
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
        startService(Intent(this, OverlayService::class.java))
        isRunningState.value = true
        Toast.makeText(this, "Monitoring Started 🚀", Toast.LENGTH_SHORT).show()
    }

    private fun stopNetworkService() {
        stopService(Intent(this, NetworkService::class.java))
        stopService(Intent(this, OverlayService::class.java))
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
            surface = Color(0xFF1E1E1E),
            onSurface = Color.White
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
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Section
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "BitsTrack 🚀",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Real-time Network Monitor",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )
            }

            // Stats Card Section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                elevation = CardDefaults.cardElevation(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusIndicator(isRunning)
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    // Down Speed (Large)
                    Text(
                        text = stats.down,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isRunning) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "Current Download",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SmallStatItem("Upload", stats.up, Color(0xFFBA68C8))
                        Box(modifier = Modifier.width(1.dp).height(40.dp).background(Color.Gray.copy(alpha = 0.2f)))
                        SmallStatItem("Today", stats.today, Color(0xFF81C784))
                    }
                }
            }

            // Button Section
            Box(modifier = Modifier.padding(bottom = 24.dp)) {
                if (!isRunning) {
                    PremiumButton(
                        text = "Start Monitoring",
                        icon = Icons.Default.PlayArrow,
                        colors = listOf(Color(0xFF2196F3), Color(0xFF00BCD4)),
                        onClick = onStart
                    )
                } else {
                    PremiumButton(
                        text = "Stop Monitoring",
                        icon = Icons.Default.Refresh,
                        colors = listOf(Color(0xFFF44336), Color(0xFFE91E63)),
                        onClick = onStop
                    )
                }
            }
        }
    }
}

@Composable
fun StatusIndicator(active: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) Color(0xFF81C784).copy(alpha = 0.1f) else Color(0xFFE57373).copy(alpha = 0.1f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF81C784) else Color(0xFFE57373))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (active) "ACTIVE" else "STOPPED",
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = if (active) Color(0xFF81C784) else Color(0xFFE57373),
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun SmallStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.Gray,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun PremiumButton(
    text: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        contentPadding = PaddingValues(),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(colors))
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
