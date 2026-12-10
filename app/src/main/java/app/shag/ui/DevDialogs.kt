package app.shag.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.shag.R
import app.shag.data.Workout
import app.shag.ui.components.CircleIconButton
import app.shag.ui.components.PrimaryButton
import app.shag.ui.components.tight
import app.shag.ui.theme.Golos
import app.shag.ui.theme.Shag
import app.shag.util.RU
import app.shag.util.dayTitle
import app.shag.util.formatDuration
import app.shag.util.formatKmValue
import app.shag.util.grouped
import app.shag.util.toLocalDateTime
import app.shag.util.zone
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Shag.colors.accentText,
    focusedLabelColor = Shag.colors.accentText,
    cursorColor = Shag.colors.accentText,
    unfocusedBorderColor = Shag.colors.line,
)

@Composable
private fun NumberField(
    value: String, onValue: (String) -> Unit, label: String, maxLen: Int,
    modifier: Modifier = Modifier, decimal: Boolean = false, placeholder: String? = null, isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = if (decimal) raw.filter { it.isDigit() || it == ',' || it == '.' } else raw.filter(Char::isDigit)
            onValue(filtered.take(maxLen))
        },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        colors = fieldColors(),
        modifier = modifier,
    )
}

/** Строка-кнопка «подпись — значение», открывает пикер. */
@Composable
private fun PickerRow(label: String, value: String, onClick: () -> Unit) {
    val c = Shag.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, c.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp, color = c.muted)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerPopup(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text("Выбрать", color = Shag.colors.accentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Shag.colors.muted) } },
    ) {
        DatePicker(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerPopup(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shag.colors.surface,
        title = { Text("Время начала") },
        text = { TimeInput(state) },
        confirmButton = {
            TextButton(onClick = {
                onPick(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { Text("Готово", color = Shag.colors.accentText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = Shag.colors.muted) } },
    )
}

private val hhmm = DateTimeFormatter.ofPattern("HH:mm", RU)

/**
 * Полноэкранный редактор забега (режим разработчика).
 * [existing] == null — новый забег.
 */
@Composable
fun RunEditorDialog(existing: Workout?, strideCm: Int, onDismiss: () -> Unit, onSave: (Workout) -> Unit) {
    val c = Shag.colors
    val startDt = existing?.startedAt?.toLocalDateTime()
        ?: java.time.LocalDateTime.now().minusMinutes(30).withSecond(0).withNano(0)
    val initDur = (existing?.durationMs ?: 30 * 60_000L) / 1000

    var date by remember { mutableStateOf(startDt.toLocalDate()) }
    var time by remember { mutableStateOf(startDt.toLocalTime().withSecond(0).withNano(0)) }
    var hours by remember { mutableStateOf((initDur / 3600).toString()) }
    var minutes by remember { mutableStateOf(((initDur % 3600) / 60).toString()) }
    var seconds by remember { mutableStateOf((initDur % 60).toString()) }
    var steps by remember { mutableStateOf((existing?.steps ?: 3600).toString()) }
    var height by remember { mutableStateOf((strideCm / STRIDE_PER_HEIGHT).roundToInt().toString()) }
    val stride = height.toIntOrNull()?.takeIf { it in 100..250 }?.let { (it * STRIDE_PER_HEIGHT).roundToInt() } ?: strideCm
    var km by remember {
        mutableStateOf(
            existing?.distanceM?.let { formatKmValue(it / 1000.0, 2) } ?: kmFromSteps((existing?.steps ?: 3600).toString(), strideCm),
        )
    }
    // Что ввели последним: км (тогда шаги считаются из км) или шаги (тогда км — из шагов)
    var kmIsSource by remember { mutableStateOf(existing?.distanceM != null) }
    var toDaily by remember { mutableStateOf(existing?.manual ?: true) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    val durSec = (hours.toLongOrNull() ?: 0) * 3600 + (minutes.toLongOrNull() ?: 0) * 60 + (seconds.toLongOrNull() ?: 0)
    val stepsInt = steps.toIntOrNull()
    val kmValue = km.replace(',', '.').toDoubleOrNull()
    val valid = durSec > 0 && stepsInt != null && kmValue != null
    val startMs = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
    val endMs = startMs + durSec * 1000
    val pace = if (durSec >= 30 && stepsInt != null) (stepsInt / (durSec / 60.0)).roundToInt() else null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = c.bg, contentColor = c.text) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleIconButton(R.drawable.ic_close, "Закрыть", onDismiss)
                    Text(
                        if (existing == null) "Новый забег" else "Изменить забег",
                        Modifier.weight(1f).padding(start = 12.dp),
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "DEV", Modifier.clip(RoundedCornerShape(8.dp)).background(c.chipBg).padding(horizontal = 10.dp, vertical = 6.dp),
                        style = TextStyle(fontFamily = Golos, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp).tight(13.sp),
                        color = c.chipText,
                    )
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PickerRow("Дата", "${date.dayTitle()} ${date.year}") { pickDate = true }
                    PickerRow("Начало", time.format(hhmm)) { pickTime = true }

                    Text("Длительность", fontSize = 13.sp, color = c.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(hours, { hours = it }, "ч", 3, Modifier.weight(1f))
                        NumberField(minutes, { minutes = it }, "мин", 2, Modifier.weight(1f))
                        NumberField(seconds, { seconds = it }, "сек", 2, Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NumberField(
                            height,
                            { h ->
                                height = h
                                val s = h.toIntOrNull()?.takeIf { it in 100..250 }?.let { (it * STRIDE_PER_HEIGHT).roundToInt() } ?: strideCm
                                if (kmIsSource) steps = stepsFromKm(km, s) else km = kmFromSteps(steps, s)
                            },
                            "Рост, см", 3, Modifier.weight(1f),
                            isError = height.toIntOrNull()?.let { it !in 100..250 } ?: true,
                        )
                        Text(
                            "шаг ≈ $stride см", Modifier.weight(1f).padding(start = 16.dp),
                            fontSize = 14.sp, color = c.muted,
                        )
                    }
                    NumberField(
                        steps,
                        {
                            steps = it
                            kmIsSource = false
                            km = kmFromSteps(it, stride)
                        },
                        "Шаги", 9, Modifier.fillMaxWidth(), isError = stepsInt == null,
                    )
                    NumberField(
                        km,
                        {
                            km = it
                            kmIsSource = true
                            steps = stepsFromKm(it, stride)
                        },
                        "Расстояние, км", 8, Modifier.fillMaxWidth(), decimal = true, isError = kmValue == null,
                    )
                    Text(
                        "Шаги и км пересчитываются друг из друга по длине шага; рост влияет только на этот забег.",
                        fontSize = 12.sp, lineHeight = 16.sp, color = c.muted,
                    )

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch) { toDaily = !toDaily }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Учитывать в шагах за день", fontSize = 15.sp)
                            Text("Шаги разложатся по часам забега", fontSize = 12.sp, color = c.muted)
                        }
                        Switch(
                            checked = toDaily, onCheckedChange = { toDaily = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
                                uncheckedThumbColor = c.muted, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.line,
                            ),
                        )
                    }

                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Итог", fontSize = 13.sp, color = c.muted)
                        Text(
                            "${formatDuration(durSec * 1000)} · ${time.format(hhmm)} – ${Instant.ofEpochMilli(endMs).atZone(zone).toLocalTime().format(hhmm)}",
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            listOfNotNull(
                                pace?.let { "$it шаг/мин" },
                                "${km.ifBlank { "—" }} км",
                                stepsInt?.let { "${it.grouped()} шагов" },
                            ).joinToString(" · "),
                            fontSize = 14.sp, color = c.muted,
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    PrimaryButton(if (existing == null) "Добавить забег" else "Сохранить", {
                        if (valid) {
                            onSave(
                                Workout(
                                    id = existing?.id ?: 0,
                                    startedAt = startMs,
                                    endedAt = endMs,
                                    steps = stepsInt!!,
                                    distanceM = kmValue?.let { (it * 1000).roundToInt() },
                                    manual = toDaily,
                                ),
                            )
                        }
                    })
                    if (!valid) {
                        Spacer(Modifier.height(6.dp))
                        Text("Нужны длительность больше нуля и число шагов", fontSize = 12.sp, color = c.stop)
                    }
                }
            }
        }
    }

    if (pickDate) DatePickerPopup(date, { pickDate = false }) { date = it }
    if (pickTime) TimePickerPopup(time, { pickTime = false }) { time = it }
}

/** Задать итог шагов за любой день. */
@Composable
fun DayStepsDialog(onDismiss: () -> Unit, onSave: (LocalDate, Int) -> Unit) {
    val c = Shag.colors
    var date by remember { mutableStateOf(LocalDate.now()) }
    var steps by remember { mutableStateOf("10000") }
    var pickDate by remember { mutableStateOf(false) }
    val value = steps.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Шаги за день") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerRow("Дата", "${date.dayTitle()} ${date.year}") { pickDate = true }
                NumberField(steps, { steps = it }, "Шагов", 9, Modifier.fillMaxWidth(), isError = value == null)
                Text("Шаги за этот день заменятся и разложатся на 08:00–21:00.", fontSize = 12.sp, color = c.muted)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(date, value!!) }, enabled = value != null) {
                Text("Сохранить", color = if (value != null) c.accentText else c.muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = c.muted) } },
    )
    if (pickDate) DatePickerPopup(date, { pickDate = false }) { date = it }
}

@Composable
fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = Shag.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(title) },
        text = { Text(text, color = c.muted) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(action, color = c.stop, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = c.muted) } },
    )
}

/** Длина шага ≈ рост × 0,415. */
private const val STRIDE_PER_HEIGHT = 0.415

private fun kmFromSteps(steps: String, strideCm: Int): String =
    steps.toLongOrNull()?.let { formatKmValue(it * strideCm / 100_000.0, 2) } ?: ""

private fun stepsFromKm(km: String, strideCm: Int): String =
    km.replace(',', '.').toDoubleOrNull()
        ?.let { (it * 100_000 / strideCm).roundToLong().coerceAtMost(999_999_999).toString() }
        ?: ""
