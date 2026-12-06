package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.LocalClock
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The layout of the home screen (UI-01) on a [HomeUiState] directly: the exercise blocks and what is in them, a
 * superset, the slim line of workout time and comment in its four states, the empty day, selection mode, the display
 * options as they reach the screen, and how many sets fit a 360 x 640 dp screen. Native graphics, so text has the size
 * of a real font and the heights mean something.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class HomeBlocksScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val red = 0xFFE53935.toInt()
    private val blue = 0xFF1E88E5.toInt()

    private val opened = mutableListOf<Long>()
    private val held = mutableListOf<Long>()
    private val toggled = mutableListOf<Long>()
    private var started = 0
    private var copiedPrevious = 0
    private var timeClicks = 0
    private var commentClicks = 0

    private fun set(
        id: Long,
        exerciseId: Long,
        weightKg: Double = 0.0,
        reps: Int = 0,
        comment: String = "",
        isPersonalRecord: Boolean = false,
        distanceMetres: Double = 0.0,
        durationSeconds: Long = 0,
        effort: Int? = null,
    ) = NumberedSet(
        number = id.toInt(),
        set =
            WorkoutSet(
                id = id,
                exerciseId = exerciseId,
                date = today,
                weightKg = weightKg,
                reps = reps,
                comment = comment,
                isPersonalRecord = isPersonalRecord,
                distanceMetres = distanceMetres,
                distanceUnit = DistanceUnit.KILOMETRES,
                durationSeconds = durationSeconds,
                effort = Effort.ofStored(effort),
            ),
    )

    private fun bench(
        isSelected: Boolean = false,
        categoryName: String? = "Chest",
        categoryColor: Int? = red,
        superset: SupersetLabel? = null,
        progress: CompletionProgress = CompletionProgress(0, 0),
    ) = HomeExerciseUi(
        exerciseId = 1,
        name = "Barbell Bench Press",
        type = ExerciseType.WEIGHT_AND_REPS,
        categoryName = categoryName,
        categoryColor = categoryColor,
        sets =
            listOf(
                set(1, 1, 60.0, 8),
                set(2, 1, 62.5, 8, isPersonalRecord = true),
                set(3, 1, 65.0, 6, comment = "Felt heavy", isPersonalRecord = true),
            ),
        progress = progress,
        isSelected = isSelected,
        superset = superset,
    )

    private fun pullUps(superset: SupersetLabel? = null) =
        HomeExerciseUi(
            exerciseId = 2,
            name = "Pull-up",
            type = ExerciseType.REPS,
            categoryName = "Back",
            categoryColor = blue,
            sets = listOf(set(4, 2, reps = 12), set(5, 2, reps = 10)),
            superset = superset,
        )

    private fun run5k() =
        HomeExerciseUi(
            exerciseId = 3,
            name = "Run",
            type = ExerciseType.DISTANCE_AND_TIME,
            categoryName = "Cardio",
            categoryColor = blue,
            sets = listOf(set(6, 3, distanceMetres = 5000.0, durationSeconds = 1500)),
        )

    private fun state(
        exercises: List<HomeExerciseUi> = emptyList(),
        comment: String? = null,
        time: WorkoutTime? = null,
        selection: HomeSelectionUi? = null,
        previous: LocalDate? = null,
        showProgress: Boolean = false,
        unitSystem: UnitSystem = UnitSystem.Default,
        showEffort: Boolean = true,
    ) = HomeUiState(
        date = today,
        relativeDay = RelativeDay.TODAY,
        isLoading = false,
        exercises = exercises,
        showProgress = showProgress,
        unitSystem = unitSystem,
        workoutComment = comment,
        selection = selection,
        transfer = HomeTransferUi(previousWorkout = previous),
        timer = HomeTimerUi(date = today, today = today, time = time),
        showEffort = showEffort,
    )

    private fun setContent(state: HomeUiState) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalClock provides Clock.fixed(Instant.parse("2026-12-02T18:00:00Z"), ZoneOffset.UTC),
            ) {
                SetsmithTheme { Screen(state) }
            }
        }
    }

    @Composable
    private fun Screen(state: HomeUiState) {
        HomeScreen(
            state = state,
            onPreviousDayClick = {},
            onNextDayClick = {},
            onTodayClick = {},
            onCalendarClick = {},
            onAddExerciseClick = { started++ },
            onExerciseClick = { opened += it },
            onDrawerItemClick = {},
            onCommentWorkoutClick = { commentClicks++ },
            selection =
                HomeSelectionActions(
                    onLongClick = { held += it },
                    onToggle = { toggled += it },
                ),
            transfer = HomeTransferActions(onCopyPreviousClick = { copiedPrevious++ }),
            timer = HomeTimerActions(onEntryOpen = { timeClicks++ }),
        )
    }

    private fun finishedTime() =
        WorkoutTime(
            today,
            TimePoint(Instant.parse("2026-12-02T17:05:00Z"), ZoneOffset.UTC),
            TimePoint(Instant.parse("2026-12-02T17:57:00Z"), ZoneOffset.UTC),
        )

    private fun line() = composeRule.onNodeWithTag(WORKOUT_LINE_TAG)

    private fun withEfforts() =
        bench().copy(
            sets =
                listOf(
                    set(1, 1, 60.0, 8, effort = 8),
                    set(2, 1, 62.5, 8, isPersonalRecord = true, effort = 9),
                    set(3, 1, 65.0, 6),
                ),
        )

    @Test
    fun `a set with an effort shows @8 between its values and the record mark, read as effort 8 (EFF-02)`() {
        setContent(state(listOf(withEfforts(), pullUps())))

        composeRule.onNodeWithContentDescription("60 kg, 8 reps, effort 8").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("62.5 kg, 8 reps, effort 9, Personal record").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("65 kg, 6 reps").assertIsDisplayed()
        val reps = composeRule.onAllNodesWithText("reps", useUnmergedTree = true)[1].getUnclippedBoundsInRoot()
        val mark = composeRule.onNodeWithText("@9", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val row = composeRule.onNodeWithContentDescription("62.5 kg, 8 reps, effort 9, Personal record")
        assertTrue("the mark after the reps", mark.left >= reps.right)
        // The record mark is the row's last column, a 32 dp slot at its end: the mark ends before it.
        assertTrue("the mark before the record mark", mark.right <= row.getUnclippedBoundsInRoot().right - 32.dp)
        // A block without any effort keeps its columns as they were.
        composeRule.onNodeWithContentDescription("12 reps").assertIsDisplayed()
    }

    @Test
    fun `a drop sits under its set with an arrow and the word drop, never a record (EFF-03)`() {
        val drop =
            set(4, 1, 42.5, 10, isPersonalRecord = true, effort = 10).let {
                it.copy(
                    number = 1,
                    isDrop = true,
                    set = it.set.copy(parentSetId = 1, setType = SetType.DROP),
                )
            }
        val chain = bench().copy(sets = listOf(set(1, 1, 60.0, 8), drop, set(2, 1, 62.5, 8).copy(number = 2)))
        setContent(state(listOf(chain)))

        val set = composeRule.onNodeWithContentDescription("60 kg, 8 reps")
        val row = composeRule.onNodeWithContentDescription("drop of set 1, 42.5 kg, 10 reps")
        row.assertIsDisplayed()
        assertTrue(row.getUnclippedBoundsInRoot().top >= set.getUnclippedBoundsInRoot().bottom)
        composeRule.onNodeWithText("↳", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("drop", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("@10", useUnmergedTree = true).assertDoesNotExist()
        // The sets themselves still show no numbers on the home screen.
        composeRule.onNodeWithContentDescription("62.5 kg, 8 reps").assertIsDisplayed()
    }

    @Test
    fun `with Track effort off no set shows its effort (EFF-02)`() {
        setContent(state(listOf(withEfforts()), showEffort = false))

        composeRule.onNodeWithContentDescription("60 kg, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("62.5 kg, 8 reps, Personal record").assertIsDisplayed()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("@9", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a block has the name and the category, and its sets in columns without set numbers`() {
        setContent(state(listOf(bench(), pullUps(), run5k())))

        // One item per block: the exercise, its category, then every set as it is read to TalkBack.
        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        // Two values and the comment and record marks in the row, never "80 kg × 8" as running text.
        composeRule.onNodeWithContentDescription("60 kg, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("62.5 kg, 8 reps, Personal record").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("65 kg, 6 reps, Felt heavy, Personal record").assertIsDisplayed()
        composeRule.onNodeWithText("60 kg × 8").assertDoesNotExist()
        // Reps only, distance and time: one value or two, in the same columns.
        composeRule.onNodeWithContentDescription("12 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("10 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("5 km, 25:00").assertIsDisplayed()
    }

    @Test
    fun `an exercise in pounds shows its weights in lb and the same columns`() {
        setContent(state(listOf(bench().copy(weightUnits = UnitSystem.IMPERIAL)), unitSystem = UnitSystem.IMPERIAL))

        composeRule.onNodeWithContentDescription("132.28 lb, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("137.79 lb, 8 reps, Personal record").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("143.3 lb, 6 reps, Felt heavy, Personal record").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("60 kg, 8 reps").assertDoesNotExist()
        val first = composeRule.onNodeWithContentDescription("132.28 lb, 8 reps").getUnclippedBoundsInRoot()
        assertEquals(32f, first.height.value, 0.5f)
    }

    @Test
    fun `the sets of a block are 32 dp rows and the comment text is not shown, only its marker`() {
        setContent(state(listOf(bench())))

        val first = composeRule.onNodeWithContentDescription("60 kg, 8 reps").getUnclippedBoundsInRoot()
        val second =
            composeRule
                .onNodeWithContentDescription("62.5 kg, 8 reps, Personal record")
                .getUnclippedBoundsInRoot()
        assertEquals(32f, first.height.value, 0.5f)
        assertEquals(32f, second.height.value, 0.5f)
        // The comment is in the row's description for TalkBack; its text is not drawn on the home screen.
        composeRule.onNodeWithText("Felt heavy").assertDoesNotExist()
    }

    @Test
    fun `the whole block opens the exercise, from the name or from a set`() {
        setContent(state(listOf(bench(), pullUps())))

        composeRule.onNodeWithText("Barbell Bench Press").performClick()
        composeRule.onNodeWithContentDescription("12 reps").performClick()

        assertEquals(listOf(1L, 2L), opened)
        assertTrue(toggled.isEmpty())
    }

    @Test
    fun `a superset shows its name above the first block and a bar on each member, said as well as shown`() {
        val trio = SupersetLabel(id = 7, name = "Push and pull", color = blue, exerciseIds = listOf(1, 2))
        setContent(state(listOf(bench(superset = trio), pullUps(superset = trio), run5k())))

        composeRule.onNodeWithContentDescription("Superset Push and pull, 2 exercises").assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(1)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(2)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(3)).assertDoesNotExist()
        // Not only a colour: the block says "In superset Push and pull" to TalkBack.
        val state =
            composeRule.onNodeWithTag(supersetBarTag(1)).fetchSemanticsNode().config
        assertTrue(state.toString(), state.toString().contains("In superset Push and pull"))
        // The name is above the first block only.
        assertEquals(
            1,
            composeRule
                .onAllNodesWithContentDescription("Superset Push and pull, 2 exercises", true)
                .fetchSemanticsNodes()
                .size,
        )
        val name =
            composeRule
                .onNodeWithContentDescription("Superset Push and pull, 2 exercises")
                .getUnclippedBoundsInRoot()
        val block = composeRule.onNodeWithTag(supersetBarTag(1)).getUnclippedBoundsInRoot()
        assertTrue("the name is above the block", name.bottom <= block.top + Dp(0.5f))
    }

    @Test
    fun `the progress of the exercise is the end of the block's header when sets are marked complete`() {
        setContent(state(listOf(bench(progress = CompletionProgress(2, 3))), showProgress = true))

        composeRule.onNodeWithText("2/3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("2 of 3 sets done").assertExists()
    }

    @Test
    fun `without the progress option there is no count`() {
        setContent(state(listOf(bench(progress = CompletionProgress(2, 3))), showProgress = false))

        composeRule.onNodeWithText("2/3").assertDoesNotExist()
    }

    @Test
    fun `the display options reach the block, the category name and colour can be left out`() {
        setContent(state(listOf(bench(categoryName = null, categoryColor = null))))

        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertDoesNotExist()
    }

    @Test
    fun `the number of sets shown is what the state holds, and the count is of all sets`() {
        val twoOfThree = bench(progress = CompletionProgress(1, 3)).let { it.copy(sets = it.sets.takeLast(2)) }
        setContent(state(listOf(twoOfThree), showProgress = true))

        composeRule.onNodeWithContentDescription("60 kg, 8 reps").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("62.5 kg, 8 reps, Personal record").assertIsDisplayed()
        composeRule.onNodeWithText("1/3").assertIsDisplayed()
    }

    @Test
    fun `the slim line is not there without a workout time and without a comment`() {
        setContent(state(listOf(bench())))

        line().assertDoesNotExist()
    }

    @Test
    fun `the slim line shows the time alone and a tap on it opens the time dialog`() {
        setContent(state(listOf(bench()), time = finishedTime()))

        line().assertIsDisplayed()
        composeRule.onNodeWithText("52 min").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Edit workout comment").assertDoesNotExist()
        composeRule.onNodeWithTag(TIMER_VALUE_TAG).performClick()

        assertEquals(1, timeClicks)
        assertEquals(0, commentClicks)
    }

    @Test
    fun `the slim line shows the comment alone and a tap on it opens the comment dialog`() {
        setContent(state(listOf(bench()), comment = "Good session, slept well"))

        line().assertIsDisplayed()
        composeRule.onNodeWithTag(TIMER_VALUE_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Good session, slept well").performClick()

        assertEquals(1, commentClicks)
        assertEquals(0, timeClicks)
    }

    @Test
    fun `the slim line shows time and comment together on one line, each with its own tap`() {
        setContent(state(listOf(bench()), comment = "Good session, slept well", time = finishedTime()))

        val time = composeRule.onNodeWithTag(TIMER_VALUE_TAG).getUnclippedBoundsInRoot()
        val comment = composeRule.onNodeWithText("Good session, slept well").getUnclippedBoundsInRoot()
        assertTrue("one line: the comment is beside the time", comment.left >= time.right)
        assertEquals(time.top.value, comment.top.value, 12f)
        composeRule.onNodeWithTag(TIMER_VALUE_TAG).performClick()
        composeRule.onNodeWithText("Good session, slept well").performClick()

        assertEquals(1, timeClicks)
        assertEquals(1, commentClicks)
        // The always-visible "Workout time / Not started / Start" row is gone.
        composeRule.onNodeWithText("Not started").assertDoesNotExist()
        composeRule.onNodeWithText("Start").assertDoesNotExist()
    }

    @Test
    fun `an empty day has a short message and the two buttons in the lower half`() {
        setContent(state(previous = today.minusDays(2)))

        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()
        val message = composeRule.onNodeWithText("No workout logged for this day.").getUnclippedBoundsInRoot()
        assertEquals("the message is centred", 180f, (message.left + message.right).value / 2, 1f)
        val root = composeRule.onNodeWithTag(EMPTY_DAY_TAG).getUnclippedBoundsInRoot()
        val middle = root.top + root.height / 2
        for (label in listOf("Start new workout", "Copy previous workout")) {
            val bounds = composeRule.onNodeWithText(label).getUnclippedBoundsInRoot()
            assertTrue("$label is in the lower half", bounds.top >= middle - Dp(0.5f))
            assertTrue("$label is as wide as the screen", bounds.width.value > 300f)
            assertTrue("$label is at least 48 dp high", bounds.height.value >= 47.5f)
        }
        composeRule.onNodeWithText("Start new workout").performClick()
        composeRule.onNodeWithText("Copy previous workout").performClick()

        assertEquals(1, started)
        assertEquals(1, copiedPrevious)
    }

    @Test
    fun `an empty day without an earlier workout offers only to start one`() {
        setContent(state())

        composeRule.onNodeWithText("Start new workout").assertIsDisplayed()
        composeRule.onNodeWithText("Copy previous workout").assertDoesNotExist()
    }

    @Test
    fun `press and hold on a block starts selection mode with it`() {
        setContent(state(listOf(bench(), pullUps())))

        composeRule.onNodeWithText("Barbell Bench Press").performTouchInput { longClick() }

        assertEquals(listOf(1L), held)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `in selection mode a tap selects or deselects a block, which is tinted and says it is selected`() {
        val selected = HomeSelectionUi(exerciseIds = listOf(1))
        setContent(state(listOf(bench(isSelected = true), pullUps()), selection = selected))

        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Barbell Bench Press").assertIsSelected()
        composeRule.onNodeWithText("Pull-up").assertIsNotSelected()
        composeRule.onNodeWithText("Pull-up").performClick()
        composeRule.onNodeWithText("Barbell Bench Press").performClick()

        assertEquals(listOf(2L, 1L), toggled)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `the selected tint covers the whole block, not only its header`() {
        setContent(state(listOf(bench(isSelected = true), pullUps()), selection = HomeSelectionUi(listOf(1))))

        val density = composeRule.density.density

        fun pixel(
            name: String,
            yDp: Float,
        ) = composeRule
            .onNodeWithText(name)
            .captureToImage()
            .toPixelMap()[(6 * density).toInt(), (yDp * density).toInt()]
        // 6 dp from the start edge, in the header (20 dp down) and in the first and second set rows.
        val header = pixel("Barbell Bench Press", 20f)
        assertEquals(header, pixel("Barbell Bench Press", 43f + 16f))
        assertEquals(header, pixel("Barbell Bench Press", 43f + 48f))
        assertTrue("an unselected block is another colour", header != pixel("Pull-up", 43f + 16f))
    }

    private fun threeExercisesOfFourSets(): HomeUiState {
        fun fourSets(id: Long) = (1..4).map { set(id * 10 + it, id, 50.0 + it * 2.5, 8) }
        return state(
            (1L..3L).map { id ->
                HomeExerciseUi(
                    exerciseId = id,
                    name = "Exercise $id",
                    type = ExerciseType.WEIGHT_AND_REPS,
                    categoryName = null,
                    categoryColor = red,
                    sets = fourSets(id),
                )
            },
        )
    }

    /** The bars take 105 dp (top bar 56, date bar 48, rule 1) and the three blocks 3 x 179 dp and 12 dp between them. */
    @Config(qualifiers = "w360dp-h700dp-xxhdpi")
    @Test
    fun `three exercises of four sets fit without scrolling at 360 dp width on a screen 700 dp high`() {
        setContent(threeExercisesOfFourSets())

        val list = composeRule.onNodeWithTag(HOME_LIST_TAG).getUnclippedBoundsInRoot()
        val lastRow = composeRule.onAllNodesWithContentDescription("60 kg, 8 reps")[2]
        lastRow.assertIsDisplayed()
        assertTrue(
            "the last set ends below the list: ${lastRow.getUnclippedBoundsInRoot()}",
            lastRow.getUnclippedBoundsInRoot().bottom <= list.bottom,
        )
    }

    /**
     * On 360 x 640 dp the bars leave 535 dp for the list, and the three blocks need 585 dp (12 above, 3 x 179 and 3 x
     * 12 between and below), 50 dp more: the last set is cut off and the list scrolls. This pins the measured numbers
     * and what does fit: two whole blocks and the header of the third.
     */
    @Test
    fun `on a 360 x 640 dp screen the bars leave 535 dp and two whole blocks and the third one's header are shown`() {
        setContent(threeExercisesOfFourSets())

        val list = composeRule.onNodeWithTag(HOME_LIST_TAG).getUnclippedBoundsInRoot()
        val firstName = composeRule.onNodeWithText("Exercise 1").getUnclippedBoundsInRoot()
        val third = composeRule.onNodeWithText("Exercise 3", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val rows = composeRule.onAllNodesWithContentDescription("60 kg, 8 reps")
        assertEquals(535f, list.height.value, 1f)
        assertEquals(105f, list.top.value, 1f)
        assertEquals(12f, (firstName.top - list.top).value, 1f)
        // The third block starts after 2 x (179 + 12) dp and its header is shown, its last row is not.
        assertTrue(third.bottom <= list.bottom)
        assertTrue(rows[1].getUnclippedBoundsInRoot().bottom <= list.bottom)
    }
}
