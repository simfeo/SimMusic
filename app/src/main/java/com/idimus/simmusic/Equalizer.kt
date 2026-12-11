package com.idimus.simmusic

import android.content.Context
import android.media.audiofx.Equalizer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ln
import kotlin.math.roundToInt

/** Gain in dB at 60, 230, 910, 3600 and 14000 Hz; phones with other bands get values in between. */
enum class EqPreset(val label: Int, vararg val db: Float) {
    Flat(R.string.eq_flat, 0f, 0f, 0f, 0f, 0f),
    Bass(R.string.eq_bass, 6f, 4f, 0f, 0f, 0f),
    Treble(R.string.eq_treble, 0f, 0f, 0f, 4f, 6f),
    Vocal(R.string.eq_vocal, -2f, 0f, 4f, 3f, -1f),
    Rock(R.string.eq_rock, 5f, 2f, -1f, 3f, 5f),
    Pop(R.string.eq_pop, -1f, 2f, 4f, 2f, -1f),
    Jazz(R.string.eq_jazz, 4f, 2f, -2f, 2f, 4f),
    Classical(R.string.eq_classical, 4f, 2f, -1f, 3f, 3f),
    Electronic(R.string.eq_electronic, 5f, 3f, 0f, 2f, 5f);

    /** Level in millibels at [hz], straight line between the points on a logarithmic frequency scale. */
    fun levelAt(hz: Int): Int {
        val i = POINTS.indexOfLast { it <= hz }
        if (i < 0) return (db.first() * 100).toInt()
        if (i == POINTS.lastIndex) return (db.last() * 100).toInt()
        val t = ln(hz.toFloat() / POINTS[i]) / ln(POINTS[i + 1].toFloat() / POINTS[i])
        return ((db[i] + (db[i + 1] - db[i]) * t) * 100).roundToInt()
    }

    private companion object { val POINTS = intArrayOf(60, 230, 910, 3600, 14000) }
}

/**
 * The system equalizer on our playback session. The service attaches the session, the screen edits
 * the values; both live in one process. The effect exists only while it is on or the screen needs
 * the phone's band list, so with the equalizer off the sound takes its normal path.
 */
object Eq {
    var enabled by mutableStateOf(false); private set
    /** Null when the sliders were moved by hand. */
    var preset by mutableStateOf<EqPreset?>(EqPreset.Flat); private set
    /** Center frequencies in Hz; empty until known, or when the phone has no equalizer. */
    var bands by mutableStateOf<List<Int>>(emptyList()); private set
    /** Per band, in millibels. */
    var levels by mutableStateOf<List<Int>>(emptyList()); private set
    var range by mutableStateOf(-1500..1500); private set
    var unsupported by mutableStateOf(false); private set

    private var session = 0
    private var fx: Equalizer? = null

    private fun prefs(c: Context) = c.getSharedPreferences("equalizer", Context.MODE_PRIVATE)

    fun attach(c: Context, sessionId: Int) {
        release()
        session = sessionId
        val p = prefs(c)
        enabled = p.getBoolean("on", false)
        val saved = p.getString("preset", EqPreset.Flat.name)
        preset = EqPreset.entries.firstOrNull { it.name == saved }
        levels = p.getString("levels", null).orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        if (enabled) open()
    }

    fun release() {
        fx?.release()
        fx = null
        session = 0
    }

    /** Creates the effect if needed and reads what the phone supports. */
    fun open() {
        if (fx != null || session == 0) return
        val e = runCatching { Equalizer(0, session) }.getOrNull()
        if (e == null || runCatching { e.numberOfBands }.getOrDefault(0) <= 0) { e?.release(); unsupported = true; return }
        unsupported = false
        fx = e
        range = e.bandLevelRange.let { it[0].toInt()..it[1].toInt() }
        bands = (0 until e.numberOfBands).map { e.getCenterFreq(it.toShort()) / 1000 }
        // Saved levels only fit the same number of bands (a restored backup may come from another phone).
        if (levels.size != bands.size) levels = levelsOf(preset ?: EqPreset.Flat)
        apply()
    }

    /** The screen is closed: an unused effect is not worth keeping. */
    fun closeIfOff() {
        if (enabled) return
        fx?.release()
        fx = null
    }

    private fun levelsOf(p: EqPreset) = bands.map { p.levelAt(it).coerceIn(range) }

    private fun apply() {
        val e = fx ?: return
        runCatching {
            levels.forEachIndexed { i, l -> e.setBandLevel(i.toShort(), l.toShort()) }
            e.enabled = enabled
        }
    }

    private fun save(c: Context) = prefs(c).edit()
        .putBoolean("on", enabled).putString("preset", preset?.name.orEmpty()).putString("levels", levels.joinToString(",")).apply()

    fun turn(c: Context, on: Boolean) { enabled = on; open(); apply(); save(c) }

    fun choose(c: Context, p: EqPreset) { preset = p; levels = levelsOf(p); apply(); save(c) }

    fun setLevel(c: Context, band: Int, level: Int) {
        val l = level.coerceIn(range)
        if (levels.getOrNull(band) == l) return
        preset = null
        levels = levels.toMutableList().also { it[band] = l }
        apply()
        save(c)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Eq.open() }
    DisposableEffect(Unit) { onDispose { Eq.closeIfOff() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = SevenColors.text()) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.equalizer), fontSize = 28.sp, fontWeight = FontWeight.Medium, color = SevenColors.text(), modifier = Modifier.weight(1f))
            if (!Eq.unsupported) Switch(Eq.enabled, { Eq.turn(context, it) }, colors = SwitchDefaults.colors(checkedTrackColor = SevenColors.accent, checkedThumbColor = SevenColors.onAccent))
        }
        if (Eq.unsupported) {
            Text(stringResource(R.string.eq_unsupported), color = SevenColors.secondaryText(), fontSize = 15.sp, modifier = Modifier.padding(horizontal = 24.dp))
            return@Column
        }
        val shape = RoundedCornerShape(26.dp)
        Row(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(shape).background(SevenColors.card()).padding(horizontal = 8.dp, vertical = 20.dp),
        ) {
            if (Eq.levels.size == Eq.bands.size) Eq.bands.forEachIndexed { i, hz ->
                val db = Eq.levels[i] / 100f
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%+.0f".format(db).let { if (it == "+0" || it == "-0") "0" else it }, color = SevenColors.text(), fontSize = 13.sp)
                    BandSlider(Eq.levels[i], Eq.range, Eq.enabled, freq(hz)) { Eq.setLevel(context, i, it) }
                    Text(freq(hz), color = SevenColors.secondaryText(), fontSize = 12.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPreset.entries.forEach { p ->
                val on = Eq.preset == p
                val alpha = if (Eq.enabled) 1f else 0.4f
                Text(
                    stringResource(p.label), fontSize = 15.sp,
                    color = (if (on) SevenColors.onAccent else SevenColors.text()).copy(alpha = alpha),
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (on) SevenColors.accent.copy(alpha = alpha) else SevenColors.card())
                        .clickable(enabled = Eq.enabled) { Eq.choose(context, p) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun freq(hz: Int) = if (hz >= 1000) "%.1f".format(hz / 1000f).removeSuffix(".0").removeSuffix(",0") + " kHz" else "$hz Hz"

/** Vertical slider filled from the 0 dB line; it snaps to 0 when the finger is close to it. */
@Composable
private fun BandSlider(level: Int, range: IntRange, enabled: Boolean, label: String, onChange: (Int) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val accent = SevenColors.accent.copy(alpha = if (enabled) 1f else 0.4f)
    val track = SevenColors.divider()
    val span = (range.last - range.first).toFloat()
    Box(
        Modifier.padding(vertical = 10.dp).fillMaxWidth().height(220.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(level / 100f, range.first / 100f..range.last / 100f)
                if (enabled) setProgress { v -> change((v * 100).roundToInt()); true }
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                val pad = 10.dp.toPx()
                fun at(y: Float) {
                    val f = 1f - ((y - pad) / (size.height - 2 * pad)).coerceIn(0f, 1f)
                    val v = (range.first + f * span).roundToInt()
                    change(if (kotlin.math.abs(v) < span * 0.03f) 0 else v)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    at(down.position.y)
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull() ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        at(ch.position.y)
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val w = 4.dp.toPx()
            val h = size.height - 2 * pad
            fun y(v: Float) = pad + h * (1f - (v - range.first) / span)
            val x = size.width / 2
            drawRoundRect(track, Offset(x - w / 2, pad), Size(w, h), CornerRadius(w / 2))
            val zero = y(0f)
            val now = y(level.toFloat())
            drawRoundRect(accent, Offset(x - w / 2, minOf(zero, now)), Size(w, kotlin.math.abs(now - zero)), CornerRadius(w / 2))
            drawLine(track, Offset(x - 8.dp.toPx(), zero), Offset(x + 8.dp.toPx(), zero), 2.dp.toPx())
            drawCircle(accent, 10.dp.toPx(), Offset(x, now))
        }
    }
}
