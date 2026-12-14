package com.cs360.eventtracker.data

// which SQL scripts to run when the database schema changes. the scripts
// themselves are plain .sql files in app/src/main/assets/db so they can be read
// (and checked against a real SQLite) without running the app.
//
// to change the schema later: raise LATEST_VERSION, add migrate_<old>_to_<new>.sql
// that only ADDS or COPIES data, and update create_latest.sql to match.
// there is deliberately no "drop everything and start over" path
object Migrations {

    const val LATEST_VERSION = 2
    const val CREATE_LATEST = "db/create_latest.sql"

    // the scripts to run, in order, to get from oldVersion to newVersion
    fun path(oldVersion: Int, newVersion: Int): List<String> {
        require(oldVersion >= 1) { "database versions start at 1, got $oldVersion" }
        require(newVersion <= LATEST_VERSION) { "version $newVersion is newer than this app knows ($LATEST_VERSION)" }
        require(oldVersion <= newVersion) { "cannot migrate backwards from $oldVersion to $newVersion" }
        return (oldVersion until newVersion).map { from -> "db/migrate_${from}_to_${from + 1}.sql" }
    }
}

// turns the text of a .sql file into separate statements for execSQL, which
// only runs one at a time. whole-line comments (starting with --) are dropped
object SqlScript {

    fun split(script: String): List<String> =
        script.lines()
            .filterNot { it.trim().startsWith("--") }
            .joinToString("\n")
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
