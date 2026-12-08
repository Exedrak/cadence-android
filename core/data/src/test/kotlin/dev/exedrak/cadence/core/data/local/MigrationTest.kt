package dev.exedrak.cadence.core.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Upgrades a database created from the exported v1 schema and checks that user data survives. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper =
        MigrationTestHelper(
            instrumentation = instrumentation,
            file = instrumentation.targetContext.getDatabasePath(DB_NAME),
            driver = AndroidSQLiteDriver(),
            databaseClass = CadenceDatabase::class,
        )

    @Test
    fun `migrating from 1 to 2 keeps activities and reminders and adds occurrence statuses`() {
        helper.createDatabase(1).use { v1 ->
            v1.execSQL(
                """
                INSERT INTO activities (id, title, rule_type, weekdays_mask, interval_days, start_epoch_day,
                    end_epoch_day, start_second_of_day, duration_seconds)
                VALUES (1, 'Workout', 'daily', 0, NULL, 20429, NULL, 25200, 2700)
                """.trimIndent(),
            )
            v1.execSQL("INSERT INTO activity_reminders (activity_id, offset_seconds) VALUES (1, 600)")
        }

        // Validates the migrated schema against the exported 2.json.
        helper.runMigrationsAndValidate(2).use { v2 ->
            v2.prepare("SELECT title FROM activities WHERE id = 1").use {
                assertThat(it.step()).isTrue()
                assertThat(it.getText(0)).isEqualTo("Workout")
            }
            v2.prepare("SELECT COUNT(*) FROM activity_reminders").use {
                it.step()
                assertThat(it.getLong(0)).isEqualTo(1L)
            }
            v2.execSQL("INSERT INTO occurrence_statuses (activity_id, epoch_day, status) VALUES (1, 20429, 'done')")
        }
    }

    @Test
    fun `migrating from 2 to 3 gives existing activities the default color`() {
        helper.createDatabase(2).use { v2 ->
            v2.execSQL(
                """
                INSERT INTO activities (id, title, rule_type, weekdays_mask, interval_days, start_epoch_day,
                    end_epoch_day, start_second_of_day, duration_seconds)
                VALUES (1, 'Workout', 'daily', 0, NULL, 20429, NULL, 25200, 2700)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(3).use { v3 ->
            v3.prepare("SELECT title, color FROM activities WHERE id = 1").use {
                assertThat(it.step()).isTrue()
                assertThat(it.getText(0)).isEqualTo("Workout")
                assertThat(it.getText(1)).isEqualTo("teal")
            }
        }
    }

    @Test
    fun `migrating from 3 to 4 keeps activities, reminders and statuses and adds projects`() {
        helper.createDatabase(3).use { v3 ->
            v3.execSQL(
                """
                INSERT INTO activities (id, title, rule_type, weekdays_mask, interval_days, start_epoch_day,
                    end_epoch_day, start_second_of_day, duration_seconds, color)
                VALUES (1, 'Workout', 'daily', 0, NULL, 20429, NULL, 25200, 2700, 'blue')
                """.trimIndent(),
            )
            v3.execSQL("INSERT INTO activity_reminders (activity_id, offset_seconds) VALUES (1, 600)")
            v3.execSQL("INSERT INTO occurrence_statuses (activity_id, epoch_day, status) VALUES (1, 20429, 'done')")
        }

        helper.runMigrationsAndValidate(4).use { v4 ->
            v4.prepare("SELECT title, color, project_id FROM activities WHERE id = 1").use {
                assertThat(it.step()).isTrue()
                assertThat(it.getText(0)).isEqualTo("Workout")
                assertThat(it.getText(1)).isEqualTo("blue")
                assertThat(it.isNull(2)).isTrue()
            }
            v4
                .prepare(
                    "SELECT (SELECT COUNT(*) FROM activity_reminders) + (SELECT COUNT(*) FROM occurrence_statuses)",
                ).use {
                    it.step()
                    assertThat(it.getLong(0)).isEqualTo(2L)
                }
            v4.execSQL(
                "INSERT INTO projects (id, name, color, start_epoch_day, end_epoch_day) VALUES (1, 'Launch', 'red', 1, 2)",
            )
        }
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}
