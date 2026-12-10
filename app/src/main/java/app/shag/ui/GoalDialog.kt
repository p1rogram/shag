package app.shag.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.ui.components.numberStyle
import app.shag.ui.theme.Shag

@Composable
fun GoalDialog(goal: Int, strideCm: Int, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    val c = Shag.colors
    var goalText by remember { mutableStateOf(goal.toString()) }
    var strideText by remember { mutableStateOf(strideCm.toString()) }
    val g = goalText.toIntOrNull()
    val s = strideText.toIntOrNull()
    val goalOk = g != null && g in 500..100_000
    val strideOk = s != null && s in 30..150
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accentText, focusedLabelColor = c.accentText, cursorColor = c.accentText,
        unfocusedBorderColor = c.line,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Цель и шаг", style = numberStyle(20.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit).take(6) },
                    label = { Text("Шагов в день") },
                    isError = !goalOk,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                )
                OutlinedTextField(
                    value = strideText,
                    onValueChange = { strideText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Длина шага, см") },
                    isError = !strideOk,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                )
                Text(
                    "Длина шага нужна для расчёта расстояния. Примерно: рост × 0,415.",
                    fontSize = 12.sp, color = c.muted, lineHeight = 16.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(g!!, s!!) }, enabled = goalOk && strideOk) {
                Text("Сохранить", fontWeight = FontWeight.SemiBold, color = if (goalOk && strideOk) c.accentText else c.muted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена", color = c.muted) }
        },
    )
}
