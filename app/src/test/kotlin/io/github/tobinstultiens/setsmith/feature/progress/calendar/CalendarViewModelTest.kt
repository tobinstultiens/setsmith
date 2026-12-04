package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDays
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt())
    private val cardio = Category(id = 3, name = "Cardio", color = 0xFF43A047.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)

    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, squat, run))
    private val categories = FakeCategoryRepository(listOf(chest, legs, cardio))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: CalendarKey = CalendarKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
        extraExercises: FakeExerciseRepository = exercises,
        extraCategories: FakeCategoryRepository = categories,
    ): CalendarViewModel {
        val viewModel =
            CalendarViewModel(
                key,
                savedState,
                CurrentDate(clock),
                settings,
                workouts,
                workouts,
                extraExercises,
                ObserveCategoriesInOrderUseCase(extraCategories, settings),
                FakeSupersetRepository(workouts),
                times,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
        weightKg: Double = 50.0,
        reps: Int = 8,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps))

    @Test
    fun `opens on the month of today with its workouts counted and a dot per trained category`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(squat, LocalDate.of(2026, 12, 1))
            log(run, LocalDate.of(2026, 12, 10))
            log(bench, LocalDate.of(2026, 11, 30))

            val state = viewModel().uiState.value

            assertEquals(YearMonth.of(2026, 12), state.month)
            assertEquals(today, state.today)
            assertFalse(state.isLoading)
            assertEquals(2, state.workoutCount)
            assertEquals(WeekStart.MONDAY, state.weekStart)
            // Categories come in the user's order (alphabetical by default: Cardio, Chest, Legs).
            assertEquals(
                listOf(chest.color, legs.color),
                state.dots.getValue(LocalDate.of(2026, 12, 1)).colors,
            )
            assertEquals(listOf(cardio.color), state.dots.getValue(LocalDate.of(2026, 12, 10)).colors)
            assertNull(state.dots[LocalDate.of(2026, 12, 2)])
        }

    @Test
    fun `dots follow the manual category order`() =
        runTest {
            settings.setCategoryOrder(CategoryOrder.MANUAL)
            categories.reorderCategories(listOf(legs.id, cardio.id, chest.id))
            log(bench, today)
            log(squat, today)
            log(run, today)

            val dots =
                viewModel()
                    .uiState.value.dots
                    .getValue(today)

            assertEquals(listOf(legs.color, cardio.color, chest.color), dots.colors)
            assertEquals(listOf("Legs", "Cardio", "Chest"), dots.categoryNames)
        }

    @Test
    fun `the one dot option shows a single dot per workout day`() =
        runTest {
            log(bench, today)
            log(squat, today)
            val viewModel = viewModel()
            assertEquals(
                2,
                viewModel.uiState.value.dots
                    .getValue(today)
                    .colors.size,
            )

            viewModel.onOneDotChange(true)

            assertEquals(
                1,
                viewModel.uiState.value.dots
                    .getValue(today)
                    .colors.size,
            )
            assertTrue(settings.calendarDisplayOptions.first().oneDot)
        }

    @Test
    fun `a day with more categories than fit shows the cap and counts the rest`() =
        runTest {
            val many = (1L..6L).map { Category(id = it, name = "Category $it", color = it.toInt()) }
            val manyExercises =
                many.map {
                    Exercise(id = it.id, name = "Exercise ${it.id}", categoryId = it.id, type = ExerciseType.REPS)
                }
            for (exercise in manyExercises) log(exercise, today)

            val state =
                viewModel(
                    extraExercises = FakeExerciseRepository(manyExercises),
                    extraCategories = FakeCategoryRepository(many),
                ).uiState.value

            val dots = state.dots.getValue(today)
            assertEquals(WorkoutDays.MAX_DOTS, dots.colors.size)
            assertEquals(6 - WorkoutDays.MAX_DOTS, dots.hidden)
            assertEquals(6, dots.categoryNames.size)
        }

    @Test
    fun `changing the month loads that month and its count`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(bench, LocalDate.of(2027, 1, 5))
            log(squat, LocalDate.of(2027, 1, 20))
            log(run, LocalDate.of(2027, 3, 1))
            val viewModel = viewModel()

            viewModel.onNextMonth()
            assertEquals(YearMonth.of(2027, 1), viewModel.uiState.value.month)
            assertEquals(2, viewModel.uiState.value.workoutCount)
            // The neighbouring month is loaded as well, so a swipe finds its dots ready.
            assertEquals(
                1,
                viewModel.uiState.value.dots
                    .filterKeys { it.month.value == 12 }
                    .size,
            )
            assertNull(viewModel.uiState.value.dots[LocalDate.of(2027, 3, 1)])

            viewModel.onMonthChange(YearMonth.of(2027, 3))
            assertEquals(1, viewModel.uiState.value.workoutCount)
            viewModel.onPreviousMonth()
            assertEquals(YearMonth.of(2027, 2), viewModel.uiState.value.month)
            assertEquals(0, viewModel.uiState.value.workoutCount)
        }

    @Test
    fun `the week start comes from the settings`() =
        runTest {
            val viewModel = viewModel()

            settings.setWeekStart(WeekStart.SATURDAY)

            assertEquals(WeekStart.SATURDAY, viewModel.uiState.value.weekStart)
        }

    @Test
    fun `tapping a day selects it and shows its exercises, sets and comment`() =
        runTest {
            log(bench, today, weightKg = 80.0, reps = 8)
            log(bench, today, weightKg = 82.5, reps = 6)
            log(run, today)
            workouts.saveWorkoutComment(WorkoutComment(today, "Short on time"))
            val viewModel = viewModel()
            assertNull(viewModel.uiState.value.panel)

            viewModel.onDayClick(today)

            val state = viewModel.uiState.value
            assertEquals(today, state.selectedDate)
            val panel = state.panel!!
            assertEquals(today, panel.date)
            assertEquals("Short on time", panel.comment)
            assertEquals(listOf("Bench Press", "Run"), panel.exercises.map { it.name })
            assertEquals(
                listOf(1, 2),
                panel.exercises
                    .first()
                    .sets
                    .map { it.number },
            )
            assertEquals(
                listOf(80.0, 82.5),
                panel.exercises
                    .first()
                    .sets
                    .map { it.set.weightKg },
            )
            assertEquals(UnitSystem.METRIC, panel.exercises.first().weightUnit)
        }

    @Test
    fun `the panel weights follow the unit system`() =
        runTest {
            log(bench, today)
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel()

            viewModel.onDayClick(today)

            assertEquals(
                UnitSystem.IMPERIAL,
                viewModel.uiState.value.panel!!
                    .exercises
                    .single()
                    .weightUnit,
            )
        }

    @Test
    fun `a day with a comment but no sets shows the comment, is not a workout day and has no dot`() =
        runTest {
            val commentOnly = LocalDate.of(2026, 12, 4)
            workouts.saveWorkoutComment(WorkoutComment(commentOnly, "Rest day, sore knee"))
            log(bench, today)
            val viewModel = viewModel()

            viewModel.onDayClick(commentOnly)

            val state = viewModel.uiState.value
            assertEquals("Rest day, sore knee", state.panel!!.comment)
            assertEquals(emptyList<CalendarExerciseUi>(), state.panel!!.exercises)
            assertNull(state.dots[commentOnly])
            assertEquals(1, state.workoutCount)
        }

    @Test
    fun `the panel names the day's categories, its finished duration and the top set of each exercise`() =
        runTest {
            log(bench, today, weightKg = 60.0, reps = 8)
            log(bench, today, weightKg = 67.5, reps = 5)
            log(squat, today, weightKg = 100.0, reps = 3)
            val start = Instant.parse("2026-12-02T10:00:00Z")
            times.put(
                WorkoutTime(
                    today,
                    TimePoint(start, ZoneOffset.UTC),
                    TimePoint(start.plusSeconds(52 * 60L), ZoneOffset.UTC),
                ),
            )
            val viewModel = viewModel()

            viewModel.onDayClick(today)

            val panel = viewModel.uiState.value.panel!!
            assertEquals(listOf("Chest", "Legs"), panel.categoryNames)
            assertEquals(Duration.ofMinutes(52), panel.duration)
            val benchLine = panel.exercises.first { it.exerciseId == bench.id }
            assertEquals(2, benchLine.sets.size)
            assertEquals(67.5, benchLine.topSet!!.weightKg, 0.0)
            assertEquals(5, benchLine.topSet!!.reps)
            assertEquals(
                100.0,
                panel.exercises
                    .first { it.exerciseId == squat.id }
                    .topSet!!
                    .weightKg,
                0.0,
            )
        }

    @Test
    fun `a workout timer that still runs gives the panel no duration`() =
        runTest {
            log(bench, today)
            times.put(WorkoutTime(today, TimePoint(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)))
            val viewModel = viewModel()

            viewModel.onDayClick(today)

            assertNull(
                viewModel.uiState.value.panel!!
                    .duration,
            )
        }

    @Test
    fun `a day without anything has an empty panel`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onDayClick(LocalDate.of(2026, 12, 9))

            val panel = viewModel.uiState.value.panel!!
            assertNull(panel.comment)
            assertEquals(emptyList<CalendarExerciseUi>(), panel.exercises)
            assertEquals(emptyList<String>(), panel.categoryNames)
            assertNull(panel.duration)
        }

    @Test
    fun `the panel follows a change of the logged sets`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onDayClick(today)
            assertEquals(
                0,
                viewModel.uiState.value.panel!!
                    .exercises.size,
            )

            log(squat, today)

            assertEquals(
                listOf("Squat"),
                viewModel.uiState.value.panel!!
                    .exercises
                    .map { it.name },
            )
            assertEquals(1, viewModel.uiState.value.workoutCount)
        }

    @Test
    fun `a category filter with match all keeps the days that trained every chosen category`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(squat, LocalDate.of(2026, 12, 1))
            log(bench, LocalDate.of(2026, 12, 2))
            log(squat, LocalDate.of(2026, 12, 3))
            val viewModel = viewModel()
            assertEquals(3, viewModel.uiState.value.workoutCount)

            viewModel.onFilterCategoryToggle(chest.id)
            viewModel.onFilterCategoryToggle(legs.id)

            val state = viewModel.uiState.value
            assertTrue(state.filter.isActive)
            assertEquals(CategoryMatch.ALL, state.filter.categoryMatch)
            assertEquals(1, state.workoutCount)
            assertEquals(setOf(LocalDate.of(2026, 12, 1)), state.dots.keys)
        }

    @Test
    fun `a category filter with match any keeps the days that trained one of them`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(squat, LocalDate.of(2026, 12, 3))
            log(run, LocalDate.of(2026, 12, 5))
            val viewModel = viewModel()

            viewModel.onFilterCategoryToggle(chest.id)
            viewModel.onFilterCategoryToggle(legs.id)
            viewModel.onFilterMatchChange(CategoryMatch.ANY)

            assertEquals(2, viewModel.uiState.value.workoutCount)
            assertEquals(
                setOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3)),
                viewModel.uiState.value.dots.keys,
            )
            // A chosen category can be toggled off again.
            viewModel.onFilterCategoryToggle(legs.id)
            assertEquals(1, viewModel.uiState.value.workoutCount)
            assertEquals(listOf("Chest"), viewModel.uiState.value.filter.selectedCategoryNames)
        }

    @Test
    fun `an exercise filter with a weight criterion in kilograms`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1), weightKg = 100.0)
            log(bench, LocalDate.of(2026, 12, 3), weightKg = 60.0)
            log(squat, LocalDate.of(2026, 12, 4), weightKg = 140.0)
            val viewModel = viewModel()

            viewModel.onFilterExerciseChange(bench.id)
            assertEquals(2, viewModel.uiState.value.workoutCount)
            assertTrue(viewModel.uiState.value.filter.showWeight)
            assertTrue(viewModel.uiState.value.filter.showReps)

            viewModel.onFilterWeightChange("100")

            val state = viewModel.uiState.value
            assertEquals(1, state.workoutCount)
            assertEquals(setOf(LocalDate.of(2026, 12, 1)), state.dots.keys)
            assertEquals(UnitSystem.METRIC, state.filter.weightUnit)
        }

    @Test
    fun `an exercise filter with a weight criterion in pounds compares what is shown`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            log(
                bench,
                LocalDate.of(2026, 12, 1),
                weightKg = UnitConverter.toStoredKilograms(100.0, UnitSystem.IMPERIAL),
            )
            log(bench, LocalDate.of(2026, 12, 3), weightKg = UnitConverter.toStoredKilograms(95.0, UnitSystem.IMPERIAL))
            val viewModel = viewModel()

            viewModel.onFilterExerciseChange(bench.id)
            viewModel.onFilterWeightChange("100")

            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.filter.weightUnit)
            assertEquals(setOf(LocalDate.of(2026, 12, 1)), viewModel.uiState.value.dots.keys)
            // A comma works as the decimal separator.
            viewModel.onFilterWeightChange("95,5")
            assertEquals(setOf(LocalDate.of(2026, 12, 1)), viewModel.uiState.value.dots.keys)
        }

    @Test
    fun `an exercise set to pounds in a metric app shows pounds and filters by pounds`() =
        runTest {
            val poundsBench = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            val poundsExercises = FakeExerciseRepository(listOf(poundsBench, squat, run))
            val day = LocalDate.of(2026, 12, 1)
            log(poundsBench, day, weightKg = UnitConverter.toStoredKilograms(100.0, UnitSystem.IMPERIAL))
            log(
                poundsBench,
                LocalDate.of(2026, 12, 3),
                weightKg = UnitConverter.toStoredKilograms(95.0, UnitSystem.IMPERIAL),
            )
            val viewModel = viewModel(extraExercises = poundsExercises)

            viewModel.onDayClick(day)
            assertEquals(UnitSystem.METRIC, settings.unitSystem.first())
            assertEquals(
                UnitSystem.IMPERIAL,
                viewModel.uiState.value.panel!!
                    .exercises
                    .single()
                    .weightUnit,
            )

            viewModel.onFilterExerciseChange(poundsBench.id)
            viewModel.onFilterWeightChange("100")

            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.filter.weightUnit)
            // 100 means 100 lb for this exercise, not 100 kg.
            assertEquals(setOf(day), viewModel.uiState.value.dots.keys)
        }

    @Test
    fun `a weight criterion keeps its weight when the unit system changes`() =
        runTest {
            val day = LocalDate.of(2026, 12, 1)
            log(bench, day, weightKg = 100.0)
            log(bench, LocalDate.of(2026, 12, 3), weightKg = 90.0)
            val viewModel = viewModel()
            viewModel.onFilterExerciseChange(bench.id)
            viewModel.onFilterWeightChange("100")
            assertEquals(setOf(day), viewModel.uiState.value.dots.keys)

            settings.setUnitSystem(UnitSystem.IMPERIAL)

            // 100 kg is shown as 220.46 lb and still selects the same days, rather than becoming 100 lb.
            assertEquals("220.46", viewModel.uiState.value.filter.weightText)
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.filter.weightUnit)
            assertEquals(setOf(day), viewModel.uiState.value.dots.keys)

            // Typing in the new unit replaces it, and switching back shows kilograms again.
            viewModel.onFilterWeightChange("200")
            assertEquals(setOf(day), viewModel.uiState.value.dots.keys)
            settings.setUnitSystem(UnitSystem.METRIC)
            assertEquals("90.72", viewModel.uiState.value.filter.weightText)
            assertEquals(setOf(day), viewModel.uiState.value.dots.keys)
        }

    @Test
    fun `weight and reps criteria both have to be met by one set`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1), weightKg = 100.0, reps = 3)
            log(bench, LocalDate.of(2026, 12, 3), weightKg = 80.0, reps = 10)
            log(bench, LocalDate.of(2026, 12, 3), weightKg = 105.0, reps = 5)
            val viewModel = viewModel()
            viewModel.onFilterExerciseChange(bench.id)

            viewModel.onFilterWeightChange("100")
            viewModel.onFilterRepsChange("5")

            assertEquals(setOf(LocalDate.of(2026, 12, 3)), viewModel.uiState.value.dots.keys)
            viewModel.onFilterRepsChange("")
            assertEquals(2, viewModel.uiState.value.workoutCount)
        }

    @Test
    fun `criteria are offered only for what the exercise records, and dropped on a change`() =
        runTest {
            log(bench, today)
            log(run, today)
            val viewModel = viewModel()
            viewModel.onFilterExerciseChange(bench.id)
            viewModel.onFilterWeightChange("50")
            viewModel.onFilterRepsChange("5")

            viewModel.onFilterExerciseChange(run.id)

            val filter = viewModel.uiState.value.filter
            assertFalse(filter.showWeight)
            assertFalse(filter.showReps)
            assertEquals("", filter.weightText)
            assertEquals("", filter.repsText)
            assertEquals(1, viewModel.uiState.value.workoutCount)
        }

    @Test
    fun `category and exercise filters combine with and, and one action clears them`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(squat, LocalDate.of(2026, 12, 1))
            log(bench, LocalDate.of(2026, 12, 3))
            val viewModel = viewModel()

            viewModel.onFilterCategoryToggle(legs.id)
            viewModel.onFilterExerciseChange(bench.id)
            assertEquals(setOf(LocalDate.of(2026, 12, 1)), viewModel.uiState.value.dots.keys)

            viewModel.onFilterClear()

            val state = viewModel.uiState.value
            assertFalse(state.filter.isActive)
            assertEquals(2, state.workoutCount)
            assertNull(state.filter.selectedExercise)
            assertEquals(emptyList<String>(), state.filter.selectedCategoryNames)
        }

    @Test
    fun `a filter that matches nothing leaves no workout and the header count follows`() =
        runTest {
            log(bench, today)
            val viewModel = viewModel()

            viewModel.onFilterCategoryToggle(cardio.id)

            assertEquals(0, viewModel.uiState.value.workoutCount)
            assertEquals(emptyMap<LocalDate, DayDotsUi>(), viewModel.uiState.value.dots)
        }

    @Test
    fun `the filter dialog opens and closes and offers the categories and exercises`() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.filter.isDialogOpen)

            viewModel.onFilterClick()

            val filter = viewModel.uiState.value.filter
            assertTrue(filter.isDialogOpen)
            assertEquals(listOf("Cardio", "Chest", "Legs"), filter.categories.map { it.name })
            assertEquals(listOf("Bench Press", "Run", "Squat"), filter.exercises.map { it.name })
            viewModel.onFilterDismiss()
            assertFalse(viewModel.uiState.value.filter.isDialogOpen)
        }

    @Test
    fun `the list view shows the workouts newest first and stores the view choice`() =
        runTest {
            log(bench, LocalDate.of(2026, 3, 1))
            log(squat, LocalDate.of(2026, 12, 1))
            log(run, LocalDate.of(2026, 7, 4))
            val viewModel = viewModel()

            viewModel.onViewChange(CalendarView.LIST)

            val state = viewModel.uiState.value
            assertEquals(CalendarView.LIST, settings.calendarDisplayOptions.first().view)
            assertEquals(
                listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 7, 4), LocalDate.of(2026, 3, 1)),
                state.entries.map { it.date },
            )
            assertEquals(3, state.workoutCount)
            assertEquals(
                listOf("Squat"),
                state.entries
                    .first()
                    .exercises
                    .map { it.name },
            )
        }

    @Test
    fun `the list loads a year at a time and offers earlier years`() =
        runTest {
            log(bench, LocalDate.of(2026, 1, 10))
            log(bench, LocalDate.of(2025, 6, 10))
            log(bench, LocalDate.of(2023, 6, 10))
            val viewModel = viewModel()
            viewModel.onViewChange(CalendarView.LIST)
            assertEquals(1, viewModel.uiState.value.entries.size)
            assertTrue(viewModel.uiState.value.hasEarlier)

            viewModel.onLoadEarlier()
            assertEquals(2, viewModel.uiState.value.entries.size)
            assertTrue(viewModel.uiState.value.hasEarlier)

            viewModel.onLoadEarlier()
            viewModel.onLoadEarlier()
            assertEquals(3, viewModel.uiState.value.entries.size)
            assertFalse(viewModel.uiState.value.hasEarlier)
        }

    @Test
    fun `the filter limits the list too and the count follows it`() =
        runTest {
            log(bench, LocalDate.of(2026, 12, 1))
            log(squat, LocalDate.of(2026, 11, 1))
            val viewModel = viewModel()
            viewModel.onViewChange(CalendarView.LIST)

            viewModel.onFilterCategoryToggle(legs.id)

            assertEquals(
                listOf(LocalDate.of(2026, 11, 1)),
                viewModel.uiState.value.entries
                    .map { it.date },
            )
            assertEquals(1, viewModel.uiState.value.workoutCount)
        }

    @Test
    fun `every list display option is stored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onListShowDotsChange(false)
            viewModel.onListShowCategoryNamesChange(false)
            viewModel.onListShowSetsChange(false)

            val options = viewModel.uiState.value.options
            assertFalse(options.listShowDots)
            assertFalse(options.listShowCategoryNames)
            assertFalse(options.listShowSets)
            assertEquals(options, settings.calendarDisplayOptions.first())
        }

    @Test
    fun `in picker mode tapping a day returns it, there is no panel and the filter is ignored`() =
        runTest {
            log(bench, today)
            val viewModel = viewModel(CalendarKey(pickRequest = "copy", date = "2026-12-02"))
            viewModel.onFilterCategoryToggle(cardio.id)
            viewModel.onFilterClick()

            val before = viewModel.uiState.value
            assertTrue(before.isPicker)
            assertEquals(today, before.selectedDate)
            assertNull(before.panel)
            assertFalse(before.filter.isActive)
            assertFalse(before.filter.isDialogOpen)
            assertEquals(1, before.workoutCount)
            assertNotNull(before.dots[today])
            assertNull(before.pickedDate)

            viewModel.onDayClick(LocalDate.of(2026, 12, 15))

            assertEquals(LocalDate.of(2026, 12, 15), viewModel.uiState.value.pickedDate)
            assertNull(viewModel.uiState.value.panel)
            viewModel.onPickHandled()
            assertNull(viewModel.uiState.value.pickedDate)
        }

    @Test
    fun `the picker opens on the month of the given date and always shows the month view`() =
        runTest {
            settings.setCalendarDisplayOptions(settings.calendarDisplayOptions.first().copy(view = CalendarView.LIST))
            log(bench, LocalDate.of(2027, 2, 3))

            val state = viewModel(CalendarKey(pickRequest = "move", date = "2027-02-10")).uiState.value

            assertEquals(YearMonth.of(2027, 2), state.month)
            assertEquals(CalendarView.MONTH, state.view)
            assertEquals(1, state.workoutCount)
        }

    @Test
    fun `the month, selected day and filter are restored from the saved state`() =
        runTest {
            log(bench, LocalDate.of(2027, 1, 5))
            log(squat, LocalDate.of(2027, 1, 6))
            val saved = SavedStateHandle()
            val first = viewModel(savedState = saved)
            first.onNextMonth()
            first.onDayClick(LocalDate.of(2027, 1, 6))
            first.onFilterCategoryToggle(legs.id)
            first.onFilterMatchChange(CategoryMatch.ANY)
            first.onFilterExerciseChange(squat.id)
            first.onFilterWeightChange("40")
            first.onFilterClick()

            // A new ViewModel on the same saved state, as after rotation or the process being killed.
            val restored = viewModel(savedState = saved).uiState.value

            assertEquals(YearMonth.of(2027, 1), restored.month)
            assertEquals(LocalDate.of(2027, 1, 6), restored.selectedDate)
            assertEquals(LocalDate.of(2027, 1, 6), restored.panel!!.date)
            assertEquals(listOf("Legs"), restored.filter.selectedCategoryNames)
            assertEquals(CategoryMatch.ANY, restored.filter.categoryMatch)
            assertEquals(squat.id, restored.filter.selectedExercise!!.id)
            assertEquals("40", restored.filter.weightText)
            assertTrue(restored.filter.isDialogOpen)
            assertEquals(1, restored.workoutCount)
        }

    @Test
    fun `an unreadable saved month falls back to today's month`() =
        runTest {
            val saved = SavedStateHandle(mapOf("month" to "garbage", "selected_date" to "nope"))

            val state = viewModel(savedState = saved).uiState.value

            assertEquals(YearMonth.of(2026, 12), state.month)
            assertNull(state.selectedDate)
        }

    @Test
    fun `today moves on at midnight without moving the visible month`() =
        runTest {
            clock.instant = java.time.Instant.parse("2026-12-31T23:30:00Z")
            val viewModel = viewModel()
            assertEquals(LocalDate.of(2026, 12, 31), viewModel.uiState.value.today)

            clock.advance(Duration.ofHours(1))
            advanceTimeBy(Duration.ofHours(1).toMillis() + 10)

            assertEquals(LocalDate.of(2027, 1, 1), viewModel.uiState.value.today)
            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)
        }

    @Test
    fun `the today action shows the month of today`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMonthChange(YearMonth.of(2025, 3))

            viewModel.onTodayClick()

            assertEquals(YearMonth.of(2026, 12), viewModel.uiState.value.month)
            assertEquals(today, viewModel.uiState.value.selectedDate)
        }
}
