package com.clinical.snellenchart

import android.app.Activity
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                EyeChartApp()
            }
        }
    }
}

enum class AppMode { DISTANCE, NEAR }
enum class Optotype { SNELLEN, TUMBLING_E, LANDOLT_C, JAEGER }

data class AcuityLevel(
    val label: String,
    val denominator: Int,
    val nearTag: String = "",
    val sampleText: String = ""
)

val DISTANCE_LEVELS = listOf(
    AcuityLevel("20/200", 200),
    AcuityLevel("20/100", 100),
    AcuityLevel("20/70", 70),
    AcuityLevel("20/50", 50),
    AcuityLevel("20/40", 40),
    AcuityLevel("20/30", 30),
    AcuityLevel("20/25", 25),
    AcuityLevel("20/20", 20)
)

val NEAR_LEVELS = listOf(
    AcuityLevel("20/100", 100, "N14 / J10", "Fresh morning air feels great on a long walk."),
    AcuityLevel("20/80", 80, "N12 / J9", "Keep the screen steady at forty centimeters."),
    AcuityLevel("20/60", 60, "N10 / J7", "Read each line without squinting or leaning in."),
    AcuityLevel("20/50", 50, "N8 / J6", "Cover your left eye gently with your palm."),
    AcuityLevel("20/40", 40, "N6 / J5 • WHO Cutoff", "If this line looks blurry, get your eyes checked."),
    AcuityLevel("20/30", 30, "N5 / J3", "Good near vision keeps small text sharp and clear."),
    AcuityLevel("20/20", 20, "N4.5 / J1", "Normal near vision at forty centimeters reading distance.")
)

private val SLOAN_LETTERS = listOf('C', 'D', 'H', 'K', 'N', 'O', 'R', 'S', 'V', 'Z')

@Composable
fun EyeChartApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val metrics = context.resources.displayMetrics
    val defaultPxPerMm = remember { ((metrics.xdpi + metrics.ydpi) / 2f) / 25.4f }

    var calibrationFactor by remember { mutableFloatStateOf(1.0f) }
    val pxPerMm = defaultPxPerMm * calibrationFactor

    var mode by remember { mutableStateOf(AppMode.NEAR) }
    var distanceMeters by remember { mutableFloatStateOf(3f) }
    var optotype by remember { mutableStateOf(Optotype.TUMBLING_E) }
    var lowGlare by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var seed by remember { mutableIntStateOf(0) }

    val bgColor = if (lowGlare) Color(0xFFF0F0F0) else Color.White
    val fgColor = Color.Black

    DisposableEffect(mode) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: -1f
        if (mode == AppMode.NEAR) {
            window?.attributes = window?.attributes?.apply { screenBrightness = 0.5f }
        }
        onDispose {
            window?.attributes = window?.attributes?.apply { screenBrightness = originalBrightness }
        }
    }

    val effectiveDistanceMm = if (mode == AppMode.NEAR) 400f else distanceMeters * 1000f
    val base2020HeightMm = effectiveDistanceMm * 2f * tan(Math.toRadians(2.5 / 60.0)).toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (mode == AppMode.NEAR) "Near Vision (40 cm)" else "Distance (${distanceMeters.toInt()} m)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = fgColor
            )
            TextButton(onClick = { showControls = !showControls }) {
                Text(if (showControls) "Hide Controls" else "Show Controls")
            }
        }

        if (showControls) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == AppMode.DISTANCE,
                    onClick = {
                        mode = AppMode.DISTANCE
                        if (optotype == Optotype.JAEGER) optotype = Optotype.TUMBLING_E
                    },
                    label = { Text("Distance (1-3m)") }
                )
                FilterChip(
                    selected = mode == AppMode.NEAR,
                    onClick = { mode = AppMode.NEAR },
                    label = { Text("Near (40 cm)") }
                )
                FilterChip(
                    selected = lowGlare,
                    onClick = { lowGlare = !lowGlare },
                    label = { Text(if (lowGlare) "Anti-Glare ON" else "Pure White") }
                )
            }

            if (mode == AppMode.DISTANCE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f, 2f, 3f).forEach { d ->
                        FilterChip(
                            selected = distanceMeters == d,
                            onClick = { distanceMeters = d },
                            label = { Text("${d.toInt()} m") }
                        )
                    }
                }
            } else {
                Text(
                    text = "Hold at 40 cm (~16 in). Test one eye at a time without squinting or leaning back.",
                    fontSize = 12.sp,
                    color = Color(0xFF444444),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val options = if (mode == AppMode.NEAR) {
                    listOf(Optotype.TUMBLING_E to "E", Optotype.LANDOLT_C to "C", Optotype.JAEGER to "Text")
                } else {
                    listOf(Optotype.TUMBLING_E to "E", Optotype.LANDOLT_C to "C", Optotype.SNELLEN to "ABC")
                }
                options.forEach { (type, title) ->
                    FilterChip(
                        selected = optotype == type,
                        onClick = { optotype = type },
                        label = { Text(title) }
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(onClick = { seed++ }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("Shuffle", fontSize = 12.sp)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Calibrate (${(calibrationFactor * 100).roundToInt()}%)", fontSize = 12.sp, color = fgColor)
                Slider(
                    value = calibrationFactor,
                    onValueChange = { calibrationFactor = it },
                    valueRange = 0.7f..1.3f,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            HorizontalDivider(color = Color.LightGray)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val levels = if (mode == AppMode.NEAR) NEAR_LEVELS else DISTANCE_LEVELS
            val density = LocalDensity.current

            levels.forEachIndexed { idx, level ->
                val heightMm = base2020HeightMm * (level.denominator / 20f)
                val heightPx = (heightMm * pxPerMm).roundToInt().coerceAtLeast(5)
                val isWhoCutoff = mode == AppMode.NEAR && level.denominator == 40

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isWhoCutoff) Modifier
                                .border(1.dp, Color(0xFFD32F2F), RoundedCornerShape(6.dp))
                                .padding(8.dp)
                            else Modifier
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (mode == AppMode.NEAR) "${level.nearTag} (${level.label}) — ${"%.2f".format(heightMm)} mm"
                        else "${level.label} — ${"%.2f".format(heightMm)} mm",
                        fontSize = 11.sp,
                        color = if (isWhoCutoff) Color(0xFFD32F2F) else Color.Gray,
                        fontWeight = if (isWhoCutoff) FontWeight.Bold else FontWeight.Normal
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    val rng = remember(seed, idx) { Random(seed * 100 + idx) }

                    when (optotype) {
                        Optotype.JAEGER -> {
                            val exactSp = with(density) { (heightPx / fontScale).toSp() }
                            Text(
                                text = level.sampleText,
                                fontSize = exactSp,
                                lineHeight = exactSp * 1.35f,
                                color = fgColor,
                                fontFamily = FontFamily.SansSerif
                            )
                        }
                        Optotype.SNELLEN -> {
                            val exactSp = with(density) { (heightPx / fontScale).toSp() }
                            val word = (0 until 5).map { SLOAN_LETTERS[rng.nextInt(SLOAN_LETTERS.size)] }.joinToString(" ")
                            Text(
                                text = word,
                                fontSize = exactSp,
                                fontWeight = FontWeight.Bold,
                                color = fgColor,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Optotype.TUMBLING_E -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (heightPx * 0.8f).toDp() })) {
                                repeat(5) {
                                    CrispTumblingE(sizePx = heightPx, direction = rng.nextInt(4), color = fgColor)
                                }
                            }
                        }
                        Optotype.LANDOLT_C -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (heightPx * 0.8f).toDp() })) {
                                repeat(5) {
                                    CrispLandoltC(sizePx = heightPx, direction = rng.nextInt(4), color = fgColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrispTumblingE(sizePx: Int, direction: Int, color: Color) {
    val density = LocalDensity.current
    val sizeDp = with(density) { sizePx.toDp() }
    val strokePx = (sizePx / 5f).roundToInt().coerceAtLeast(1)

    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = sizePx.toFloat()
        val s = strokePx.toFloat()
        val paint = Paint().apply {
            this.color = color.toArgb()
            isAntiAlias = false
            style = Paint.Style.FILL
        }
        drawContext.canvas.nativeCanvas.apply {
            save()
            rotate(direction * 90f, w / 2f, w / 2f)
            drawRect(0f, 0f, s, w, paint)
            drawRect(0f, 0f, w, s, paint)
            drawRect(0f, (w - s) / 2f, w, (w + s) / 2f, paint)
            drawRect(0f, w - s, w, w, paint)
            restore()
        }
    }
}

@Composable
fun CrispLandoltC(sizePx: Int, direction: Int, color: Color) {
    val density = LocalDensity.current
    val sizeDp = with(density) { sizePx.toDp() }
    val strokePx = (sizePx / 5f).roundToInt().coerceAtLeast(1)

    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = sizePx.toFloat()
        val s = strokePx.toFloat()
        val paint = Paint().apply {
            this.color = color.toArgb()
            isAntiAlias = false
            style = Paint.Style.FILL
        }
        drawContext.canvas.nativeCanvas.apply {
            save()
            rotate(direction * 90f, w / 2f, w / 2f)
            drawRect(0f, 0f, w, s, paint)
            drawRect(0f, w - s, w, w, paint)
            drawRect(0f, 0f, s, w, paint)
            drawRect(w - s, 0f, w, (w - s) / 2f, paint)
            drawRect(w - s, (w + s) / 2f, w, w, paint)
            restore()
        }
    }
}
