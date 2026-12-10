package app.shag.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.R
import app.shag.data.ActiveWorkout
import app.shag.ui.components.BarChart
import app.shag.ui.components.Banner
import app.shag.ui.components.Card
import app.shag.ui.components.CircleIconButton
import app.shag.ui.components.PrimaryButton
import app.shag.ui.components.ScreenTitle
import app.shag.ui.components.StatTileW
import app.shag.ui.components.StepsRing
import app.shag.ui.components.numberStyle
import app.shag.ui.theme.Shag
import app.shag.util.dayTitle
import app.shag.util.formatDuration
import app.shag.util.formatKm
import app.shag.util.grouped
import app.shag.util.kcal
import app.shag.util.plural
import app.shag.util.stepsWord
import kotlinx.coroutines.delay

private val WEEK_LABELS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun TodayScreen(
    ui: TodayUi,
    workout: ActiveWorkout?,
    hasPermission: Boolean,
    sensorAvailable: Boolean,
    onGrant: () -> Unit,
    onGoal: () -> Unit,
    onStartWorkout: () -> Unit,
    onOpenWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Shag.colors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(ui.date.dayTitle(), fontSize = 14.sp, color = c.muted)
                Spacer(Modifier.height(4.dp))
                ScreenTitle("Сегодня")
            }
            CircleIconButton(R.drawable.ic_target, "Дневная цель", onGoal)
        }

        if (!hasPermission) {
            Banner(
                "Нужен доступ к физической активности",
                "Без него Android не отдаёт приложению данные датчика шагов.",
                "Разрешить", onGrant,
            )
        } else if (!sensorAvailable) {
            Banner(
                "Датчик шагов не найден",
                "На этом устройстве нет аппаратного шагомера, поэтому считать шаги не получится.",
            )
        }

        StepsRing(ui.steps, ui.goal, Modifier.align(Alignment.CenterHorizontally))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTileW(formatKm(ui.steps, ui.strideCm), "км")
            StatTileW(kcal(ui.steps).grouped(), "ккал")
            val left = ui.goal - ui.steps
            if (left > 0) StatTileW(left.grouped(), "до цели") else StatTileW("✓", "цель выполнена")
        }

        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text("Эта неделя", Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                val total = ui.week.sumOf { it.toLong() }
                Text("${total.grouped()} ${stepsWord(total)}", fontSize = 13.sp, color = c.muted)
            }
            Spacer(Modifier.height(12.dp))
            BarChart(
                values = ui.week,
                labels = WEEK_LABELS,
                highlightIndex = ui.todayIndex,
                futureFrom = ui.todayIndex + 1,
                goal = ui.goal,
            )
        }

        if (workout != null) {
            LiveWorkoutBanner(workout, onOpenWorkout)
        } else {
            PrimaryButton("Начать тренировку", onStartWorkout, icon = R.drawable.ic_play)
        }
    }
}

@Composable
private fun LiveWorkoutBanner(workout: ActiveWorkout, onClick: () -> Unit) {
    val c = Shag.colors
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(c.halo)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c.ring))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Идёт тренировка", fontSize = 13.sp, color = c.accentText, fontWeight = FontWeight.SemiBold)
            Text(
                "${workout.steps.grouped()} ${plural(workout.steps, "шаг", "шага", "шагов")}",
                fontSize = 15.sp, color = c.text, fontWeight = FontWeight.SemiBold,
            )
        }
        Text(formatDuration(now - workout.startedAt), style = numberStyle(18.sp, FontWeight.Medium), color = c.text)
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 8.dp).size(18.dp), tint = c.muted)
    }
}
