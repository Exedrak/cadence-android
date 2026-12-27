package dev.exedrak.cadence.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.agenda.buildAgenda
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.project.projectOverviews
import dev.exedrak.cadence.core.domain.stats.statsOverview
import dev.exedrak.cadence.core.domain.update.AppVersion
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.feature.activities.ActivitiesScreen
import dev.exedrak.cadence.feature.activities.ActivitiesUiState
import dev.exedrak.cadence.feature.agenda.AgendaDay
import dev.exedrak.cadence.feature.agenda.AgendaMode
import dev.exedrak.cadence.feature.agenda.AgendaScreen
import dev.exedrak.cadence.feature.agenda.AgendaSelection
import dev.exedrak.cadence.feature.agenda.AgendaUiState
import dev.exedrak.cadence.feature.backup.BackupProgress
import dev.exedrak.cadence.feature.backup.BackupSection
import dev.exedrak.cadence.feature.backup.BackupUiState
import dev.exedrak.cadence.feature.editor.ActivityEditorScreen
import dev.exedrak.cadence.feature.editor.ActivityForm
import dev.exedrak.cadence.feature.editor.EditorUiState
import dev.exedrak.cadence.feature.projects.ProjectDetailScreen
import dev.exedrak.cadence.feature.projects.ProjectDetailUiState
import dev.exedrak.cadence.feature.projects.ProjectsScreen
import dev.exedrak.cadence.feature.projects.ProjectsUiState
import dev.exedrak.cadence.feature.settings.SettingsScreen
import dev.exedrak.cadence.feature.stats.StatsScreen
import dev.exedrak.cadence.feature.stats.StatsUiState
import dev.exedrak.cadence.feature.update.UpdateUiState
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Renders the README screenshots on the JVM. Run `.\gradlew.bat :app:recordRoborazziDebug` to refresh them.
 *
 * Skipped in normal test runs: the images are documentation, not assertions, and font rendering differs between
 * operating systems, so they are not compared in CI.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class ReadmeScreenshots {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun onlyWhenRecording() {
        assumeTrue(System.getProperty("roborazzi.test.record") == "true")
    }

    @Test
    fun agendaDay() = capture("agenda_day", darkTheme = false) { AgendaScreen(dayState(), {}, {}, {}, now = now) }

    @Test
    fun agendaDayDark() =
        capture("agenda_day_dark", darkTheme = true) { AgendaScreen(dayState(), {}, {}, {}, now = now) }

    /** Largest system font size: nothing should be cut off or overlap. */
    @Test
    @Config(fontScale = 2f)
    fun agendaDayLargeFont() =
        capture("agenda_day_large_font", darkTheme = false) { AgendaScreen(dayState(), {}, {}, {}, now = now) }

    @Test
    fun agendaWeek() =
        capture("agenda_week", darkTheme = true) {
            AgendaScreen(periodState(AgendaMode.WEEK), {}, {}, {}, now = now)
        }

    @Test
    fun agendaMonth() =
        capture("agenda_month", darkTheme = false) { AgendaScreen(periodState(AgendaMode.MONTH), {}, {}, {}) }

    @Test
    fun projects() =
        capture("projects", darkTheme = false) {
            ProjectsScreen(ProjectsUiState.Loaded(overviews, emptyList()), {}, {})
        }

    @Test
    fun projectDetail() =
        capture("project_detail", darkTheme = true) {
            ProjectDetailScreen(ProjectDetailUiState.Loaded(overviews.first()), {}, {}, {}, {}, {})
        }

    @Test
    fun stats() =
        capture("stats", darkTheme = false) {
            StatsScreen(StatsUiState.Loaded(statsOverview(activities, history, today, WeekFields.of(Locale.US))))
        }

    @Test
    fun editor() =
        capture("editor", darkTheme = false) {
            ActivityEditorScreen(
                EditorUiState(
                    form = ActivityForm.from(planning).copy(endDate = LocalDate.of(2026, 12, 31)),
                    isNew = false,
                ),
                {},
                {},
            )
        }

    @Test
    fun activities() =
        capture("activities", darkTheme = true) {
            ActivitiesScreen(ActivitiesUiState.Loaded(activities.sortedBy { it.title }), {}, {})
        }

    @Test
    fun settings() =
        capture("settings", darkTheme = false) {
            SettingsScreen(
                UpdateUiState(supported = true, installedVersion = "0.4.0", available = settingsUpdate),
                {},
                {},
                backup = {
                    BackupSection(
                        BackupUiState(BackupProgress.Exported),
                        onExport = {},
                        onPickRestore = {},
                        onEvent = {},
                    )
                },
            )
        }

    private fun capture(
        name: String,
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent { CadenceTheme(darkTheme = darkTheme, dynamicColor = false, content = content) }
        // Tests run from the module folder; the images live in the repository's docs folder.
        composeRule.onRoot().captureRoboImage("../docs/screenshots/$name.png")
    }

    private fun dayState(): AgendaUiState {
        val statuses = mapOf(OccurrenceKey(workout.id, today) to OccurrenceStatus.DONE)
        val entries = buildAgenda(activities + tasks, statuses, today, today, zone)
        return AgendaUiState(
            selection = AgendaSelection(AgendaMode.DAY, today),
            today = today,
            days = listOf(AgendaDay(today, entries)),
            projects = projects.filter { it.isActiveOn(today) },
            isLoading = false,
        )
    }

    private fun periodState(mode: AgendaMode): AgendaUiState {
        val selection = AgendaSelection(mode, today)
        val weekFields = WeekFields.of(Locale.US)
        val days =
            generateSequence(selection.firstDay(weekFields)) { it.plusDays(1) }
                .takeWhile { !it.isAfter(selection.lastDay(weekFields)) }
                .map { date ->
                    val statuses =
                        if (date.isBefore(today)) {
                            (activities + tasks).associate { OccurrenceKey(it.id, date) to OccurrenceStatus.DONE }
                        } else {
                            emptyMap()
                        }
                    AgendaDay(date, buildAgenda(activities + tasks, statuses, date, date, zone))
                }.toList()
        return AgendaUiState(
            selection = selection,
            today = today,
            days = days,
            projects =
                projects.filter {
                    !it.endDate.isBefore(days.first().date) &&
                        !it.startDate.isAfter(days.last().date)
                },
            isLoading = false,
        )
    }

    private companion object {
        val today: LocalDate = LocalDate.of(2026, 12, 9)
        val zone: ZoneId = ZoneId.of("America/Bogota")
        val now: LocalDateTime = today.atTime(9, 40)
        val settingsUpdate =
            AvailableUpdate(
                version = AppVersion(0, 5, 0),
                downloadUrl = "https://github.com/Exedrak/cadence-android/releases/download/v0.5.0/app-release.apk",
                sizeBytes = 2_300_000,
                sha256 = null,
                notes = "### Added\n\n- Projects with tasks and progress.\n- Streaks, stats and a home-screen widget.",
            )
        val weekdays =
            setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

        fun activity(
            id: Long,
            title: String,
            rule: RecurrenceRule,
            start: LocalTime,
            minutes: Long,
            reminders: Set<ReminderOffset> = emptySet(),
            color: ActivityColor = ActivityColor.DEFAULT,
        ) = Activity(
            ActivityId(id),
            title,
            Schedule(rule, today.minusDays(30)),
            TimeBox(start, Duration.ofMinutes(minutes)),
            reminders,
            color,
        )

        val workout =
            activity(
                1,
                "Morning workout",
                RecurrenceRule.Daily,
                LocalTime.of(6, 30),
                45,
                setOf(ReminderOffset.AT_START),
                ActivityColor.ORANGE,
            )
        val planning =
            activity(
                2,
                "Deep work",
                RecurrenceRule.Weekly(weekdays),
                LocalTime.of(9, 0),
                120,
                setOf(ReminderOffset.minutesBefore(10), ReminderOffset.AT_START),
                ActivityColor.BLUE,
            )
        val standup =
            activity(
                3,
                "Team stand-up",
                RecurrenceRule.Weekly(weekdays),
                LocalTime.of(10, 30),
                15,
                color = ActivityColor.PURPLE,
            )
        val review =
            activity(
                4,
                "Code review",
                RecurrenceRule.EveryNDays(2),
                LocalTime.of(10, 45),
                30,
                color = ActivityColor.GREEN,
            )
        val reading =
            activity(
                5,
                "Reading",
                RecurrenceRule.Daily,
                LocalTime.of(21, 0),
                30,
                setOf(ReminderOffset.minutesBefore(5)),
                ActivityColor.PINK,
            )
        val activities = listOf(workout, planning, standup, review, reading)

        val launch = Project(ProjectId(1), "Portfolio launch", ActivityColor.RED, today.minusDays(2), today.plusDays(9))
        val move = Project(ProjectId(2), "Move apartment", ActivityColor.AMBER, today.plusDays(10), today.plusDays(25))

        fun task(
            id: Long,
            title: String,
            date: LocalDate,
            start: LocalTime,
            minutes: Long,
            project: Project = launch,
        ) = Activity(
            ActivityId(id),
            title,
            Schedule(RecurrenceRule.Once, date),
            TimeBox(start, Duration.ofMinutes(minutes)),
            color = project.color,
            projectId = project.id,
        )

        val tasks =
            listOf(
                task(20, "Write case study", today.minusDays(1), LocalTime.of(14, 0), 90),
                task(21, "Record demo video", today, LocalTime.of(15, 0), 60),
                task(22, "Publish release notes", today.plusDays(2), LocalTime.of(16, 0), 45),
                task(23, "Share with recruiters", today.plusDays(7), LocalTime.of(12, 0), 30),
                task(30, "Pack the books", today.plusDays(12), LocalTime.of(18, 0), 60, move),
            )
        val doneTasks = mapOf(OccurrenceKey(ActivityId(20), today.minusDays(1)) to OccurrenceStatus.DONE)
        val projects = listOf(launch, move)

        /** Eight weeks of history: most blocks done, a few missed or skipped, so streaks and weeks differ. */
        val history: Map<OccurrenceKey, OccurrenceStatus> =
            buildMap {
                activities.forEach { activity ->
                    activity.schedule.datesBetween(today.minusDays(56), today.minusDays(1)).forEach { date ->
                        val seed = (date.toEpochDay() * 7 + activity.id.value * 3) % 10
                        val missEvery = if (activity == reading) 4 else 9
                        when {
                            seed < 1 -> put(OccurrenceKey(activity.id, date), OccurrenceStatus.SKIPPED)
                            seed % missEvery == 0L && date.isBefore(today.minusDays(activity.id.value + 1)) -> Unit
                            else -> put(OccurrenceKey(activity.id, date), OccurrenceStatus.DONE)
                        }
                    }
                }
            }
        val overviews = projectOverviews(projects, tasks, doneTasks)
    }
}
