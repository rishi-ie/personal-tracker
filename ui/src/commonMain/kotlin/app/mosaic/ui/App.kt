package app.mosaic.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mosaic.core.AppData
import app.mosaic.core.Days
import app.mosaic.core.Metric
import app.mosaic.core.MosaicStore
import app.mosaic.core.Now
import app.mosaic.core.ThemeMode
import app.mosaic.ui.components.Ic
import app.mosaic.ui.components.Icon
import app.mosaic.ui.components.IconButton
import app.mosaic.ui.components.LocalHapticsEnabled
import app.mosaic.ui.components.pressable
import app.mosaic.ui.components.rememberHaptics
import app.mosaic.ui.screens.DayScreen
import app.mosaic.ui.screens.EditHabitScreen
import app.mosaic.ui.screens.EditGoalScreen
import app.mosaic.ui.screens.Content
import app.mosaic.ui.screens.DetailScreen
import app.mosaic.ui.screens.HabitDetailScreen
import app.mosaic.ui.screens.HistoryScreen
import app.mosaic.ui.screens.Onboarding
import app.mosaic.ui.screens.SettingsRoute
import app.mosaic.ui.screens.TodayScreen
import app.mosaic.ui.screens.YouScreen
import app.mosaic.ui.sheets.SheetHost
import app.mosaic.ui.theme.M
import app.mosaic.ui.theme.MosaicTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Things only the host platform can do. */
interface Platform {
    fun exportData(json: String)
    fun importData(onText: (String) -> Unit)
    fun requestNotifications()
    fun onThemeResolved(dark: Boolean)
}

enum class Tab { Today, History, You }

sealed interface Route {
    data object Home : Route
    data class Day(val date: LocalDate) : Route
    data class Detail(val metric: Metric) : Route
    data class HabitDetail(val id: String) : Route
    data class Settings(val page: SettingsRoute) : Route
    data class EditHabit(val id: String?) : Route
    /** A built-in goal key ("water", "kcal"…), a custom goal id, or null for a new custom goal. */
    data class EditGoal(val key: String?) : Route
}

sealed interface Sheet {
    data class LogMenu(val date: LocalDate) : Sheet
    data class Water(val date: LocalDate, val editId: String? = null) : Sheet
    data class Food(val date: LocalDate, val editId: String? = null) : Sheet
    data class Weight(val date: LocalDate) : Sheet
    data class Sleep(val date: LocalDate) : Sheet
    data class Activity(val date: LocalDate, val editId: String? = null) : Sheet
    data class GoalPick(val date: LocalDate) : Sheet
    data class HabitValue(val habitId: String, val date: LocalDate) : Sheet
    data class GoalValue(val goalId: String, val date: LocalDate) : Sheet
}

class AppState(
    val store: MosaicStore,
    val platform: Platform,
    val snackbar: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    val stack = mutableStateListOf<Route>(Route.Home)
    var tab by mutableStateOf(Tab.Today)
    var sheet by mutableStateOf<Sheet?>(null)
    /** Day shown on the Today tab (swipe to move between days). */
    var todayTabDate by mutableStateOf(Now.today())

    fun push(r: Route) { stack.add(r) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun open(s: Sheet) { sheet = s }
    fun closeSheet() { sheet = null }

    fun update(f: (AppData) -> AppData) { store.update(f) }

    /** Apply a change and offer a 5-second Undo instead of asking "are you sure?". */
    fun undoable(message: String, f: (AppData) -> AppData) {
        offerUndo(message, store.update(f))
    }

    fun offerUndo(message: String, before: AppData) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) store.replace(before)
        }
    }

    fun toast(message: String) {
        scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(message, duration = SnackbarDuration.Short) }
    }
}

val LocalApp = staticCompositionLocalOf<AppState> { error("no app") }
val LocalData = staticCompositionLocalOf { AppData() }
val LocalDays = staticCompositionLocalOf<Days> { error("no days") }

@Composable
fun App(store: MosaicStore, platform: Platform, link: String? = null, onLinkHandled: () -> Unit = {}) {
    val data by store.data.collectAsStateWithLifecycle()
    // Re-derive "today" every minute so the app rolls over at midnight while open.
    var today by remember { mutableStateOf(Now.today()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            val t = Now.today()
            if (t != today) { today = t; store.update { it } }
        }
    }
    val days = remember(data, today) { Days(data, today) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val app = remember { AppState(store, platform, snackbar, scope) }
    // Deep links from widgets and notifications.
    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        app.sheet = null
        while (app.stack.size > 1) app.pop()
        when (link) {
            "history" -> app.tab = Tab.History
            "today" -> { app.tab = Tab.Today; app.todayTabDate = Now.today() }
            "log" -> { app.tab = Tab.Today; app.open(Sheet.LogMenu(Now.today())) }
            "weight" -> { app.tab = Tab.Today; app.open(Sheet.Weight(Now.today())) }
            "water" -> { app.tab = Tab.Today; app.push(Route.Detail(Metric.Water)) }
            "food" -> app.push(Route.Detail(Metric.Food))
            "sleep" -> app.push(Route.Detail(Metric.Sleep))
            "activity" -> app.push(Route.Detail(Metric.Activity))
            "goals" -> app.push(Route.Settings(SettingsRoute.Goals))
            "log:water" -> { app.tab = Tab.Today; app.open(Sheet.Water(Now.today())) }
            "log:food" -> { app.tab = Tab.Today; app.open(Sheet.Food(Now.today())) }
            "log:sleep" -> { app.tab = Tab.Today; app.open(Sheet.Sleep(Now.today())) }
            "log:activity" -> { app.tab = Tab.Today; app.open(Sheet.Activity(Now.today())) }
            else -> when {
                link.startsWith("log:habit:") -> { app.tab = Tab.Today; app.open(Sheet.HabitValue(link.removePrefix("log:habit:"), Now.today())) }
                link.startsWith("log:goal:") -> { app.tab = Tab.Today; app.open(Sheet.GoalValue(link.removePrefix("log:goal:"), Now.today())) }
                link.startsWith("habit:") -> app.push(Route.HabitDetail(link.removePrefix("habit:")))
            }
        }
        onLinkHandled()
    }

    MosaicTheme(data.prefs.theme, data.prefs.accent, data.prefs.reduceMotion) {
        val dark = M.c.isDark
        LaunchedEffect(dark) { platform.onThemeResolved(dark) }
        CompositionLocalProvider(
            LocalApp provides app,
            LocalData provides data,
            LocalDays provides days,
            LocalHapticsEnabled provides data.prefs.haptics,
        ) {
            Box(Modifier.fillMaxSize().background(M.c.bg)) {
                if (!data.onboarded) {
                    Onboarding()
                } else {
                    PlatformBackHandler(app.stack.size > 1 || app.sheet != null || app.tab != Tab.Today) {
                        when {
                            app.sheet != null -> app.closeSheet()
                            app.stack.size > 1 -> app.pop()
                            else -> app.tab = Tab.Today
                        }
                    }
                    val route = app.stack.last()
                    val depth = app.stack.size
                    AnimatedContent(
                        targetState = route to depth,
                        transitionSpec = {
                            val forward = targetState.second >= initialState.second
                            if (!M_motion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (slideInHorizontally(tween(320)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(320)) { if (forward) -it / 6 else it / 6 } + fadeOut(tween(180)))
                        },
                        contentKey = { it.first },
                        label = "nav",
                    ) { (r, _) ->
                        when (r) {
                            Route.Home -> Home()
                            is Route.Day -> DayScreen(r.date)
                            is Route.Detail -> DetailScreen(r.metric)
                            is Route.HabitDetail -> HabitDetailScreen(r.id)
                            is Route.Settings -> r.page.Content()
                            is Route.EditHabit -> EditHabitScreen(r.id)
                            is Route.EditGoal -> EditGoalScreen(r.key)
                        }
                    }
                    SheetHost()
                }
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 96.dp),
                ) { d ->
                    Row(
                        Modifier.padding(horizontal = 16.dp).clip(CircleShape).background(M.c.text).padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(d.visuals.message, style = M.t.label, color = M.c.bg, modifier = Modifier.padding(vertical = 8.dp))
                        val action = d.visuals.actionLabel
                        if (action != null) {
                            Spacer(Modifier.width(12.dp))
                            Text(action, style = M.t.label, color = M.c.bg,
                                modifier = Modifier.clip(CircleShape).background(M.c.bg.copy(alpha = 0.12f)).pressable({ d.performAction() }).padding(horizontal = 14.dp, vertical = 8.dp))
                        } else Spacer(Modifier.width(12.dp))
                    }
                }
            }
        }
    }
}

// Read inside transitionSpec, which isn't composable.
private var M_motion = true

@Composable
private fun Home() {
    val app = LocalApp.current
    M_motion = M.motion
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(app.tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "tab") { t ->
            when (t) {
                Tab.Today -> TodayScreen()
                Tab.History -> HistoryScreen()
                Tab.You -> YouScreen()
            }
        }
        // Fade content out under the transparent status bar.
        StatusScrim(Modifier.align(Alignment.TopCenter))
        BottomBar(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun StatusScrim(modifier: Modifier = Modifier) {
    val bg = M.c.bg
    Box(
        modifier.fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0.85f), bg.copy(alpha = 0f))))
            .windowInsetsPadding(WindowInsets.statusBars).padding(bottom = 14.dp),
    )
}

@Composable
private fun BottomBar(modifier: Modifier) {
    val app = LocalApp.current
    val h = rememberHaptics()
    val tabs = listOf(Tab.Today to Ic.Today, Tab.History to Ic.History, Tab.You to Ic.You)
    val sheetOpen = app.sheet != null
    Box(modifier.fillMaxWidth()) {
        // Content fades out under the bar instead of being cut off by it.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to M.c.bg.copy(alpha = 0f), 0.45f to M.c.bg.copy(alpha = 0.85f), 1f to M.c.bg),
            ),
        )
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BoxWithConstraints(
                Modifier.weight(1f).height(64.dp)
                    .shadow(20.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                    .clip(CircleShape).background(M.c.card).border(1.dp, M.c.line, CircleShape).padding(5.dp),
            ) {
                val tabW = maxWidth / tabs.size
                val index = tabs.indexOfFirst { it.first == app.tab }
                val x by animateDpAsState(tabW * index, spring(dampingRatio = 0.78f, stiffness = 520f), label = "tab")
                // Sliding indicator behind the selected tab.
                Box(Modifier.offset(x = x).width(tabW).fillMaxHeight().clip(CircleShape).background(M.c.accent.copy(alpha = if (M.c.isDark) 0.16f else 0.14f)))
                Row(Modifier.fillMaxSize()) {
                    tabs.forEach { (t, ic) ->
                        val sel = app.tab == t
                        val tint by animateColorAsState(if (sel) M.c.accent else M.c.dim, label = "tint")
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                                .semantics { role = Role.Tab; selected = sel; contentDescription = t.name }
                                .pressable({
                                    if (!sel) { h.tick(); app.tab = t }
                                    // Tapping Today again jumps back to today.
                                    else if (t == Tab.Today && app.todayTabDate != Now.today()) { h.tick(); app.todayTabDate = Now.today() }
                                }, scale = 0.92f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(ic, tint = tint, size = 21.dp, weight = if (sel) 2.2f else 1.8f)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                t.name, color = tint, maxLines = 1,
                                style = M.t.caption.copy(fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium),
                            )
                        }
                    }
                }
            }
            val turn by animateFloatAsState(if (sheetOpen) 45f else 0f, label = "fab")
            Box(
                Modifier.size(64.dp)
                    .shadow(20.dp, CircleShape, ambientColor = M.c.accent, spotColor = M.c.accent)
                    .clip(CircleShape).background(M.c.accent)
                    .semantics { role = Role.Button; contentDescription = "Log something" }
                    .pressable({
                        h.confirm()
                        if (sheetOpen) app.closeSheet()
                        else app.open(Sheet.LogMenu(if (app.tab == Tab.Today) app.todayTabDate else Now.today()))
                    }, scale = 0.9f),
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Plus, tint = M.c.onAccent, size = 26.dp, weight = 2.4f, modifier = Modifier.rotate(turn)) }
        }
    }
}

/** Standard pushed screen: back button, serif title, scrolling content. */
@Composable
fun Page(
    title: String,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val app = LocalApp.current
    Box(Modifier.fillMaxSize().background(M.c.bg)) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(Ic.Back, bg = Color.Transparent) { app.pop() }
            Spacer(Modifier.weight(1f))
            actions()
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(title, style = M.t.title, color = M.c.text)
            if (subtitle != null) Text(subtitle, style = M.t.label, color = M.c.dim, modifier = Modifier.padding(top = 2.dp))
        }
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 40.dp)) {
            content()
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(24.dp))
        }
    }
    StatusScrim(Modifier.align(Alignment.TopCenter))
    }
}

val Bottom = PaddingValues(bottom = 120.dp)

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
fun Dot(color: Color, size: androidx.compose.ui.unit.Dp = 8.dp) =
    Box(Modifier.size(size).clip(CircleShape).background(color))

fun themeLabel(t: ThemeMode) = when (t) { ThemeMode.SYSTEM -> "System"; ThemeMode.DARK -> "Dark"; ThemeMode.LIGHT -> "Light" }
