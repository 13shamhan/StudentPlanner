package ru.university.studentplanner

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.university.studentplanner.model.PlannerSummary

class PlannerSummaryTest {
    @Test
    fun emptyPlannerHasZeroCountsAndProgress() {
        val summary = PlannerSummary()
        assertEquals(0, summary.lessonsToday)
        assertEquals(0, summary.activeTasks)
        assertEquals(0, summary.overdueTasks)
        assertEquals(0f, summary.completionProgress, 0f)
    }

    @Test
    fun activeTasksIncludeOverdueButExcludeCompleted() {
        val summary = PlannerSummary(totalTasks = 5, completedTasks = 2, overdueTasks = 1)
        assertEquals(3, summary.activeTasks)
        assertEquals(0.4f, summary.completionProgress, 0.001f)
    }

    @Test
    fun allCompletedMeansFullProgress() {
        val summary = PlannerSummary(totalTasks = 3, completedTasks = 3)
        assertEquals(0, summary.activeTasks)
        assertEquals(1f, summary.completionProgress, 0f)
    }
}
