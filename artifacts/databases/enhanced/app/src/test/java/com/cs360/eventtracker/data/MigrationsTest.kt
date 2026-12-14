package com.cs360.eventtracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MigrationsTest {

    // unit tests run with the app folder as the working directory
    private fun asset(path: String) = File("src/main/assets/$path")

    @Test fun upgradingFromVersionOneRunsTheOneMigration() {
        assertEquals(listOf("db/migrate_1_to_2.sql"), Migrations.path(1, 2))
    }

    @Test fun nothingToRunWhenAlreadyUpToDate() {
        assertTrue(Migrations.path(Migrations.LATEST_VERSION, Migrations.LATEST_VERSION).isEmpty())
    }

    @Test fun impossibleVersionRangesAreRefusedInsteadOfGuessed() {
        for ((from, to) in listOf(0 to 2, 2 to 1, 1 to Migrations.LATEST_VERSION + 1)) {
            try {
                Migrations.path(from, to)
                throw AssertionError("path($from, $to) should have failed")
            } catch (expected: IllegalArgumentException) {
                // good
            }
        }
    }

    @Test fun everyScriptTheAppCanAskForActuallyExists() {
        assertTrue(asset(Migrations.CREATE_LATEST).isFile)
        for (script in Migrations.path(1, Migrations.LATEST_VERSION)) {
            assertTrue("missing $script", asset(script).isFile)
        }
    }

    @Test fun migrationsNeverDeleteData() {
        val dir = asset("db")
        val migrations = dir.listFiles { f -> f.name.startsWith("migrate_") }!!
        assertTrue(migrations.isNotEmpty())
        for (file in migrations) {
            // look at the statements only, not the comments explaining them
            val sql = SqlScript.split(file.readText()).joinToString(";\n").uppercase()
            assertFalse("${file.name} drops something", sql.contains("DROP "))
            assertFalse("${file.name} deletes rows", sql.contains("DELETE "))
            assertFalse("${file.name} empties a table", sql.contains("TRUNCATE"))
        }
    }

    @Test fun onUpgradeInTheHelperNoLongerDropsTables() {
        val source = File("src/main/java/com/cs360/eventtracker/data/DatabaseHelper.kt").readText()
        assertFalse(source.uppercase().contains("DROP TABLE"))
    }

    // ---- splitting a script into statements --------------------------------

    @Test fun splitDropsCommentsBlankLinesAndEmptyStatements() {
        val script = """
            -- a comment
            CREATE TABLE a (x INTEGER);

            -- another
            CREATE INDEX i ON a(x);
            ;
        """.trimIndent()
        assertEquals(
            listOf("CREATE TABLE a (x INTEGER)", "CREATE INDEX i ON a(x)"),
            SqlScript.split(script)
        )
    }

    @Test fun splitKeepsAStatementThatSpansLines() {
        val parts = SqlScript.split("CREATE TABLE t (\n  a INTEGER,\n  b TEXT\n);")
        assertEquals(1, parts.size)
        assertTrue(parts[0].contains("b TEXT"))
    }

    @Test fun realScriptsSplitIntoTheExpectedStatements() {
        assertEquals(4, SqlScript.split(asset("db/migrate_1_to_2.sql").readText()).size)
        assertEquals(3, SqlScript.split(asset(Migrations.CREATE_LATEST).readText()).size)
    }
}
