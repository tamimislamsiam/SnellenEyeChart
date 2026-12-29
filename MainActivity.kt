package com.clinical.snellenchart

import android.app.Activity
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val clinicalScheme = lightColorScheme(
                primary = Color(0xFF0F62FE),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDCE8FF),
                onPrimaryContainer = Color(0xFF002B75),
                surface = Color.White,
                background = Color(0xFFF4F6F9)
            )
            MaterialTheme(colorScheme = clinicalScheme) {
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

    val accent = Color(0xFF0F62FE)
    val screenBg = if (lowGlare) Color(0xFFECEFF3) else Color(0xFFF8FAFC)
    val chartCardBg = if (lowGlare) Color(0xFFF3F4F6) else Color.White
    val textPrimary = Color(0xFF0F172A)
    val textSecondary = Color(0xFF64748B)

    DisposableEffect(mode, lowGlare) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: -1f
        if (mode == AppMode.NEAR && lowGlare) {
            window?.attributes = window?.attributes?.apply { screenBrightness = 0.5f }
        } else {
            window?.attributes = window?.attributes?.apply { screenBrightness = -1f }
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
            .background(screenBg)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Eye Test",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = textPrimary
                )
                Text(
                    text = if (mode == AppMode.NEAR) "Near Vision • 40 cm" else "Distance • ${distanceMeters.toInt()} m",
                    fontSize = 12.sp,
                    color = textSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { seed++ },
                    shape = RoundedCornerShape(10.dp),
                    color = accent,
                    contentColor = Color.White
                ) {
                    Text(
                        text = "Shuffle",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
                Surface(
                    onClick = { showControls = !showControls },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Text(
                        text = if (showControls) "Hide" else "Controls",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showControls) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(3.dp)
                    ) {
                        val modes = listOf(AppMode.DISTANCE to "Distance (1–3m)", AppMode.NEAR to "Near (40 cm)")
                        modes.forEach { (m, label) ->
                            val selected = mode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable {
                                        mode = m
                                        if (m == AppMode.DISTANCE && optotype == Optotype.JAEGER) {
                                            optotype = Optotype.TUMBLING_E
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) accent else textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (mode == AppMode.DISTANCE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1f, 2f, 3f).forEach { d ->
                                val selected = distanceMeters == d
                                Surface(
                                    onClick = { distanceMeters = d },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) Color(0xFFDCE8FF) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (selected) accent else Color(0xFFE2E8F0)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                        Text(
                                            text = "${d.toInt()} Meter${if (d > 1f) "s" else ""}",
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accent else textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Hold at 40 cm (~16 in). Test one eye at a time.",
                            fontSize = 12.sp,
                            color = textSecondary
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
                            val selected = optotype == type
                            Surface(
                                onClick = { optotype = type },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) accent else Color(0xFFF1F5F9)
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else textPrimary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            onClick = { lowGlare = !lowGlare },
                            shape = RoundedCornerShape(8.dp),
                            color = if (lowGlare) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
                        ) {
                            Text(
                                text = if (lowGlare) "Soft Light" else "Bright",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (lowGlare) Color(0xFF166534) else textSecondary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Scale ${(calibrationFactor * 100).roundToInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            modifier = Modifier.width(74.dp)
                        )
                        Slider(
                            value = calibrationFactor,
                            onValueChange = { calibrationFactor = it },
                            valueRange = 0.7f..1.3f,
                            modifier = Modifier.weight(1f).height(24.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color(0xFFE2E8F0)
                            )
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(18.dp),
            color = chartCardBg,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFEF2F2))
                                    .padding(vertical = 10.dp, horizontal = 8.dp)
                                else Modifier
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isWhoCutoff) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFDC2626))
                                )
                            }
                            Text(
                                text = if (mode == AppMode.NEAR) "${level.nearTag}  •  ${level.label}  •  ${"%.2f".format(heightMm)} mm"
                                else "${level.label}  •  ${"%.2f".format(heightMm)} mm",
                                fontSize = 11.sp,
                                color = if (isWhoCutoff) Color(0xFFB91C1C) else textSecondary,
                                fontWeight = if (isWhoCutoff) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        val rng = remember(seed, idx) { Random(seed * 100 + idx) }

                        when (optotype) {
                            Optotype.JAEGER -> {
                                val exactSp = with(density) { (heightPx / fontScale).toSp() }
                                Text(
                                    text = level.sampleText,
                                    fontSize = exactSp,
                                    lineHeight = exactSp * 1.4f,
                                    color = Color.Black,
                                    fontFamily = FontFamily.SansSerif
                                )
                            }
                                                        Optotype.SNELLEN -> {
                                val exactSp = with(density) { (heightPx / fontScale).toSp() }
                                val count = when {
                                    level.denominator >= 200 -> 2
                                    level.denominator >= 100 -> 4
                                    else -> 5
                                }
                                val word = (0 until count).map { SLOAN_LETTERS[rng.nextInt(SLOAN_LETTERS.size)] }.joinToString(" ")
                                Text(
                                    text = word,
                                    fontSize = exactSp,
                                    lineHeight = exactSp * 1.25f,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Optotype.TUMBLING_E -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (heightPx * 0.8f).toDp() })) {
                                    repeat(5) {
                                        CrispTumblingE(sizePx = heightPx, direction = rng.nextInt(4), color = Color.Black)
                                    }
                                }
                            }
                            Optotype.LANDOLT_C -> {
                                                                    Row(horizontalArrangement = Arrangement.spacedBy(with(density) { (heightPx * 0.8f).toDp() })) {
                                        repeat(5) {
                                            CrispLandoltC(sizePx = heightPx, direction = rng.nextInt(4), color = Color.Black)
                                        }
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
