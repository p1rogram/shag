package app.shag.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shag.BuildConfig
import app.shag.R
import app.shag.ui.components.Card
import app.shag.ui.components.ScreenTitle
import app.shag.ui.components.StatTileW
import app.shag.ui.components.fitSize
import app.shag.ui.components.numberStyle
import app.shag.ui.theme.Shag
import app.shag.util.dayMonth
import app.shag.util.formatDuration
import app.shag.util.formatHoursMinutes
import app.shag.util.formatKmValue
import app.shag.util.fullDate
import app.shag.util.grouped
import app.shag.util.monthShort
import app.shag.util.plural
import app.shag.util.stepsWord
import app.shag.util.toLocalDate

@Composable
fun ProfileScreen(
    ui: ProfileUi,
    devMode: Boolean,
    onEditSettings: () -> Unit,
    onDevMode: (Boolean) -> Unit,
    onAddRun: () -> Unit,
    onDaySteps: () -> Unit,
    onSeedDemo: () -> Unit,
    onWipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Shag.colors
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle("Профиль")

        // ---- Всего ----
        Card(Modifier.fillMaxWidth(), radius = 26.dp, padding = 20.dp) {
            Text("За всё время", fontSize = 14.sp, color = c.muted)
            Spacer(Modifier.height(4.dp))
            val total = ui.totalSteps.grouped()
            Text(total, style = numberStyle(fitSize(total, 44f, 4f), FontWeight.ExtraBold), color = c.accentText)
            Text(stepsWord(ui.totalSteps), fontSize = 15.sp, color = c.muted)
            Spacer(Modifier.height(12.dp))
            Text(
                if (ui.since != null) "≈ ${formatKmValue(ui.totalKm)} км · с ${ui.since.fullDate()}" else "Пока нет данных — просто походите с телефоном",
                fontSize = 14.sp, color = c.text,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTileW(ui.bestDay?.second?.grouped() ?: "—", ui.bestDay?.let { "рекорд · ${it.first.dayOfMonth} ${it.first.monthShort()}" } ?: "рекордный день")
            StatTileW(ui.streak.toString(), "${plural(ui.streak, "день", "дня", "дней")} подряд с целью")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTileW(ui.avg30.grouped(), "в день, за 30 дней")
            StatTileW(ui.activeDays.toString(), "${plural(ui.activeDays, "активный день", "активных дня", "активных дней")}")
        }

        // ---- Тренировки ----
        SectionTitle("Тренировки")
        Card(Modifier.fillMaxWidth(), radius = 20.dp, padding = 0.dp) {
            InfoRow("Всего тренировок", ui.workoutCount.toString())
            RowDivider()
            InfoRow("Общее время", formatHoursMinutes(ui.workoutTimeMs))
            RowDivider()
            InfoRow("Шагов на тренировках", ui.workoutSteps.grouped())
            RowDivider()
            InfoRow("Расстояние", "${formatKmValue(ui.workoutKm)} км")
            ui.longestWorkout?.let { w ->
                RowDivider()
                InfoRow("Самая долгая", "${formatDuration(w.durationMs)} · ${w.startedAt.toLocalDate().dayMonth()}")
            }
        }

        // ---- Настройки ----
        SectionTitle("Настройки")
        Card(Modifier.fillMaxWidth(), radius = 20.dp, padding = 0.dp) {
            ActionRow("Дневная цель", value = "${ui.goal.grouped()} ${stepsWord(ui.goal)}", onClick = onEditSettings)
            RowDivider()
            ActionRow("Длина шага", value = "${ui.strideCm} см", onClick = onEditSettings)
            if (BuildConfig.DEBUG) {
                RowDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(role = Role.Switch) { onDevMode(!devMode) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Тестовые инструменты", fontSize = 15.sp, color = c.text)
                        Text("Ручные забеги и тестовые данные", fontSize = 12.sp, color = c.muted)
                    }
                    Switch(
                        checked = devMode,
                        onCheckedChange = onDevMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
                            uncheckedThumbColor = c.muted, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.line,
                        ),
                    )
                }
            }
        }

        // ---- Ручные записи и тестовые данные ----
        if (devMode) {
            SectionTitle("Инструменты")
            Card(Modifier.fillMaxWidth(), radius = 20.dp, padding = 0.dp) {
                ActionRow("Добавить забег", subtitle = "дата, время, длительность, шаги, км", icon = R.drawable.ic_plus, onClick = onAddRun)
                RowDivider()
                ActionRow("Шаги за день", subtitle = "задать итог любого дня", onClick = onDaySteps)
                RowDivider()
                ActionRow("Заполнить демо-данными", subtitle = "40 дней шагов и 6 тренировок", onClick = onSeedDemo)
                RowDivider()
                ActionRow("Удалить все данные", subtitle = "шаги и тренировки", danger = true, onClick = onWipe)
            }
            Text(
                "Забег можно изменить или удалить из его карточки — откройте его в «Тренировке» или «Истории».",
                fontSize = 12.sp, lineHeight = 16.sp, color = c.muted,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(top = 8.dp),
        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Shag.colors.text,
    )
}

@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), color = Shag.colors.surface2)

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), fontSize = 14.sp, color = Shag.colors.muted)
        Text(value, Modifier.padding(start = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Shag.colors.text)
    }
}

@Composable
private fun ActionRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    value: String? = null,
    @DrawableRes icon: Int? = null,
    danger: Boolean = false,
) {
    val c = Shag.colors
    val titleColor: Color = if (danger) c.stop else c.text
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painterResource(icon), null,
                Modifier.padding(end = 12.dp).size(32.dp).clip(RoundedCornerShape(10.dp)).background(c.accent).padding(6.dp),
                tint = c.onAccent,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = titleColor, fontWeight = if (danger) FontWeight.SemiBold else FontWeight.Normal)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = c.muted)
        }
        if (value != null) Text(value, Modifier.padding(start = 12.dp), fontSize = 14.sp, color = c.muted)
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 8.dp).size(16.dp), tint = c.muted)
    }
}
