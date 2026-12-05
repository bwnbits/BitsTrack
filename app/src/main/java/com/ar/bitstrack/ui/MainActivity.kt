package com.ar.bitstrack.ui

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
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
import com.ar.bitstrack.service.NetworkService
import com.ar.bitstrack.service.OverlayService
import com.ar.bitstrack.settings.SettingsActivity
import com.ar.bitstrack.ui.theme.BitsTrackTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val statsState = mutableStateOf(NetworkStats())
    private val isRunningState = mutableStateOf(false)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NetworkService.ACTION_STATS_UPDATE) {
                statsState.value = NetworkStats(
                    down = intent.getStringExtra(NetworkService.EXTRA_SPEED_DOWN) ?: "0 B/s",
                    up = intent.getStringExtra(NetworkService.EXTRA_SPEED_UP) ?: "0 B/s",
                    today = intent.getStringExtra(NetworkService.EXTRA_TODAY_USAGE) ?: "0 KB",
                    todayBytes = intent.getLongExtra(NetworkService.EXTRA_TODAY_USAGE_BYTES, 0L),
                    monthlyBytes = intent.getLongExtra(NetworkService.EXTRA_MONTHLY_USAGE_BYTES, 0L)
                )
            }
        }
    }

    private val themeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_THEME_CHANGED) {
                val newTheme = intent.getStringExtra(EXTRA_THEME)
                if (!newTheme.isNullOrBlank()) {
                    viewModel.updateTheme(newTheme)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkServiceStatus()
        ContextCompat.registerReceiver(
            this,
            themeReceiver,
            IntentFilter(ACTION_THEME_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            val theme by viewModel.theme.collectAsState()
            val isDark = when (theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            BitsTrackTheme(darkTheme = isDark) {
                BitsTrackUI(
                    stats = statsState.value,
                    isRunning = isRunningState.value,
                    onStart = { handleStartClick() },
                    onStop = { stopNetworkService() },
                    onOpenSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkServiceStatus()

        val filter = IntentFilter(NetworkService.ACTION_STATS_UPDATE)
        ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(receiver)
        } catch (_: Exception) {}
    }

    private fun checkServiceStatus() {
        isRunningState.value = NetworkService.isRunning
    }

    private fun handleStartClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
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

        if (viewModel.overlayEnabled.value) {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, OverlayService::class.java))
            } else {
                showOverlayPermissionDialog()
            }
        }

        isRunningState.value = true
        Toast.makeText(this, "Monitoring Started 🚀", Toast.LENGTH_SHORT).show()
    }

    private fun showOverlayPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("Overlay Permission")
            .setMessage("Floating speed indicator requires overlay permission.")
            .setPositiveButton("Settings") { _, _ ->
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun stopNetworkService() {
        stopService(Intent(this, NetworkService::class.java))
        stopService(Intent(this, OverlayService::class.java))

        isRunningState.value = false
        statsState.value = NetworkStats()

        Toast.makeText(this, "Monitoring Stopped 🛑", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(themeReceiver)
        } catch (_: Exception) {}
    }

    companion object {
        private const val ACTION_THEME_CHANGED = "com.ar.bitstrack.THEME_CHANGED"
        private const val EXTRA_THEME = "theme"
    }
}

/* -------------------- DATA -------------------- */

data class NetworkStats(
    val down: String = "0 B/s",
    val up: String = "0 B/s",
    val today: String = "0 KB",
    val todayBytes: Long = 0L,
    val monthlyBytes: Long = 0L
)

/* -------------------- UI -------------------- */

@Composable
fun BitsTrackUI(
    stats: NetworkStats,
    isRunning: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("BitsTrack 🚀", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Real-time Network Monitor", fontSize = 14.sp, color = Color.Gray)
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusIndicator(isRunning)

                    Text(
                        stats.down,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isRunning) MaterialTheme.colorScheme.primary else Color.Gray
                    )

                    Text("Current Download", fontSize = 12.sp, color = Color.Gray)

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SmallStatItem("Upload", stats.up, Color(0xFFBA68C8))
                        SmallStatItem("Today", stats.today, Color(0xFF81C784))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (!isRunning) {
                PremiumButton("Start Monitoring", Icons.Default.PlayArrow,
                    listOf(Color(0xFF2196F3), Color(0xFF00BCD4)), onStart)
            } else {
                PremiumButton("Stop Monitoring", Icons.Default.Refresh,
                    listOf(Color(0xFFF44336), Color(0xFFE91E63)), onStop)
            }
        }
    }
}

@Composable
fun StatusIndicator(active: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (active) Color(0xFF81C784).copy(0.1f)
                else Color(0xFFE57373).copy(0.1f)
            )
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF81C784) else Color(0xFFE57373))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(if (active) "ACTIVE" else "STOPPED", fontSize = 10.sp)
    }
}

@Composable
fun SmallStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 11.sp, color = Color.Gray)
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
        modifier = Modifier.fillMaxWidth().height(60.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Color.White)
                Spacer(modifier = Modifier.width(12.dp))
                Text(text, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}