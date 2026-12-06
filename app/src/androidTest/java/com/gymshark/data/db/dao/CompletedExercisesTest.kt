package com.gymshark.data.db.dao

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.data.db.DataBase
import com.gymshark.data.db.entity.TrainingExerciseEntity
import com.gymshark.data.db.entity.TrainingSetEntity
import com.gymshark.data.db.entity.TrainingsEntity
import com.gymshark.data.training.mapper.TrainingDraftMapper
import com.gymshark.ui.home.training.drafts.ExerciseDraft
import com.gymshark.ui.home.training.drafts.SetEntry
import com.gymshark.ui.home.training.drafts.TrainingDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompletedExercisesTest {
    private lateinit var db: DataBase
    private lateinit var dao: TrainingsDao
    private val today = 1_800_014_400_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            DataBase::class.java
        ).build()
        dao = db.trainingsDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun savedDraftOnlyMarksExercisesWithPerformedSets() = runBlocking {
        val exercises = listOf(
            ExerciseDraft(exerciseId = 1L, title = "Untouched", baseCategory = "test", sets = listOf(SetEntry())),
            ExerciseDraft(exerciseId = 2L, title = "Partial", baseCategory = "test", sets = listOf(SetEntry(reps = 8), SetEntry())),
            ExerciseDraft(exerciseId = 3L, title = "Weight only", baseCategory = "test", sets = listOf(SetEntry(weight = 20f)))
        )
        dao.insertTrainingWithDetails(
            training(), TrainingDraftMapper().buildDetails(TrainingDraft(exercises = exercises))
        )

        assertEquals(listOf(2), dao.observeCompletedExerciseIdsForDay(today).first())
    }

    @Test
    fun existingRowsWithMissingOrNonPositiveRepsAreNotCompleted() = runBlocking {
        dao.insertTrainingWithDetails(training(), listOf(
            details(1),
            details(2, null, 0, -1),
            details(3, 0, 5)
        ))

        assertEquals(listOf(3), dao.observeCompletedExerciseIdsForDay(today).first())
    }

    @Test
    fun completedExercisesAreUniqueAndLimitedToRequestedDay() = runBlocking {
        dao.insertTrainingWithDetails(training(today - 86_400_000L), listOf(details(1, 10)))
        dao.insertTrainingWithDetails(training(), listOf(details(2, 8, 10)))
        dao.insertTrainingWithDetails(training(), listOf(details(2, 12)))
        dao.insertTrainingWithDetails(training(today + 86_400_000L), listOf(details(3, 10)))

        assertEquals(listOf(2), dao.observeCompletedExerciseIdsForDay(today).first())
    }

    private fun details(exerciseId: Int, vararg reps: Int?) =
        TrainingExerciseEntity(trainingId = 0, exerciseId = exerciseId, orderIndex = 0) to
            reps.map { TrainingSetEntity(trainingExerciseId = 0, reps = it, weight = null) }

    private fun training(time: Long = today) = TrainingsEntity(
        name = "Test", exerciseId = 1, time = time, setsCount = 0,
        startTime = time, finishTime = time, fullDuration = 0, activeDuration = 0,
        minBPM = null, maxBPM = null, avgBPM = null, calories = 0, mood = ""
    )
}
