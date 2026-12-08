package app.mosaic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mosaic.core.Seed
import app.mosaic.core.key
import app.mosaic.ui.LocalApp
import app.mosaic.ui.LocalData
import app.mosaic.ui.LocalDays
import app.mosaic.ui.components.Caption
import app.mosaic.ui.components.Field
import app.mosaic.ui.components.GhostButton
import app.mosaic.ui.components.Heatmap
import app.mosaic.ui.components.MCard
import app.mosaic.ui.components.Pill
import app.mosaic.ui.components.PrimaryButton
import app.mosaic.ui.theme.M
import app.mosaic.core.minusDays
import app.mosaic.core.Metric

/** Two quick steps: goals, then starter habits. Everything can be changed later in You. */
@Composable
fun Onboarding() {
    val app = LocalApp.current
    val data = LocalData.current
    val today = LocalDays.current.today
    var step by remember { mutableIntStateOf(0) }
    var water by remember { mutableStateOf("3") }
    var sleep by remember { mutableStateOf("7.5") }
    var kcal by remember { mutableStateOf("2200") }
    var protein by remember { mutableStateOf("120") }
    var weight by remember { mutableStateOf("") }
    val starters = remember { Seed.starterHabits(today.key) }
    var picked by remember { mutableStateOf(setOf(starters[0].id, starters[1].id, starters[4].id)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        when (step) {
            0 -> {
                // A decorative mosaic made from a fake pattern, so the first screen shows the idea.
                Heatmap(
                    from = today.minusDays(7 * 16), to = today,
                    value = { d -> ((d.day * 7 + d.month.ordinal * 3) % 10) / 9.0 },
                    hue = M.c.accent, cell = 14.dp, showMonths = false, showWeekdays = false, animateKey = "intro",
                )
                Spacer(Modifier.height(32.dp))
                Text("Mosaic", style = M.t.display, color = M.c.text)
                Text("Every day is one tile. Fill them with the habits, food, water, sleep and to-dos that make a good day.", style = M.t.body, color = M.c.dim, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(32.dp))
                Text("Your goals", style = M.t.headline, color = M.c.text)
                Caption("Sensible defaults. You can change them any time.")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledField("Water", water, "L", Modifier.weight(1f)) { water = it }
                    LabeledField("Sleep", sleep, "hours", Modifier.weight(1f)) { sleep = it }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledField("Calories", kcal, "kcal", Modifier.weight(1f)) { kcal = it }
                    LabeledField("Protein", protein, "g", Modifier.weight(1f)) { protein = it }
                }
                Spacer(Modifier.height(10.dp))
                LabeledField("Goal weight (optional)", weight, "kg") { weight = it }
                Spacer(Modifier.height(28.dp))
                PrimaryButton("Next") { step = 1 }
            }
            else -> {
                Text("Pick a few habits", style = M.t.title, color = M.c.text)
                Caption("Start small. Add your own later from the You tab.")
                Spacer(Modifier.height(18.dp))
                starters.forEach { h ->
                    val sel = h.id in picked
                    MCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), onClick = { picked = if (sel) picked - h.id else picked + h.id },
                        color = if (sel) M.c.habits.copy(alpha = 0.14f) else M.c.card) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(h.icon, style = M.t.headline)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.name, style = M.t.headline, color = M.c.text)
                                Caption(habitSummary(h))
                            }
                            CheckCircle(sel, M.c.habits, 26.dp)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                PrimaryButton("Start") {
                    app.update { d ->
                        d.copy(
                            onboarded = true,
                            goals = d.goals.copy(
                                waterMl = ((water.toDoubleOrNull() ?: 3.0) * 1000).toInt(),
                                sleepMin = ((sleep.toDoubleOrNull() ?: 7.5) * 60).toInt(),
                                kcal = kcal.toIntOrNull() ?: d.goals.kcal,
                                proteinG = protein.toDoubleOrNull() ?: d.goals.proteinG,
                                weightKg = weight.toDoubleOrNull(),
                            ),
                            habits = d.habits + starters.filter { it.id in picked },
                        )
                    }
                    app.platform.requestNotifications()
                }
                Spacer(Modifier.height(10.dp))
                GhostButton("Back") { step = 0 }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(32.dp))
    }
    @Suppress("UNUSED_EXPRESSION") data
}

@Composable
private fun LabeledField(label: String, value: String, suffix: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    Column(modifier) {
        Text(label, style = M.t.label, color = M.c.dim, modifier = Modifier.padding(bottom = 6.dp, start = 4.dp))
        Field(value, { onChange(it.filter { c -> c.isDigit() || c == '.' }) }, "—", numeric = true, suffix = suffix)
    }
}

@Suppress("unused") private val unusedMetric = Metric.Overall
@Suppress("unused") private fun Modifier.unusedBg() = background(androidx.compose.ui.graphics.Color.Transparent)
