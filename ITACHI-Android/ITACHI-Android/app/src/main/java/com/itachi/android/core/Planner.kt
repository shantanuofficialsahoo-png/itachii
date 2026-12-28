package com.itachi.android.core

import java.util.Calendar

data class TaskOutlook(
    val task: WorkTask,
    val startAt: Long,
    val finishAt: Long,
    val late: Boolean
)

data class DailyPlan(
    val outlooks: List<TaskOutlook>,
    val totalMinutes: Int,
    val lateCount: Int,
    val nextTask: TaskOutlook?
)

object Planner {
    fun makePlan(tasks: List<WorkTask>, now: Long = System.currentTimeMillis()): DailyPlan {
        val active = tasks.filter { it.status == TaskStatus.TODO || it.status == TaskStatus.DOING }
            .sortedWith(
                compareBy<WorkTask>(
                    { if (it.status == TaskStatus.DOING) 0 else 1 },
                    { it.dueAt ?: Long.MAX_VALUE },
                    { -it.weight },
                    { it.created }
                )
            )
        var cursor = now
        val outlooks = active.map { t ->
            val start = cursor
            val finish = cursor + t.estimateMinutes * 60_000L
            val late = t.dueAt != null && finish > t.dueAt
            cursor = finish + 10 * 60_000L // small breathing buffer
            TaskOutlook(t, start, finish, late)
        }
        return DailyPlan(
            outlooks = outlooks,
            totalMinutes = active.sumOf { it.estimateMinutes },
            lateCount = outlooks.count { it.late },
            nextTask = outlooks.firstOrNull()
        )
    }

    fun todayEnd(now: Long = System.currentTimeMillis(), endHour: Int = 21): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, endHour)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis < now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
}
