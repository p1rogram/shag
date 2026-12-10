package app.shag.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.R
import app.shag.data.Workout
import app.shag.ui.theme.Golos
import app.shag.ui.theme.Shag
import app.shag.ui.theme.Unbounded
import app.shag.util.formatDuration
import app.shag.util.grouped
import app.shag.util.clockTime
import app.shag.util.monthShort
import app.shag.util.stepsWord
import app.shag.util.toLocalDate
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Крупные цифры Unbounded с моноширинными цифрами. */
fun numberStyle(size: TextUnit, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = Unbounded,
    fontWeight = weight,
    fontSize = size,
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.03f * size.value).sp,
)

/**
 * Текст для плашек и чипов: высота строки = [lineHeight], лишние отступы шрифта
 * сверху и снизу обрезаны, чтобы padding контейнера был ровно таким, как задан.
 */
fun TextStyle.tight(lineHeight: TextUnit) = copy(
    lineHeight = lineHeight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

/** Чем длиннее число, тем мельче шрифт — чтобы влезало в кольцо и строку. */
fun fitSize(text: String, base: Float, step: Float = 8f): TextUnit =
    (base - max(0, text.length - 5) * step).coerceAtLeast(base * 0.55f).sp

@Composable
fun ScreenTitle(text: String) {
    Text(text, style = numberStyle(28.sp).copy(letterSpacing = (-0.5).sp), color = Shag.colors.text)
}

@Composable
fun Card(modifier: Modifier = Modifier, radius: Dp = 22.dp, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Shag.colors.surface)
            .padding(padding),
        content = content,
    )
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier, radius = 18.dp, padding = 14.dp) {
        Text(value, style = numberStyle(18.sp), color = Shag.colors.text, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = Shag.colors.muted, maxLines = 1)
    }
}

@Composable
fun RowScope.StatTileW(value: String, label: String) = StatTile(value, label, Modifier.weight(1f))

@Composable
fun CircleIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit, enabled: Boolean = true) {
    val c = Shag.colors
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(1.dp, if (enabled) c.line else c.surface2, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, Modifier.size(20.dp), tint = if (enabled) c.text else c.line)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    val c = Shag.colors
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(c.cta)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = c.ctaIcon)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = c.onCta, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Shag.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .border(1.dp, c.line, RoundedCornerShape(28.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Плашка-предупреждение (нет разрешения / нет датчика). */
@Composable
fun Banner(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = Shag.colors
    Card(Modifier.fillMaxWidth().border(1.dp, c.line, RoundedCornerShape(18.dp)), radius = 18.dp) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        Spacer(Modifier.height(4.dp))
        Text(text, fontSize = 13.sp, color = c.muted, lineHeight = 18.sp)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.accent)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(action, color = c.onAccent, style = TextStyle(fontFamily = Golos, fontSize = 14.sp, fontWeight = FontWeight.SemiBold).tight(18.sp))
            }
        }
    }
}

/** Кольцо прогресса к дневной цели с «циферблатом» из 60 рисок. */
@Composable
fun StepsRing(steps: Int, goal: Int, modifier: Modifier = Modifier) {
    val c = Shag.colors
    val target = if (goal > 0) (steps.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val progress by animateFloatAsState(target, tween(900), label = "ring")
    Box(modifier.size(280.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(280.dp)) {
            val tickR = 132.dp.toPx()
            val half = 3.dp.toPx()
            repeat(60) { i ->
                val a = Math.toRadians(i * 6.0 - 90)
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(c.tick, center + dir * (tickR - half), center + dir * (tickR + half), 1.6.dp.toPx())
            }
            val r = 112.dp.toPx()
            val sw = 20.dp.toPx()
            drawCircle(c.ringTrack, radius = r, style = Stroke(sw))
            if (progress > 0f) {
                drawArc(
                    c.ring, -90f, 360f * progress, useCenter = false,
                    topLeft = center - Offset(r, r), size = Size(r * 2, r * 2),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val text = steps.grouped()
            Text(text, style = numberStyle(fitSize(text, 50f), FontWeight.ExtraBold), color = c.text)
            Spacer(Modifier.height(6.dp))
            Text("${stepsWord(steps)} из ${goal.grouped()}", fontSize = 14.sp, color = c.muted)
            Spacer(Modifier.height(10.dp))
            Text(
                "${(steps * 100L / goal.coerceAtLeast(1)).toInt()}%",
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.chipBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                style = TextStyle(fontFamily = Golos, fontSize = 13.sp, fontWeight = FontWeight.SemiBold).tight(16.sp),
                color = c.chipText,
            )
        }
    }
}

/**
 * Столбчатая диаграмма с пунктиром цели и подписями под столбиками.
 * Столбики с индексом ≥ [futureFrom] — ещё не наступившее время.
 */
@Composable
fun BarChart(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    highlightIndex: Int? = null,
    futureFrom: Int? = null,
    goal: Int? = null,
    chartHeight: Dp = 84.dp,
    gap: Dp = 10.dp,
    corner: Dp = 8.dp,
) {
    val c = Shag.colors
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = Golos, fontSize = 11.sp, color = c.muted)
    val hlStyle = labelStyle.copy(color = c.accentText, fontWeight = FontWeight.SemiBold)
    Canvas(modifier.fillMaxWidth().height(chartHeight + 22.dp)) {
        val n = values.size
        if (n == 0) return@Canvas
        val gapPx = gap.toPx()
        val bw = (size.width - gapPx * (n - 1)) / n
        val h = chartHeight.toPx()
        val maxV = max(max((values.maxOrNull() ?: 0) * 1.08f, (goal ?: 0) * 1.2f), 1f)

        if (goal != null) {
            val y = h - goal / maxV * h
            drawLine(
                c.goalLine, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        }
        values.forEachIndexed { i, v ->
            val future = futureFrom != null && i >= futureFrom
            val bh = when {
                future -> 4.dp.toPx()
                v == 0 -> 4.dp.toPx()
                else -> max(6.dp.toPx(), v / maxV * h)
            }
            val color = when {
                i == highlightIndex -> c.ring
                future -> c.barFuture
                goal != null && v >= goal -> c.barMet
                else -> c.barIdle
            }
            val x = i * (bw + gapPx)
            drawRoundRect(color, Offset(x, h - bh), Size(bw, bh), CornerRadius(min(corner.toPx(), bw / 2)))

            val label = labels.getOrNull(i).orEmpty()
            if (label.isNotEmpty()) {
                val layout = measurer.measure(label, if (i == highlightIndex) hlStyle else labelStyle)
                val lx = (x + bw / 2 - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(lx, h + 6.dp.toPx()))
            }
        }
    }
}

@Composable
fun WorkoutRow(workout: Workout, onClick: () -> Unit) {
    val c = Shag.colors
    val date = workout.startedAt.toLocalDate()
    val minutes = workout.durationMs / 60_000.0
    val pace = if (minutes >= 0.5) (workout.steps / minutes).toInt() else 0
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            Modifier
                .size(width = 52.dp, height = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface2)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Text(date.dayOfMonth.toString(), style = numberStyle(17.sp).tight(18.sp), color = c.text)
            Text(date.monthShort(), style = TextStyle(fontFamily = Golos, fontSize = 11.sp).tight(13.sp), color = c.muted)
        }
        Column(Modifier.weight(1f)) {
            Text("${workout.steps.grouped()} ${stepsWord(workout.steps)}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            Text(
                workout.startedAt.clockTime() + if (pace > 0) " · $pace шаг/мин" else "",
                fontSize = 13.sp, color = c.muted,
            )
        }
        Text(formatDuration(workout.durationMs), style = numberStyle(15.sp, FontWeight.Medium), color = c.text)
    }
}

data class NavItem(val title: String, @DrawableRes val icon: Int)

val NavItems = listOf(
    NavItem("Сегодня", R.drawable.ic_today),
    NavItem("История", R.drawable.ic_history),
    NavItem("Тренировка", R.drawable.ic_workout),
    NavItem("Профиль", R.drawable.ic_profile),
)

@Composable
fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    val c = Shag.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.navBg)
            .drawBehind { drawLine(c.surface2, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding()
            .height(76.dp),
    ) {
        NavItems.forEachIndexed { i, item ->
            val active = i == selected
            val color = if (active) c.accentText else c.muted
            Column(
                Modifier
                    .weight(1f)
                    .height(76.dp)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(i) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(painterResource(item.icon), null, Modifier.size(24.dp), tint = color)
                Spacer(Modifier.height(4.dp))
                Text(
                    item.title, fontSize = 12.sp, color = color, textAlign = TextAlign.Center,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Shag.colors.text)
        if (trailing != null) Text(trailing, fontSize = 13.sp, color = Shag.colors.muted)
    }
}

/** Шкала «вклад тренировки в день»: остальные шаги + шаги тренировки. */
@Composable
fun SplitBar(rest: Float, part: Float, modifier: Modifier = Modifier, partColor: Color = Shag.colors.ring) {
    val c = Shag.colors
    Canvas(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
        drawRect(c.surface2)
        val r = rest.coerceIn(0f, 1f) * size.width
        drawRect(c.barIdle, size = Size(r, size.height))
        drawRect(partColor, topLeft = Offset(r, 0f), size = Size(part.coerceIn(0f, 1f) * size.width, size.height))
    }
}
