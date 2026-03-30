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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.*

class MainActivity : ComponentActivity() {

    private val statsState = mutableStateOf(NetworkStats())
    private val isRunningState = mutableStateOf(false)
    private val isOverlayEnabledState = mutableStateOf(false)
    private val monthlyLimitState = mutableStateOf(0f)
    private val isDailyLimitEnabledState = mutableStateOf(false)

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkServiceStatus()
        loadSettings()

        setContent {
            BitsTrackTheme {
                BitsTrackUI(
                    stats = statsState.value,
                    isRunning = isRunningState.value,
                    isOverlayEnabled = isOverlayEnabledState.value,
                    monthlyLimit = monthlyLimitState.value,
                    isDailyLimitEnabled = isDailyLimitEnabledState.value,
                    onStart = { handleStartClick() },
                    onStop = { stopNetworkService() },
                    onToggleOverlay = { toggleOverlay(it) },
                    onUpdateLimit = { updateMonthlyLimit(it) },
                    onToggleDailyLimit = { toggleDailyLimit(it) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkServiceStatus()
        ContextCompat.registerReceiver(
            this, receiver, IntentFilter(NetworkService.ACTION_STATS_UPDATE), ContextCompat.RECEIVER_NOT_EXPORTED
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

    private fun loadSettings() {
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        isOverlayEnabledState.value = prefs.getBoolean("overlay_enabled", false)
        
        val statsPrefs = getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE)
        monthlyLimitState.value = statsPrefs.getFloat(NetworkService.KEY_MONTHLY_LIMIT, 0f)
        isDailyLimitEnabledState.value = statsPrefs.getBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, false)
        
        statsState.value = statsState.value.copy(
            todayBytes = statsPrefs.getLong("today_bytes", 0L),
            monthlyBytes = statsPrefs.getLong("monthly_bytes", 0L)
        )
    }

    private fun updateMonthlyLimit(limit: Float) {
        monthlyLimitState.value = limit
        getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE).edit()
            .putFloat(NetworkService.KEY_MONTHLY_LIMIT, limit).apply()
    }

    private fun toggleDailyLimit(enabled: Boolean) {
        isDailyLimitEnabledState.value = enabled
        getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, enabled).apply()
    }

    private fun toggleOverlay(enabled: Boolean) {
        if (enabled && !Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, 102)
            return
        }
        isOverlayEnabledState.value = enabled
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("overlay_enabled", enabled).apply()
        if (isRunningState.value) {
            if (enabled) startService(Intent(this, OverlayService::class.java))
            else stopService(Intent(this, OverlayService::class.java))
        }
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 102 && Settings.canDrawOverlays(this)) toggleOverlay(true)
    }

    private fun startNetworkService() {
        val intent = Intent(this, NetworkService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
        if (isOverlayEnabledState.value) startService(Intent(this, OverlayService::class.java))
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
    val today: String = "0 KB",
    val todayBytes: Long = 0L,
    val monthlyBytes: Long = 0L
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
    isOverlayEnabled: Boolean,
    monthlyLimit: Float,
    isDailyLimitEnabled: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onUpdateLimit: (Float) -> Unit,
    onToggleDailyLimit: (Boolean) -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("BitsTrack 🚀", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text("Real-time Network Monitor", fontSize = 14.sp, color = Color.Gray)
            
            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    StatusIndicator(isRunning)
                    Text(stats.down, fontSize = 42.sp, fontWeight = FontWeight.Black, color = if (isRunning) MaterialTheme.colorScheme.primary else Color.Gray)
                    Text("Current Download", fontSize = 12.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        SmallStatItem("Upload", stats.up, Color(0xFFBA68C8))
                        SmallStatItem("Today", stats.today, Color(0xFF81C784))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            UsageCard("Monthly Usage", stats.monthlyBytes, monthlyLimit)
            
            if (isDailyLimitEnabled) {
                val daysInMonth = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH)
                UsageCard("Daily Usage", stats.todayBytes, monthlyLimit / daysInMonth)
            }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsItem("Monthly Data Limit (GB)") {
                var text by remember { mutableStateOf(if (monthlyLimit > 0) monthlyLimit.toString() else "") }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; onUpdateLimit(it.toFloatOrNull() ?: 0f) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(100.dp),
                    singleLine = true
                )
            }

            SettingsToggle("Enable Daily Limit", isDailyLimitEnabled, onToggleDailyLimit)
            SettingsToggle("Enable Floating Speed", isOverlayEnabled, onToggleOverlay)

            Spacer(modifier = Modifier.height(24.dp))

            if (!isRunning) PremiumButton("Start Monitoring", Icons.Default.PlayArrow, listOf(Color(0xFF2196F3), Color(0xFF00BCD4)), onStart)
            else PremiumButton("Stop Monitoring", Icons.Default.Refresh, listOf(Color(0xFFF44336), Color(0xFFE91E63)), onStop)
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun UsageCard(title: String, usedBytes: Long, limitGB: Float) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))
            val usedGB = usedBytes.toDouble() / (1024 * 1024 * 1024)
            val progress = if (limitGB > 0) (usedGB / limitGB).toFloat().coerceIn(0f, 1f) else 0f
            
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = if (progress > 0.9f) Color.Red else MaterialTheme.colorScheme.primary,
                trackColor = Color.Gray.copy(alpha = 0.2f)
            )
            
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(String.format("%.2f / %.1f GB", usedGB, limitGB), fontSize = 13.sp, color = Color.Gray)
                Text(String.format("%.0f%%", progress * 100), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (limitGB > 0) {
                Text(String.format("Remaining: %.2f GB", (limitGB - usedGB).coerceAtLeast(0.0)), fontSize = 12.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
fun SettingsItem(label: String, content: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = FontWeight.Medium)
        content()
    }
}

@Composable
fun SettingsToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun StatusIndicator(active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(CircleShape).background(if (active) Color(0xFF81C784).copy(alpha = 0.1f) else Color(0xFFE57373).copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (active) Color(0xFF81C784) else Color(0xFFE57373)))
        Spacer(modifier = Modifier.width(8.dp))
        Text(if (active) "ACTIVE" else "STOPPED", fontSize = 10.sp, fontWeight = FontWeight.Black, color = if (active) Color(0xFF81C784) else Color(0xFFE57373))
    }
}

@Composable
fun SmallStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
fun PremiumButton(text: String, icon: ImageVector, colors: List<Color>, onClick: () -> Unit) {
    Button(onClick = onClick, contentPadding = PaddingValues(), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(60.dp)) {
        Box(modifier = Modifier.fillMaxSize().background(Brush.horizontalGradient(colors)).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
