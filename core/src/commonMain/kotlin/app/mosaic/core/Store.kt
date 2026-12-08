package app.mosaic.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The whole app state lives in one JSON file. A personal tracker stays small
 * (years of entries are a few MB at most), so a single document is simpler and
 * faster than a database, and export/import is just this file.
 */
class MosaicStore(dir: String) {
    private val file = Path(dir, "mosaic.json")
    private val tmp = Path(dir, "mosaic.json.tmp")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val writeLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    /** Called after every change (widgets and reminders hook in here). */
    var onChanged: ((AppData) -> Unit)? = null

    init {
        // Carry unfinished to-dos forward and stamp the first day of use.
        update { it.rollover(Now.today()) }
    }

    /** Applies [transform] and returns the state from before, for undo. */
    fun update(transform: (AppData) -> AppData): AppData {
        val before = _data.getAndUpdate(transform)
        val after = _data.value
        if (after != before) {
            scope.launch { save() }
            onChanged?.invoke(after)
        }
        return before
    }

    fun replace(data: AppData) { update { data } }

    suspend fun flush() = save()

    fun exportJson(): String = json.encodeToString(AppData.serializer(), _data.value)

    fun importJson(text: String): Boolean = try {
        val parsed = decode(text)
        replace(parsed.migrate().copy(onboarded = true))
        true
    } catch (e: Exception) {
        false
    }

    private suspend fun save() = writeLock.withLock {
        val text = json.encodeToString(AppData.serializer(), _data.value)
        SystemFileSystem.sink(tmp).buffered().use { it.writeString(text) }
        SystemFileSystem.atomicMove(tmp, file)
    }

    private fun load(): AppData {
        if (!SystemFileSystem.exists(file)) return Seed.initial()
        return try {
            val text = SystemFileSystem.source(file).buffered().use { it.readString() }
            decode(text)
        } catch (e: Exception) {
            // Keep the unreadable file instead of overwriting it.
            runCatching { SystemFileSystem.atomicMove(file, Path(file.parent!!, "mosaic.corrupt-${Now.millis()}.json")) }
            Seed.initial()
        }
    }

    companion object {
        /**
         * Older files may mention things the app no longer has (the v1/v2 checklist).
         * Enum names inside lists and map keys aren't covered by ignoreUnknownKeys,
         * so strip them before decoding.
         */
        fun decode(text: String): AppData {
            val root = json.parseToJsonElement(text).jsonObject
            val prefs = root["prefs"]?.jsonObject
            val score = root["score"]?.jsonObject
            fun JsonArray.known(names: Set<String>) = JsonArray(filter { it.jsonPrimitive.content in names })
            val sections = Section.entries.map { it.name }.toSet()
            val components = Component.entries.map { it.name }.toSet()
            val fixed = buildJsonObject {
                root.forEach { (k, v) ->
                    when {
                        k == "prefs" && prefs != null -> put(k, buildJsonObject {
                            prefs.forEach { (pk, pv) ->
                                put(pk, if ((pk == "sections" || pk == "hiddenSections") && pv is JsonArray) pv.known(sections) else pv)
                            }
                        })
                        k == "score" && score != null -> put(k, buildJsonObject {
                            score.forEach { (sk, sv) ->
                                put(sk, if (sk == "weights" && sv is JsonObject) JsonObject(sv.filterKeys { it in components }) else sv)
                            }
                        })
                        else -> put(k, v)
                    }
                }
            }
            return json.decodeFromJsonElement(AppData.serializer(), fixed).migrate()
        }

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            allowStructuredMapKeys = true
        }
    }
}

object Seed {
    fun initial(): AppData = AppData(
        drinkTypes = listOf(
            DrinkType("water", "Water", 1.0),
            DrinkType("tea", "Tea", 0.9),
            DrinkType("coffee", "Coffee", 0.8),
            DrinkType("juice", "Juice", 0.9),
        ),
        containers = listOf(
            Container("c250", 250, "Glass"),
            Container("c500", 500, "Bottle"),
            Container("c750", 750, "Large bottle"),
        ),
        activityTypes = listOf("Gym", "Walk", "Run", "Cycling", "Yoga", "Study", "Reading")
            .map { ActivityType(it.lowercase(), it) },
        checks = listOf(
            Check("chk_water", "Drank enough water?", true, AutoSource.WATER_GOAL),
            Check("chk_weigh", "Weighed in?", true, AutoSource.WEIGHED_IN),
            Check("chk_protein", "Hit protein target?", true, AutoSource.PROTEIN_GOAL),
            Check("chk_sugar", "Ate sugar?", false, null),
        ),
    )

    /** Starter habits offered during onboarding. */
    fun starterHabits(today: String): List<Habit> = listOf(
        Habit(newId(), "Meditate", "🧘", HabitKind.TIMED, 10.0, "min", createdOn = today),
        Habit(newId(), "Read", "📖", HabitKind.TIMED, 20.0, "min", createdOn = today),
        Habit(newId(), "Gym", "🏋️", HabitKind.BOOL, schedule = Schedule(ScheduleKind.TIMES_PER_WEEK, timesPerWeek = 4), createdOn = today),
        Habit(newId(), "Push-ups", "💪", HabitKind.COUNT, 50.0, "reps", createdOn = today),
        Habit(newId(), "No phone in bed", "📵", HabitKind.BOOL, createdOn = today),
        Habit(newId(), "Journal", "✍️", HabitKind.BOOL, createdOn = today),
        Habit(newId(), "Vitamins", "💊", HabitKind.BOOL, createdOn = today),
        Habit(newId(), "10k steps", "🚶", HabitKind.BOOL, createdOn = today),
    )
}
