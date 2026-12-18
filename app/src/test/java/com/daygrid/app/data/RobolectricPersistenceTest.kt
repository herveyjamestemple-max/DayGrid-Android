package com.daygrid.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * JVM-level persistence verification via Robolectric: real Room/SQLite,
 * real file-backed database closed and reopened, and a full backup
 * export -> wipe -> import round trip (including failure atomicity).
 *
 * This complements (does not replace) the instrumented tests in
 * androidTest, which still need a device/emulator to execute.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RobolectricPersistenceTest {

    private fun newDb(context: Context, name: String): DayGridDatabase =
        Room.databaseBuilder(context, DayGridDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2)
            .addCallback(DatabaseCallback())
            .build()

    @Test
    fun habitAndCompletion_surviveCloseAndReopen() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "persist-test-${System.nanoTime()}.db"
        val file = context.getDatabasePath(dbName)

        var db = newDb(context, dbName)
        val habitId = db.habitDao().insert(Habit(name = "Read"))
        db.habitCompletionDao().insert(
            HabitCompletion(habitId = habitId, date = 1_700_000_000_000L)
        )
        db.taskDao().insert(Task(title = "Ship it", dueDate = 1_700_100_000_000L))
        db.close()

        // Reopen the same file — Room must see the previously written rows.
        db = newDb(context, dbName)
        val habits = db.habitDao().getActiveHabits().first()
        assertEquals(1, habits.size)
        assertEquals("Read", habits[0].name)
        assertEquals(1, db.habitCompletionDao().getCompletionCount(habitId))
        // Task was inserted incomplete: 1 active, 0 completed after reopen.
        assertEquals(1, db.taskDao().getActiveTaskCountFlow().first())
        assertEquals(0, db.taskDao().getCompletedTaskCountFlow().first())
        db.close()
        file.delete()
    }

    @Test
    fun backupRoundTrip_restoresExactly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2)
            .addCallback(DatabaseCallback())
            .build()
        val repo = BackupRepository(db)

        val habitId = db.habitDao().insert(Habit(name = "Run", categoryId = 1L))
        db.habitCompletionDao().insert(HabitCompletion(habitId = habitId, date = 5000L))
        db.taskDao().insert(Task(title = "Task A"))
        val exported = repo.exportJson()

        // Wipe via an empty-but-valid backup, then restore the original.
        repo.importJson("{}")
        assertEquals(0, db.habitDao().getAllHabits().first().size)

        repo.importJson(exported)
        val habits = db.habitDao().getAllHabits().first()
        assertEquals(1, habits.size)
        assertEquals("Run", habits[0].name)
        assertEquals(1, db.habitCompletionDao().getCompletionCount(habitId))
        assertEquals(1, db.taskDao().getAllTasks().first().size)
        db.close()
    }

    @Test
    fun malformedImport_leavesDatabaseIntact() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2)
            .addCallback(DatabaseCallback())
            .build()
        val repo = BackupRepository(db)
        db.habitDao().insert(Habit(name = "Keep me"))

        try {
            repo.importJson("{definitely not json")
            fail("Expected BackupException")
        } catch (e: BackupException) {
            // expected
        }
        try {
            repo.importJson("{\"version\": 999}")
            fail("Expected BackupException for future version")
        } catch (e: BackupException) {
            // expected
        }

        val habits = db.habitDao().getAllHabits().first()
        assertEquals(1, habits.size)
        assertEquals("Keep me", habits[0].name)
        assertTrue(db.categoryDao().getAllCategories().first().isNotEmpty())
        db.close()
    }

    @Test
    fun importWithOrphanCategory_nulsForeignKey() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2)
            .addCallback(DatabaseCallback())
            .build()
        val repo = BackupRepository(db)

        val json = """
            {"version":1,"exportedAt":1,
             "categories":[],
             "habits":[{"id":7,"name":"Orphan","description":"","categoryId":4242,
               "iconName":"check_circle","colorHex":"#157347","scheduleType":"DAILY",
               "customScheduleDays":"","startDate":1000,"reminderEnabled":false,
               "reminderTime":"09:00","targetCount":1,"isActive":true,"isArchived":false,
               "createdAt":1000,"updatedAt":1000}],
             "completions":[],"tasks":[]}
        """.trimIndent()

        repo.importJson(json)
        val habits = db.habitDao().getAllHabits().first()
        assertEquals(1, habits.size)
        assertEquals(null, habits[0].categoryId)
        // Empty categories in backup -> defaults reseeded by the guard.
        assertTrue(db.categoryDao().getAllCategories().first().isNotEmpty())
        db.close()
    }

    @Test
    fun subtasks_crudAndCascadeDelete() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(DatabaseCallback())
            .build()
        val repo = TaskRepository(db.taskDao(), db.subtaskDao(), db)

        val taskId = db.taskDao().insert(Task(title = "Plan trip"))
        val a = repo.addSubtask(taskId, "Book flights")
        val b = repo.addSubtask(taskId, "Book hotel")
        repo.setSubtaskCompleted(a, true)

        val subs = db.subtaskDao().getSubtasksForTask(taskId).first()
        assertEquals(2, subs.size)
        assertEquals(listOf("Book flights", "Book hotel"), subs.map { it.title })
        assertTrue(subs[0].isCompleted)

        // Deleting parent cascades to subtasks.
        val task = db.taskDao().getTaskById(taskId).first()!!
        db.taskDao().delete(task)
        assertEquals(emptyList<Subtask>(), db.subtaskDao().getSubtasksForTask(taskId).first())
        db.close()
    }

    @Test
    fun recurringCompletion_generatesNextOccurrenceExactlyOnce() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(DatabaseCallback())
            .build()
        val repo = TaskRepository(db.taskDao(), db.subtaskDao(), db)

        val due = com.daygrid.app.util.DateUtils.getStartOfDay(1_700_000_000_000L)
        val taskId = db.taskDao().insert(
            Task(title = "Weekly review", dueDate = due, recurrenceType = Task.RecurrenceType.WEEKLY, recurrenceInterval = 1)
        )
        repo.addSubtask(taskId, "Gather notes")
        val doneSub = repo.addSubtask(taskId, "Already done bit")
        repo.setSubtaskCompleted(doneSub, true)

        val task = db.taskDao().getTaskById(taskId).first()!!
        val next = repo.completeWithRecurrence(task)
        assertTrue("next occurrence generated", next != null)
        assertEquals(due + 7 * 24 * 60 * 60 * 1000L, next!!.dueDate)
        assertEquals(false, next.isCompleted)

        // Subtasks copied, reset to unchecked.
        val nextSubs = db.subtaskDao().getSubtasksForTask(next.id).first()
        assertEquals(2, nextSubs.size)
        assertTrue(nextSubs.none { it.isCompleted })

        // Exactly-once: completing the SAME (now completed) task again is a no-op.
        assertEquals(null, repo.completeWithRecurrence(task))
        assertEquals(2, db.taskDao().getAllTasks().first().size)
        db.close()
    }

    @Test
    fun oneShotCompletion_generatesNothing() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(DatabaseCallback())
            .build()
        val repo = TaskRepository(db.taskDao(), db.subtaskDao(), db)

        val taskId = db.taskDao().insert(Task(title = "One shot", dueDate = 1_700_000_000_000L))
        val task = db.taskDao().getTaskById(taskId).first()!!
        assertEquals(null, repo.completeWithRecurrence(task))
        assertEquals(1, db.taskDao().getAllTasks().first().size)
        db.close()
    }

    @Test
    fun backupRoundTrip_v2_preservesSubtasksAndRecurrence() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(DatabaseCallback())
            .build()
        val repo = TaskRepository(db.taskDao(), db.subtaskDao(), db)
        val backupRepo = BackupRepository(db)

        val taskId = db.taskDao().insert(
            Task(title = "Monthly report", dueDate = 1_700_000_000_000L, recurrenceType = Task.RecurrenceType.MONTHLY, recurrenceInterval = 2)
        )
        repo.addSubtask(taskId, "Draft")
        val exported = backupRepo.exportJson()
        assertTrue(exported.contains("\"subtasks\""))

        backupRepo.importJson("{}")
        assertEquals(0, db.taskDao().getAllTasks().first().size)

        backupRepo.importJson(exported)
        val restored = db.taskDao().getAllTasks().first().single()
        assertEquals(Task.RecurrenceType.MONTHLY, restored.recurrenceType)
        assertEquals(2, restored.recurrenceInterval)
        assertEquals(1, db.subtaskDao().getSubtasksForTask(restored.id).first().size)
        db.close()
    }

    @Test
    fun aiMessages_persistInOrderAndClear() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .addCallback(DatabaseCallback())
            .build()
        val repo = AiRepository(db.aiMessageDao())

        repo.append(AiRole.USER, "hello")
        repo.append(AiRole.ASSISTANT, "hi there")
        val messages = repo.getMessages().first()
        assertEquals(2, messages.size)
        assertEquals(AiRole.USER, messages[0].role)
        assertEquals("hi there", messages[1].content)

        repo.clearHistory()
        assertEquals(emptyList<AiMessage>(), repo.getMessages().first())
        db.close()
    }

    @Test
    fun aiContextWindow_limitsRequestButKeepsFullHistoryStored() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayGridDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .addCallback(DatabaseCallback())
            .build()
        val repo = AiRepository(db.aiMessageDao())

        repeat(20) { index ->
            repo.append(if (index % 2 == 0) AiRole.USER else AiRole.ASSISTANT, "message $index")
        }
        val stored = repo.getMessages().first()
        assertEquals(20, stored.size)

        // The API request is capped to the newest 8 (+ system prompt) and
        // normalized to end with a user turn...
        val request = com.daygrid.app.ui.assistant.buildRequestMessages(stored, null)
        assertTrue(request.size <= 9)
        assertEquals(AiRole.SYSTEM, request.first().role)
        assertEquals(AiRole.USER, request.last().role)
        assertTrue(stored.takeLast(8).map { it.content }.containsAll(request.drop(1).map { it.content }))

        // ...while nothing was deleted from local storage.
        assertEquals(20, repo.getMessages().first().size)
        db.close()
    }
}
