package app.shag.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.R
import app.shag.data.ActiveWorkout
import app.shag.data.Workout
import app.shag.ui.components.Card
import app.shag.ui.components.PrimaryButton
import app.shag.ui.components.ScreenTitle
import app.shag.ui.components.SecondaryButton
import app.shag.ui.components.SectionHeader
import app.shag.ui.components.SplitBar
import app.shag.ui.components.StatTileW
import app.shag.ui.components.WorkoutRow
import app.shag.ui.components.fitSize
import app.shag.ui.components.numberStyle
import app.shag.ui.components.tight
import app.shag.ui.theme.Golos
import app.shag.ui.theme.Shag
import app.shag.util.clockTime
import app.shag.util.dayTitle
import app.shag.util.formatDuration
import app.shag.util.formatKm
import app.shag.util.formatKmValue
import app.shag.util.grouped
import app.shag.util.kcal
import app.shag.util.plural
import app.shag.util.stepsWord
import app.shag.util.toLocalDate
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    active: ActiveWorkout?,
    summary: WorkoutSummary?,
    recent: List<Workout>,
    totalCount: Int,
    strideCm: Int,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpen: (Workout) -> Unit,
    onCloseSummary: () -> Unit,
    modifier: Modifier = Modifier,
    devMode: Boolean = false,
    onEdit: (Workout) -> Unit = {},
    onDelete: (Workout) -> Unit = {},
) {
    when {
        summary != null -> {
            BackHandler(onBack = onCloseSummary)
            WorkoutSummaryView(summary, strideCm, onCloseSummary, onStart, modifier, devMode, onEdit, onDelete)
        }
        active != null -> WorkoutLiveView(active, strideCm, onStop, modifier)
        else -> WorkoutIdleView(recent, totalCount, onStart, onOpen, modifier)
    }
}

@Composable
private fun WorkoutIdleView(
    recent: List<Workout>,
    totalCount: Int,
    onStart: () -> Unit,
    onOpen: (Workout) -> Unit,
    modifier: Modifier,
) {
    val c = Shag.colors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ScreenTitle("Тренировка")
        Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(300.dp)) {
                drawCircle(c.surface2, radius = 146.dp.toPx(), style = Stroke(1.dp.toPx()))
                drawCircle(
                    c.line, radius = 124.dp.toPx(),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))),
                )
            }
            Box(Modifier.size(228.dp).clip(CircleShape).background(c.halo), contentAlignment = Alignment.Center) {
                Column(
                    Modifier
                        .size(200.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable(role = Role.Button, onClickLabel = "Начать тренировку", onClick = onStart),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_play), null, Modifier.size(40.dp), tint = c.onAccent)
                    Spacer(Modifier.height(8.dp))
                    Text("СТАРТ", style = numberStyle(22.sp, FontWeight.ExtraBold).copy(letterSpacing = 1.sp), color = c.onAccent)
                }
            }
        }
        Text(
            "Шаги считаются в фоне — можно убрать телефон в карман и выключить экран",
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            fontSize = 14.sp, lineHeight = 20.sp, color = c.muted, textAlign = TextAlign.Center,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Прошлые тренировки", if (totalCount > 0) "$totalCount всего" else null)
            if (recent.isEmpty()) {
                Text("Здесь появятся ваши тренировки", fontSize = 14.sp, color = c.muted)
            }
            recent.forEach { w -> WorkoutRow(w) { onOpen(w) } }
        }
    }
}

@Composable
private fun WorkoutLiveView(active: ActiveWorkout, strideCm: Int, onStop: () -> Unit, modifier: Modifier) {
    val c = Shag.colors
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(250)
        }
    }
    var stopping by remember(active.startedAt) { mutableStateOf(false) }
    val elapsed = (now - active.startedAt).coerceAtLeast(0)
    val minutes = elapsed / 60_000.0
    val pace = if (minutes >= 0.5) (active.steps / minutes).toInt().toString() else "—"

    Box(modifier.fillMaxSize()) {
        // «Беговые дорожки» на фоне
        Canvas(Modifier.fillMaxSize()) {
            for (i in 1..3) {
                val x = size.width * i / 4
                drawLine(c.lane, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(c.halo).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(8.dp).alpha(if ((elapsed / 1000) % 2 == 0L) 1f else 0.35f)
                            .clip(CircleShape).background(c.ring),
                    )
                    Text(
                        "Тренировка идёт", Modifier.padding(start = 8.dp),
                        style = TextStyle(fontFamily = Golos, fontSize = 13.sp, fontWeight = FontWeight.SemiBold).tight(16.sp),
                        color = c.accentText,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("начало в ${active.startedAt.clockTime()}", fontSize = 13.sp, color = c.muted)
            }

            Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ВРЕМЯ", fontSize = 13.sp, letterSpacing = 2.sp, color = c.muted)
                val time = formatDuration(elapsed)
                Text(time, style = numberStyle(if (time.length > 5) 52.sp else 64.sp, FontWeight.Medium), color = c.text)
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.bg)
                    .drawBehind {
                        drawLine(c.surface2, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                        drawLine(c.surface2, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                    }
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val steps = active.steps.grouped()
                Text(steps, style = numberStyle(fitSize(steps, 76f, 12f), FontWeight.ExtraBold), color = c.accentText)
                Text(
                    "${plural(active.steps, "шаг", "шага", "шагов")} за тренировку",
                    fontSize = 15.sp, color = c.muted,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTileW(pace, "шаг/мин")
                StatTileW(formatKm(active.steps, strideCm, 2), "км")
                StatTileW(kcal(active.steps).toString(), "ккал")
            }

            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(116.dp).clip(CircleShape).background(c.stopHalo), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(c.stop)
                            .clickable(enabled = !stopping, role = Role.Button, onClickLabel = "Завершить тренировку") {
                                stopping = true
                                onStop()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)).background(c.bg))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (stopping) "Сохраняем…" else "Стоп", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            }
        }
    }
}

@Composable
private fun WorkoutSummaryView(
    summary: WorkoutSummary,
    strideCm: Int,
    onDone: () -> Unit,
    onNew: () -> Unit,
    modifier: Modifier,
    devMode: Boolean,
    onEdit: (Workout) -> Unit,
    onDelete: (Workout) -> Unit,
) {
    val c = Shag.colors
    val w = summary.workout
    val minutes = w.durationMs / 60_000.0
    val pace = if (minutes >= 0.5) (w.steps / minutes).toInt().toString() else "—"
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 36.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column {
            Box(Modifier.size(52.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(26.dp), tint = c.onAccent)
            }
            Spacer(Modifier.height(20.dp))
            ScreenTitle("Тренировка завершена")
            Spacer(Modifier.height(6.dp))
            Text(
                "${w.startedAt.toLocalDate().dayTitle()} · ${w.startedAt.clockTime()} – ${w.endedAt.clockTime()}",
                fontSize = 14.sp, color = c.muted,
            )
        }

        Card(Modifier.fillMaxWidth(), radius = 26.dp, padding = 20.dp) {
            val steps = w.steps.grouped()
            Text(steps, style = numberStyle(fitSize(steps, 60f, 8f), FontWeight.ExtraBold), color = c.accentText)
            Text(stepsWord(w.steps), fontSize = 15.sp, color = c.muted)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("за", fontSize = 15.sp, color = c.muted)
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(formatDuration(w.durationMs), style = numberStyle(34.sp, FontWeight.Medium), color = c.text)
            }
            HorizontalDivider(Modifier.padding(vertical = 18.dp), color = c.line)
            Row {
                SummaryStat(pace, "шаг/мин", Modifier.weight(1f))
                SummaryStat(formatKmValue(w.distanceKm(strideCm), 2), "км", Modifier.weight(1f))
                SummaryStat(kcal(w.steps).toString(), "ккал", Modifier.weight(1f))
            }
        }

        if (summary.daySteps > 0) {
            val scale = maxOf(summary.goal, summary.daySteps).toFloat()
            val share = (w.steps * 100L / summary.daySteps).toInt().coerceAtMost(100)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("$share% шагов за день", fontSize = 14.sp, color = c.text)
                    Spacer(Modifier.height(8.dp))
                    SplitBar(
                        rest = (summary.daySteps - w.steps).coerceAtLeast(0) / scale,
                        part = w.steps / scale,
                    )
                }
                Text(
                    "${summary.daySteps.grouped()} / ${summary.goal.grouped()}",
                    Modifier.padding(start = 14.dp), fontSize = 13.sp, color = c.muted,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        PrimaryButton("Готово", onDone)
        SecondaryButton("Новая тренировка", onNew)
        if (devMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Изменить", { onEdit(w) }, Modifier.weight(1f))
                SecondaryButton("Удалить", { onDelete(w) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryStat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = numberStyle(18.sp), color = Shag.colors.text)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = Shag.colors.muted)
    }
}
