package app.mosaic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.mosaic.core.GoalPeriod
import app.mosaic.core.HabitKind
import app.mosaic.core.num1
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Group
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.components.SectionHeader
import app.mosaic.ui.components.pressable
import app.mosaic.ui.theme.M
import app.mosaic.ui.theme.MosaicTheme

/** Picker shown when a "Habit or goal" home-screen widget is placed. */
@Composable
fun WidgetPicker(data: app.mosaic.core.AppData, onPick: (String) -> Unit, onCreate: () -> Unit) {
    val habits = data.habits.filter { !it.archived }
    val goals = data.customGoals.filter { !it.archived }
    Box(Modifier.fillMaxSize().background(M.c.bg)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            Caption("WIDGET", modifier = Modifier.padding(start = 4.dp))
            Text("What should it track?", style = M.t.title, color = M.c.text, modifier = Modifier.padding(start = 4.dp))
            Caption("You get one-tap buttons for it right on your home screen.", modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            if (goals.isNotEmpty()) {
                SectionHeader("Goals")
                Group {
                    goals.forEach { g ->
                        Choice(
                            g.icon, g.name,
                            if (g.period == GoalPeriod.LONG_TERM) "Long-term · ${num1(g.target)} ${g.unit}".trim()
                            else "Daily · ${num1(g.target)} ${g.unit}".trim(),
                        ) { onPick("goal:${g.id}") }
                    }
                }
            }
            if (habits.isNotEmpty()) {
                SectionHeader("Habits")
                Group {
                    habits.forEach { h ->
                        Choice(
                            h.icon, h.name,
                            when (h.kind) {
                                HabitKind.BOOL -> "Yes / no"
                                HabitKind.COUNT -> "${num1(h.target)} ${h.unit}".trim()
                                HabitKind.TIMED -> "${num1(h.target)} min timer"
                            },
                        ) { onPick("habit:${h.id}") }
                    }
                }
            }
            if (goals.isEmpty() && habits.isEmpty()) {
                Spacer(Modifier.height(24.dp))
                Caption("You don't have any habits or goals yet.", modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
                PrimaryButton("Add one in Mosaic", onClick = onCreate)
            }
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(32.dp))
        }
    }
}

@Composable
private fun Choice(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick, scale = 0.98f).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(M.c.raised), contentAlignment = Alignment.Center) {
            Text(icon.ifBlank { "•" }, style = M.t.headline)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = M.t.headline, color = M.c.text)
            Caption(subtitle)
        }
        Icon(Ic.Chevron, tint = M.c.faint, size = 16.dp)
    }
}
