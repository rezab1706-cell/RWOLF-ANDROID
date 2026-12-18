package com.rwolf.cnc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import java.io.BufferedReader
import java.io.InputStreamReader

private val Bg = Color(0xFF0B1018)
private val Panel = Color(0xFF151E2B)
private val Accent = Color(0xFF21D4A4)
private val Muted = Color(0xFF91A0B4)
private val Warn = Color(0xFFFFB454)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RwolfApp() }
    }
}

class RwolfViewModel : ViewModel() {
    var connection by mutableStateOf("قطع")
    var transport by mutableStateOf("USB OTG")
    var fileName by mutableStateOf("هنوز فایلی انتخاب نشده")
    var gcode by mutableStateOf<List<String>>(emptyList())
    var progress by mutableFloatStateOf(0f)
    var running by mutableStateOf(false)
    var laser by mutableStateOf(false)
    var drivers by mutableStateOf(false)
    var xSpeed by mutableFloatStateOf(800f)
    var ySpeed by mutableFloatStateOf(800f)
    var zSpeed by mutableFloatStateOf(300f)
    var xPos by mutableFloatStateOf(0f)
    var yPos by mutableFloatStateOf(0f)
    var zPos by mutableFloatStateOf(0f)
    var status by mutableStateOf("آماده اتصال")
    var wifiHost by mutableStateOf("192.168.4.1")
    var wifiPort by mutableStateOf("23")
    var selectedUri: Uri? = null

    fun loadText(name: String, text: String) {
        fileName = name
        gcode = text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith(";") && !it.startsWith("(") }
        progress = 0f
        status = "${gcode.size} خط G-code بارگذاری شد"
    }
    fun markSent() {
        if (gcode.isNotEmpty()) progress = (progress + 1f / gcode.size).coerceAtMost(1f)
    }
}

@Composable
fun RwolfApp(vm: RwolfViewModel = viewModel()) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    vm.loadText(uri.lastPathSegment ?: "G-code", reader.readText())
                }
            } catch (e: Exception) { vm.status = "خطا در خواندن فایل: ${e.message}" }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Accent, background = Bg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("RWOLF", color = Accent, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("CNC CONTROL STUDIO  •  ANDROID", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                }
                Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
                    Text("v0.1.0", color = Muted, modifier = Modifier.padding(10.dp), fontSize = 11.sp)
                }
            }

            SectionCard("اتصال کنترلر", Icons.Default.SettingsEthernet) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = vm.transport == "USB OTG", onClick = { vm.transport = "USB OTG" }, label = { Text("USB OTG") })
                    FilterChip(selected = vm.transport == "Wi-Fi", onClick = { vm.transport = "Wi-Fi" }, label = { Text("Wi-Fi") })
                }
                if (vm.transport == "Wi-Fi") {
                    OutlinedTextField(vm.wifiHost, { vm.wifiHost = it }, label = { Text("IP کنترلر") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(vm.wifiPort, { vm.wifiPort = it }, label = { Text("Port") }, modifier = Modifier.fillMaxWidth())
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("وضعیت: ${vm.connection}", color = if (vm.connection == "متصل") Accent else Warn, modifier = Modifier.weight(1f))
                    Button(onClick = { vm.status = "لایه اتصال آماده است؛ درایور ارتباط در مرحله بعد تکمیل می‌شود" }) { Text("اتصال") }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { vm.connection = "قطع"; vm.status = "اتصال قطع شد" }) { Text("قطع") }
                }
            }

            SectionCard("نمایش مسیر و طرح", Icons.Default.GridOn) {
                Text(vm.fileName, color = Muted, fontSize = 12.sp)
                ToolpathPreview(lines = vm.gcode)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { picker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("باز کردن فایل")
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${vm.gcode.size} خط", color = Muted, fontSize = 12.sp)
                }
                LinearProgressIndicator(progress = { vm.progress }, modifier = Modifier.fillMaxWidth(), color = Accent)
                Text("پیشرفت: ${(vm.progress * 100).toInt()}٪", color = Muted, fontSize = 12.sp)
            }

            SectionCard("کنترل دستی محورها", Icons.Default.Gamepad) {
                AxisControl("X", vm.xPos, { vm.xPos = it }, vm.xSpeed, { vm.xSpeed = it }, "حرکت X")
                AxisControl("Y", vm.yPos, { vm.yPos = it }, vm.ySpeed, { vm.ySpeed = it }, "حرکت Y")
                AxisControl("Z", vm.zPos, { vm.zPos = it }, vm.zSpeed, { vm.zSpeed = it }, "حرکت Z")
                Text("موقعیت نمایش‌داده‌شده فعلاً محلی است و تا اتصال واقعی کنترلر، از دستگاه خوانده نمی‌شود.", color = Warn, fontSize = 11.sp)
            }

            SectionCard("کنترل اجرا و خروجی", Icons.Default.Tune) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("فعال‌سازی درایورها")
                        Text(if (vm.drivers) "فعال" else "غیرفعال", color = Muted, fontSize = 11.sp)
                    }
                    Switch(vm.drivers, { vm.drivers = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("لیزر")
                        Text("فقط پس از تکمیل ایمنی و اتصال سخت‌افزار", color = Muted, fontSize = 11.sp)
                    }
                    Switch(vm.laser, { vm.laser = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { vm.running = true; vm.status = "اجرای واقعی هنوز به Firmware هماهنگ نیاز دارد" }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.PlayArrow, null); Text("شروع")
                    }
                    OutlinedButton(onClick = { vm.running = false; vm.status = "مکث درخواست شد" }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Pause, null); Text("مکث")
                    }
                    Button(onClick = { vm.running = false; vm.laser = false; vm.status = "توقف درخواست شد" }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9D3434)), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Stop, null); Text("توقف")
                    }
                }
            }
            Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text("وضعیت: ${vm.status}", color = Muted, modifier = Modifier.padding(12.dp), fontSize = 12.sp)
            }
            Text("RWOLF • کنترل هوشمند حکاکی و CNC", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
fun SectionCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            content()
        }
    }
}

@Composable
fun AxisControl(axis: String, position: Float, onPosition: (Float) -> Unit, speed: Float, onSpeed: (Float) -> Unit, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$axis  •  ${position.toInt()} mm", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("سرعت ${speed.toInt()}", color = Muted, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onPosition(position - 1f) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("−") }
            OutlinedButton(onClick = { onPosition(position + 1f) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("+") }
            Text("حرکت آزمایشی", color = Muted, fontSize = 10.sp)
        }
        Slider(value = speed, onValueChange = onSpeed, valueRange = 50f..3000f)
    }
}

@Composable
fun ToolpathPreview(lines: List<String>) {
    Canvas(Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF0A111B), RoundedCornerShape(12.dp)).border(1.dp, Color(0xFF263448), RoundedCornerShape(12.dp))) {
        val step = 24.dp.toPx()
        var x = 0f
        var y = 0f
        val points = mutableListOf<Offset>()
        points.add(Offset(size.width / 2, size.height / 2))
        lines.take(3000).forEach { line ->
            val mx = Regex("""X(-?\d+(?:\.\d+)?)""").find(line)?.groupValues?.get(1)?.toFloatOrNull()
            val my = Regex("""Y(-?\d+(?:\.\d+)?)""").find(line)?.groupValues?.get(1)?.toFloatOrNull()
            if (mx != null) x = mx
            if (my != null) y = my
            points.add(Offset(size.width / 2 + x * step / 10f, size.height / 2 - y * step / 10f))
        }
        for (gx in 0..(size.width / step).toInt()) drawLine(Color(0xFF1A2A3B), Offset(gx * step, 0f), Offset(gx * step, size.height), 1f)
        for (gy in 0..(size.height / step).toInt()) drawLine(Color(0xFF1A2A3B), Offset(0f, gy * step), Offset(size.width, gy * step), 1f)
        if (points.size > 1) {
            val path = Path()
            path.moveTo(points.first().x.coerceIn(0f, size.width), points.first().y.coerceIn(0f, size.height))
            points.drop(1).forEach { p -> path.lineTo(p.x.coerceIn(0f, size.width), p.y.coerceIn(0f, size.height)) }
            drawPath(path, Accent, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
        }
        drawCircle(Color(0xFFFFB454), 5f, Offset(size.width / 2, size.height / 2))
    }
}
