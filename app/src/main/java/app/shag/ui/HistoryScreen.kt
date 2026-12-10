package app.shag.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.R
import app.shag.data.Workout
import app.shag.ui.components.BarChart
import app.shag.ui.components.Card
import app.shag.ui.components.CircleIconButton
import app.shag.ui.components.ScreenTitle
import app.shag.ui.components.SectionHeader
import app.shag.ui.components.StatTileW
import app.shag.ui.components.WorkoutRow
import app.shag.ui.components.numberStyle
import app.shag.ui.theme.Golos
import app.shag.ui.theme.Shag
import app.shag.util.formatKmValue
import app.shag.util.grouped
import app.shag.util.kcal
import app.shag.util.stepsWord

@Composable
fun HistoryScreen(
    ui: HistoryUi,
    onPeriod: (Period) -> Unit,
    onShift: (Int) -> Unit,
    onOpenWorkout: (Workout) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Shag.colors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle("История")

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Period.entries.forEach { p ->
                val active = p == ui.period
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) c.line else c.surface)
                        .selectable(selected = active, role = Role.Tab, onClick = { onPeriod(p) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(p.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (active) c.text else c.muted)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(R.drawable.ic_chevron_left, "Предыдущий период", { onShift(-1) })
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.title, fontSize = 14.sp, color = c.muted)
                Text(
                    buildAnnotatedString {
                        withStyle(numberStyle(28.sp, FontWeight.ExtraBold).toSpanStyle()) { append(ui.total.grouped()) }
                        withStyle(SpanStyle(fontFamily = Golos, fontSize = 15.sp, color = c.muted)) {
                            append(" ${stepsWord(ui.total)}")
                        }
                    },
                    color = c.text,
                )
            }
            CircleIconButton(R.drawable.ic_chevron_right, "Следующий период", { onShift(1) }, enabled = ui.offset < 0)
        }

        Card(Modifier.fillMaxWidth(), padding = 14.dp) {
            Spacer(Modifier.height(4.dp))
            BarChart(
                values = ui.values,
                labels = ui.labels,
                highlightIndex = ui.highlightIndex,
                futureFrom = ui.futureFrom,
                goal = ui.barGoal,
                chartHeight = 150.dp,
                gap = when (ui.period) { Period.DAY -> 3.dp; Period.WEEK -> 12.dp; Period.MONTH -> 2.dp },
                corner = if (ui.period == Period.WEEK) 8.dp else 3.dp,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTileW(ui.tile1.first, ui.tile1.second)
            StatTileW(ui.tile2.first, ui.tile2.second)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, c.surface2, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Пройдено", Modifier.weight(1f), fontSize = 14.sp, color = c.muted)
            Text(
                "${formatKmValue(ui.total * ui.strideCm / 100_000.0)} км · ${kcal(ui.total).grouped()} ккал",
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text,
            )
        }

        if (ui.workouts.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            SectionHeader("Тренировки за период", ui.workouts.size.toString())
            ui.workouts.forEach { w -> WorkoutRow(w) { onOpenWorkout(w) } }
        }
    }
}
