package com.ayoub.baclimits.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.round

/**
 * 100% offline local SQLite database implementing the exact adaptive curriculum,
 * SM-2 sub-pattern spaced repetition, forgetting curve, chrono timing, and focus lock
 * previously hosted on the server — now driven directly by Python's adaptive.py.
 */
class StudentDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "bac_limits_v1.db"
        private const val DB_VERSION = 5
        private const val MAX_SEGMENT_MS = 1_800_000L
        const val INITIAL_MASTERY = 0.28

        fun utcNowIso(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'+00:00'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date())
        }

        fun parseIsoMillis(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            return try {
                // Normalize fractional seconds and trailing Z for API 24 compatibility
                var clean = raw.trim().replace("Z", "+00:00")
                clean = clean.replace(Regex("\\.\\d+"), "")
                if (clean.endsWith("+00:00")) {
                    clean = clean.removeSuffix("+00:00")
                } else if (clean.matches(Regex(".*[+-]\\d{2}:\\d{2}$"))) {
                    clean = clean.substring(0, clean.length - 6)
                }
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                sdf.parse(clean)?.time
            } catch (_: Exception) {
                null
            }
        }
    }

    data class AdaptiveContext(
        val masteryJson: String,
        val subPatternJson: String,
        val recentHistoryJson: String,
        val totalSolved: Int,
        val solvedByChapterJson: String,
        val excludeSeedsJson: String,
        val avoidExprsJson: String
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE students (
                username TEXT PRIMARY KEY,
                display_name TEXT NOT NULL,
                lang TEXT NOT NULL DEFAULT 'ar',
                total_solved INTEGER NOT NULL DEFAULT 0,
                total_attempts INTEGER NOT NULL DEFAULT 0,
                total_correct INTEGER NOT NULL DEFAULT 0,
                current_streak INTEGER NOT NULL DEFAULT 0,
                best_streak INTEGER NOT NULL DEFAULT 0,
                active_seed TEXT,
                active_chapter TEXT DEFAULT 'limits',
                active_technique TEXT,
                active_sub_pattern TEXT,
                active_difficulty INTEGER DEFAULT 1,
                active_answer_kind TEXT DEFAULT 'constant',
                active_prompt_json TEXT,
                active_latex TEXT,
                active_total_hints INTEGER DEFAULT 0,
                active_hints_count INTEGER DEFAULT 0,
                active_solution_shown INTEGER DEFAULT 0,
                active_wrong_attempts INTEGER NOT NULL DEFAULT 0,
                active_outcome_state INTEGER NOT NULL DEFAULT 0,
                active_mastery_before REAL,
                active_last_grade_json TEXT,
                active_submitted_tools_json TEXT,
                active_timer_state TEXT NOT NULL DEFAULT 'ready',
                active_elapsed_ms INTEGER NOT NULL DEFAULT 0,
                active_resumed_at_ms INTEGER NOT NULL DEFAULT 0,
                active_is_revealed INTEGER NOT NULL DEFAULT 0,
                active_is_completed INTEGER NOT NULL DEFAULT 0,
                active_coach_json TEXT,
                active_fluency_json TEXT,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE mastery (
                username TEXT NOT NULL,
                technique TEXT NOT NULL,
                attempts INTEGER NOT NULL DEFAULT 0,
                correct INTEGER NOT NULL DEFAULT 0,
                mastery REAL NOT NULL DEFAULT $INITIAL_MASTERY,
                avg_time_sec REAL,
                last_practiced_at TEXT,
                PRIMARY KEY (username, technique)
            )
            """.trimIndent()
        )
        createSubPatternTable(db)
        createConfusionTables(db)
        db.execSQL(
            """
            CREATE TABLE history (
                username TEXT NOT NULL,
                seed TEXT NOT NULL,
                chapter TEXT NOT NULL DEFAULT 'limits',
                technique TEXT NOT NULL,
                sub_pattern TEXT NOT NULL DEFAULT '',
                difficulty INTEGER NOT NULL,
                full_limit_latex TEXT NOT NULL,
                is_correct INTEGER,
                solved_once INTEGER NOT NULL DEFAULT 0,
                is_revealed INTEGER NOT NULL DEFAULT 1,
                solution_viewed INTEGER NOT NULL DEFAULT 0,
                wrong_attempts INTEGER NOT NULL DEFAULT 0,
                outcome_state INTEGER NOT NULL DEFAULT 0,
                mastery_before REAL,
                quality_score REAL,
                elapsed_sec REAL NOT NULL DEFAULT 0,
                fluency_code TEXT,
                canonical_order_json TEXT,
                submitted_tools_json TEXT,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (username, seed)
            )
            """.trimIndent()
        )
    }

    private fun createSubPatternTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sub_pattern_mastery (
                username TEXT NOT NULL,
                technique TEXT NOT NULL,
                sub_pattern TEXT NOT NULL,
                attempts INTEGER NOT NULL DEFAULT 0,
                correct INTEGER NOT NULL DEFAULT 0,
                mastery REAL NOT NULL DEFAULT $INITIAL_MASTERY,
                avg_time_sec REAL,
                consecutive_ok INTEGER NOT NULL DEFAULT 0,
                interval_hours REAL NOT NULL DEFAULT 0,
                last_practiced_at TEXT,
                next_review_at TEXT,
                PRIMARY KEY (username, technique, sub_pattern)
            )
            """.trimIndent()
        )
    }

    private fun createConfusionTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tool_confusion (
                username TEXT NOT NULL,
                expected_tool TEXT NOT NULL,
                chosen_tool TEXT NOT NULL,
                hits INTEGER NOT NULL DEFAULT 0,
                last_at TEXT,
                PRIMARY KEY (username, expected_tool, chosen_tool)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS order_confusion (
                username TEXT NOT NULL,
                first_tool TEXT NOT NULL,
                second_tool TEXT NOT NULL,
                hits INTEGER NOT NULL DEFAULT 0,
                last_at TEXT,
                PRIMARY KEY (username, first_tool, second_tool)
            )
            """.trimIndent()
        )
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
        val c = db.rawQuery("PRAGMA table_info($table)", null)
        var found = false
        while (c.moveToNext()) {
            if (c.getString(1) == column) {
                found = true
                break
            }
        }
        c.close()
        return found
    }

    private fun addColIfMissing(db: SQLiteDatabase, table: String, column: String, ddl: String) {
        if (!hasColumn(db, table, column)) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $ddl")
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            addColIfMissing(db, "students", "best_streak", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_chapter", "TEXT DEFAULT 'limits'")
            addColIfMissing(db, "students", "active_answer_kind", "TEXT DEFAULT 'constant'")
            addColIfMissing(db, "students", "active_prompt_json", "TEXT")
            addColIfMissing(db, "students", "active_timer_state", "TEXT NOT NULL DEFAULT 'ready'")
            addColIfMissing(db, "students", "active_elapsed_ms", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_resumed_at_ms", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_is_revealed", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_is_completed", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_coach_json", "TEXT")
            addColIfMissing(db, "students", "active_fluency_json", "TEXT")
            addColIfMissing(db, "mastery", "avg_time_sec", "REAL")
            addColIfMissing(db, "mastery", "last_practiced_at", "TEXT")
            addColIfMissing(db, "history", "chapter", "TEXT NOT NULL DEFAULT 'limits'")
            addColIfMissing(db, "history", "is_revealed", "INTEGER NOT NULL DEFAULT 1")
            addColIfMissing(db, "history", "solution_viewed", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "history", "elapsed_sec", "REAL NOT NULL DEFAULT 0")
            addColIfMissing(db, "history", "fluency_code", "TEXT")
        }
        if (oldVersion < 4) {
            addColIfMissing(db, "students", "active_sub_pattern", "TEXT")
            addColIfMissing(db, "students", "active_wrong_attempts", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_outcome_state", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "students", "active_mastery_before", "REAL")
            addColIfMissing(db, "students", "active_submitted_tools_json", "TEXT")

            addColIfMissing(db, "mastery", "mastery", "REAL NOT NULL DEFAULT $INITIAL_MASTERY")
            // Backfill realistic mastery from legacy attempts/correct when upgrading
            db.execSQL(
                """
                UPDATE mastery
                SET mastery = CASE
                    WHEN attempts <= 0 THEN $INITIAL_MASTERY
                    ELSE MIN(0.95, MAX(0.14, CAST(correct AS REAL) / CAST(attempts AS REAL)))
                END
                """.trimIndent()
            )

            addColIfMissing(db, "history", "sub_pattern", "TEXT NOT NULL DEFAULT ''")
            addColIfMissing(db, "history", "wrong_attempts", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "history", "outcome_state", "INTEGER NOT NULL DEFAULT 0")
            addColIfMissing(db, "history", "mastery_before", "REAL")
            addColIfMissing(db, "history", "quality_score", "REAL")
            addColIfMissing(db, "history", "canonical_order_json", "TEXT")
            addColIfMissing(db, "history", "submitted_tools_json", "TEXT")
            createSubPatternTable(db)

            // Unlock any legacy incomplete exercise written by the old answer-typing mode
            db.execSQL("UPDATE students SET active_is_completed = 1, active_seed = NULL WHERE active_seed IS NOT NULL")
        }
        if (oldVersion < 5) {
            createConfusionTables(db)
        }
    }

    @Synchronized
    fun ensureStudent(rawName: String, lang: String = "ar"): String {
        val display = rawName.trim().ifEmpty { "Ayoub" }
        val key = display.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val c = db.rawQuery("SELECT username FROM students WHERE username = ?", arrayOf(key))
        val exists = c.moveToFirst()
        c.close()

        if (!exists) {
            val cv = ContentValues().apply {
                put("username", key)
                put("display_name", display)
                put("lang", if (lang == "fr") "fr" else "ar")
                put("updated_at", now)
            }
            db.insert("students", null, cv)
        } else {
            val cv = ContentValues().apply {
                put("display_name", display)
                put("updated_at", now)
            }
            db.update("students", cv, "username = ?", arrayOf(key))
        }
        ensureAllTechniqueRows(db, key)
        return key
    }

    private fun ensureAllTechniqueRows(db: SQLiteDatabase, key: String) {
        for (tech in CurriculumCatalog.CORE_TECHNIQUES) {
            db.execSQL(
                "INSERT OR IGNORE INTO mastery (username, technique, attempts, correct, mastery) VALUES (?, ?, 0, 0, ?)",
                arrayOf(key, tech, INITIAL_MASTERY)
            )
        }
    }

    @Synchronized
    fun getLastActiveStudent(): Pair<String, String>? {
        val c = readableDatabase.rawQuery(
            "SELECT display_name, lang FROM students ORDER BY updated_at DESC LIMIT 1",
            null
        )
        val res = if (c.moveToFirst()) {
            val name = c.getString(0)?.trim().orEmpty()
            val lang = if (c.getString(1) == "fr") "fr" else "ar"
            if (name.isNotEmpty()) name to lang else null
        } else null
        c.close()
        return res
    }

    @Synchronized
    fun updateLang(usernameKey: String, lang: String) {
        val cleanLang = if (lang == "fr") "fr" else "ar"
        val cv = ContentValues().apply {
            put("lang", cleanLang)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update("students", cv, "username = ?", arrayOf(usernameKey.lowercase(Locale.US)))
    }

    @Synchronized
    fun resetStudentProgress(usernameKey: String) {
        val key = usernameKey.lowercase(Locale.US)
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.delete("history", "username = ?", arrayOf(key))
            db.delete("sub_pattern_mastery", "username = ?", arrayOf(key))
            db.delete("tool_confusion", "username = ?", arrayOf(key))
            db.delete("order_confusion", "username = ?", arrayOf(key))
            db.delete("mastery", "username = ?", arrayOf(key))
            val cv = ContentValues().apply {
                put("total_solved", 0)
                put("total_attempts", 0)
                put("total_correct", 0)
                put("current_streak", 0)
                put("best_streak", 0)
                putNull("active_seed")
                putNull("active_sub_pattern")
                putNull("active_last_grade_json")
                putNull("active_submitted_tools_json")
                putNull("active_coach_json")
                putNull("active_fluency_json")
                putNull("active_mastery_before")
                put("active_hints_count", 0)
                put("active_solution_shown", 0)
                put("active_wrong_attempts", 0)
                put("active_outcome_state", 0)
                put("active_timer_state", "ready")
                put("active_elapsed_ms", 0L)
                put("active_resumed_at_ms", 0L)
                put("active_is_revealed", 0)
                put("active_is_completed", 1)
                put("updated_at", now)
            }
            db.update("students", cv, "username = ?", arrayOf(key))
            ensureAllTechniqueRows(db, key)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun getActiveIncompleteSeed(usernameKey: String): String? {
        val key = usernameKey.lowercase(Locale.US)
        val c = readableDatabase.rawQuery(
            "SELECT active_seed, active_is_completed, active_solution_shown FROM students WHERE username = ?",
            arrayOf(key)
        )
        var res: String? = null
        if (c.moveToFirst()) {
            val seed = c.getString(0)
            val completed = c.getInt(1) == 1 || c.getInt(2) == 1
            if (!seed.isNullOrBlank() && !completed) {
                res = seed
            }
        }
        c.close()
        return res
    }

    @Synchronized
    fun isActiveRevealed(usernameKey: String, seed: String): Boolean {
        val key = usernameKey.lowercase(Locale.US)
        val c = readableDatabase.rawQuery(
            "SELECT active_seed, active_is_revealed, active_is_completed FROM students WHERE username = ?",
            arrayOf(key)
        )
        var revealed = true
        if (c.moveToFirst() && c.getString(0) == seed) {
            revealed = c.getInt(1) == 1 || c.getInt(2) == 1
        }
        c.close()
        return revealed
    }

    @Synchronized
    fun getAdaptiveContext(usernameKey: String): AdaptiveContext {
        val key = usernameKey.lowercase(Locale.US)
        val db = readableDatabase

        val masteryObj = JSONObject()
        val mc = db.rawQuery(
            "SELECT technique, attempts, correct, mastery, avg_time_sec, last_practiced_at FROM mastery WHERE username = ?",
            arrayOf(key)
        )
        while (mc.moveToNext()) {
            val tech = mc.getString(0)
            val row = JSONObject()
                .put("technique", tech)
                .put("attempts", mc.getInt(1))
                .put("correct", mc.getInt(2))
                .put("mastery", mc.getDouble(3))
                .put("avg_time_sec", if (mc.isNull(4)) JSONObject.NULL else mc.getDouble(4))
                .put("last_practiced_at", normalizeStoredTimestamp(mc.getString(5)))
            masteryObj.put(tech, row)
        }
        mc.close()

        val spArr = JSONArray()
        val spc = db.rawQuery(
            """
            SELECT technique, sub_pattern, attempts, correct, mastery, avg_time_sec,
                   consecutive_ok, interval_hours, last_practiced_at, next_review_at
            FROM sub_pattern_mastery WHERE username = ?
            """.trimIndent(),
            arrayOf(key)
        )
        while (spc.moveToNext()) {
            spArr.put(
                JSONObject()
                    .put("technique", spc.getString(0))
                    .put("sub_pattern", spc.getString(1))
                    .put("attempts", spc.getInt(2))
                    .put("correct", spc.getInt(3))
                    .put("mastery", spc.getDouble(4))
                    .put("avg_time_sec", if (spc.isNull(5)) JSONObject.NULL else spc.getDouble(5))
                    .put("consecutive_ok", spc.getInt(6))
                    .put("interval_hours", spc.getDouble(7))
                    .put("last_practiced_at", spc.getString(8) ?: JSONObject.NULL)
                    .put("next_review_at", spc.getString(9) ?: JSONObject.NULL)
            )
        }
        spc.close()

        val histArr = JSONArray()
        val avoidExprs = JSONArray()
        val hc = db.rawQuery(
            """
            SELECT seed, chapter, technique, sub_pattern, difficulty, full_limit_latex,
                   is_correct, solution_viewed, elapsed_sec, quality_score
            FROM history WHERE username = ?
            ORDER BY updated_at DESC LIMIT 30
            """.trimIndent(),
            arrayOf(key)
        )
        while (hc.moveToNext()) {
            val latex = hc.getString(5) ?: ""
            if (latex.isNotBlank()) avoidExprs.put(latex)
            histArr.put(
                JSONObject()
                    .put("seed", hc.getString(0))
                    .put("chapter", hc.getString(1) ?: "limits")
                    .put("technique", hc.getString(2))
                    .put("sub_pattern", hc.getString(3) ?: "")
                    .put("difficulty", hc.getInt(4))
                    .put("full_limit_latex", latex)
                    .put("is_correct", if (hc.isNull(6)) JSONObject.NULL else (hc.getInt(6) == 1))
                    .put("solution_viewed", hc.getInt(7) == 1)
                    .put("elapsed_sec", hc.getDouble(8))
                    .put("quality_score", if (hc.isNull(9)) JSONObject.NULL else hc.getDouble(9))
            )
        }
        hc.close()

        val excludeArr = JSONArray()
        val ec = db.rawQuery(
            "SELECT seed FROM history WHERE username = ? ORDER BY updated_at DESC LIMIT 500",
            arrayOf(key)
        )
        while (ec.moveToNext()) {
            excludeArr.put(ec.getString(0))
        }
        ec.close()

        val solvedByChap = JSONObject().put("limits", 0).put("sequences", 0)
        var totalSolved = 0
        val cc = db.rawQuery(
            "SELECT chapter, COUNT(CASE WHEN is_correct = 1 THEN 1 END) FROM history WHERE username = ? GROUP BY chapter",
            arrayOf(key)
        )
        while (cc.moveToNext()) {
            val ch = cc.getString(0) ?: "limits"
            val cnt = cc.getInt(1)
            solvedByChap.put(ch, cnt)
            totalSolved += cnt
        }
        cc.close()

        return AdaptiveContext(
            masteryJson = masteryObj.toString(),
            subPatternJson = spArr.toString(),
            recentHistoryJson = histArr.toString(),
            totalSolved = totalSolved,
            solvedByChapterJson = solvedByChap.toString(),
            excludeSeedsJson = excludeArr.toString(),
            avoidExprsJson = avoidExprs.toString()
        )
    }

    private fun normalizeStoredTimestamp(raw: String?): Any {
        if (raw.isNullOrBlank()) return JSONObject.NULL
        val asLong = raw.toLongOrNull()
        if (asLong != null) {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'+00:00'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(asLong))
        }
        return raw
    }

    @Synchronized
    fun setActiveExercise(
        usernameKey: String,
        ex: ExerciseData,
        revealImmediately: Boolean
    ) {
        val key = usernameKey.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val promptJson = ex.prompt?.let {
            JSONObject().put("ar", it.ar).put("fr", it.fr).toString()
        }
        val coachJson = ex.coach?.let {
            JSONObject()
                .put("mode", it.mode)
                .put("reason", JSONObject().put("ar", it.reason.ar).put("fr", it.reason.fr))
                .toString()
        }
        val canonJson = ex.strategy?.canonicalOrder?.let { JSONArray(it).toString() }

        val initTimerState = if (revealImmediately) "running" else "ready"
        val cv = ContentValues().apply {
            put("active_seed", ex.seed)
            put("active_chapter", ex.chapter)
            put("active_technique", ex.technique)
            put("active_sub_pattern", ex.subPattern)
            put("active_difficulty", ex.difficulty)
            put("active_answer_kind", ex.answerKind)
            if (promptJson != null) put("active_prompt_json", promptJson) else putNull("active_prompt_json")
            put("active_latex", ex.fullLimitLatex)
            put("active_total_hints", ex.totalHints)
            put("active_hints_count", 0)
            put("active_solution_shown", 0)
            put("active_wrong_attempts", 0)
            put("active_outcome_state", 0)
            putNull("active_mastery_before")
            putNull("active_last_grade_json")
            putNull("active_submitted_tools_json")
            put("active_timer_state", initTimerState)
            put("active_elapsed_ms", 0L)
            put("active_resumed_at_ms", if (revealImmediately) now else 0L)
            put("active_is_revealed", if (revealImmediately) 1 else 0)
            put("active_is_completed", 0)
            if (coachJson != null) put("active_coach_json", coachJson) else putNull("active_coach_json")
            putNull("active_fluency_json")
            put("updated_at", now)
        }
        db.update("students", cv, "username = ?", arrayOf(key))

        val hc = db.rawQuery(
            "SELECT seed FROM history WHERE username = ? AND seed = ?",
            arrayOf(key, ex.seed)
        )
        val exists = hc.moveToFirst()
        hc.close()

        if (exists) {
            val hcv = ContentValues().apply {
                put("updated_at", now)
                if (revealImmediately) put("is_revealed", 1)
                if (ex.subPattern.isNotBlank()) put("sub_pattern", ex.subPattern)
                if (canonJson != null) put("canonical_order_json", canonJson)
            }
            db.update("history", hcv, "username = ? AND seed = ?", arrayOf(key, ex.seed))
        } else {
            val hcv = ContentValues().apply {
                put("username", key)
                put("seed", ex.seed)
                put("chapter", ex.chapter)
                put("technique", ex.technique)
                put("sub_pattern", ex.subPattern)
                put("difficulty", ex.difficulty)
                put("full_limit_latex", ex.fullLimitLatex)
                putNull("is_correct")
                put("solved_once", 0)
                put("is_revealed", if (revealImmediately) 1 else 0)
                put("solution_viewed", 0)
                put("wrong_attempts", 0)
                put("outcome_state", 0)
                put("elapsed_sec", 0.0)
                if (canonJson != null) put("canonical_order_json", canonJson)
                put("updated_at", now)
            }
            db.insert("history", null, hcv)
        }
    }

    @Synchronized
    fun startOrResumeTimer(usernameKey: String, seed: String, baseEx: ExerciseData): ExerciseData {
        val key = usernameKey.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val c = db.rawQuery(
            "SELECT active_seed, active_timer_state, active_elapsed_ms, active_is_completed FROM students WHERE username = ?",
            arrayOf(key)
        )
        var elapsedMs = 0L
        var isCompleted = baseEx.isCompleted
        if (c.moveToFirst() && c.getString(0) == seed) {
            val prevState = c.getString(1) ?: "ready"
            elapsedMs = c.getLong(2)
            isCompleted = c.getInt(3) == 1
            if (!isCompleted && prevState != "running") {
                val cv = ContentValues().apply {
                    put("active_is_revealed", 1)
                    put("active_timer_state", "running")
                    put("active_resumed_at_ms", now)
                    put("updated_at", now)
                }
                db.update("students", cv, "username = ?", arrayOf(key))
                val hcv = ContentValues().apply {
                    put("is_revealed", 1)
                    put("updated_at", now)
                }
                db.update("history", hcv, "username = ? AND seed = ?", arrayOf(key, seed))
            }
        }
        c.close()

        val sec = round((elapsedMs / 1000.0) * 100.0) / 100.0
        return baseEx.copy(
            isRevealed = true,
            isCompleted = isCompleted,
            timer = TimerState(
                state = if (isCompleted) "completed" else "running",
                elapsedSec = sec,
                liveElapsedSec = sec,
                targetFastSec = baseEx.targetFastSec,
                targetNormalSec = baseEx.targetNormalSec
            )
        )
    }

    @Synchronized
    fun pauseTimer(usernameKey: String, seed: String): PauseResult {
        val key = usernameKey.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val c = db.rawQuery(
            "SELECT active_seed, active_timer_state, active_elapsed_ms, active_resumed_at_ms, active_is_completed, active_difficulty FROM students WHERE username = ?",
            arrayOf(key)
        )
        var elapsedMs = 0L
        var timerState = "paused"
        var isCompleted = false
        var diff = 1
        if (c.moveToFirst() && c.getString(0) == seed) {
            val prevState = c.getString(1) ?: "ready"
            elapsedMs = c.getLong(2)
            val resumedAt = c.getLong(3)
            isCompleted = c.getInt(4) == 1
            diff = c.getInt(5).coerceIn(1, 3)
            if (!isCompleted && prevState == "running" && resumedAt > 0L) {
                elapsedMs += (now - resumedAt).coerceIn(0L, MAX_SEGMENT_MS)
            }
            timerState = if (isCompleted) "completed" else "paused"
            val cv = ContentValues().apply {
                put("active_timer_state", timerState)
                put("active_elapsed_ms", elapsedMs)
                put("active_resumed_at_ms", 0L)
                put("active_is_revealed", 1)
                put("updated_at", now)
            }
            db.update("students", cv, "username = ?", arrayOf(key))
            val hcv = ContentValues().apply {
                put("elapsed_sec", round((elapsedMs / 1000.0) * 10.0) / 10.0)
                put("is_revealed", 1)
            }
            db.update("history", hcv, "username = ? AND seed = ?", arrayOf(key, seed))
        }
        c.close()

        val (fast, normal) = benchmarksFor(diff)
        val sec = round((elapsedMs / 1000.0) * 100.0) / 100.0
        return PauseResult(
            seed = seed,
            timer = TimerState(
                state = timerState,
                elapsedSec = sec,
                liveElapsedSec = sec,
                targetFastSec = fast,
                targetNormalSec = normal
            ),
            isRevealed = true,
            isCompleted = isCompleted
        )
    }

    @Synchronized
    fun recordHintShown(usernameKey: String, seed: String, hintIndex: Int) {
        val key = usernameKey.lowercase(Locale.US)
        val db = writableDatabase
        val c = db.rawQuery(
            "SELECT active_seed, active_hints_count FROM students WHERE username = ?",
            arrayOf(key)
        )
        if (c.moveToFirst() && c.getString(0) == seed) {
            val nextCount = maxOf(c.getInt(1), hintIndex + 1)
            val cv = ContentValues().apply {
                put("active_hints_count", nextCount)
                put("updated_at", System.currentTimeMillis())
            }
            db.update("students", cv, "username = ?", arrayOf(key))
        }
        c.close()
    }

    @Synchronized
    fun recordChainMistake(
        usernameKey: String,
        seed: String,
        expectedTool: String? = null,
        chosenTool: String? = null
    ) {
        val key = usernameKey.lowercase(Locale.US)
        val nowMs = System.currentTimeMillis()
        val nowIso = utcNowIso()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val sc = db.rawQuery(
                "SELECT active_seed, active_wrong_attempts, active_outcome_state, active_is_completed FROM students WHERE username = ?",
                arrayOf(key)
            )
            if (sc.moveToFirst() && sc.getString(0) == seed && sc.getInt(3) == 0) {
                val nextWrong = sc.getInt(1) + 1
                val curState = sc.getInt(2)
                db.update(
                    "students",
                    ContentValues().apply {
                        put("active_wrong_attempts", nextWrong)
                        if (curState == 0) put("active_outcome_state", 1)
                        put("updated_at", nowMs)
                    },
                    "username = ?",
                    arrayOf(key)
                )
                db.execSQL(
                    "UPDATE history SET wrong_attempts = wrong_attempts + 1, updated_at = ? WHERE username = ? AND seed = ? AND solved_once = 0",
                    arrayOf(nowMs, key, seed)
                )
                if (!expectedTool.isNullOrBlank() && !chosenTool.isNullOrBlank() && expectedTool != chosenTool) {
                    db.execSQL(
                        "INSERT OR IGNORE INTO tool_confusion (username, expected_tool, chosen_tool, hits, last_at) VALUES (?, ?, ?, 0, ?)",
                        arrayOf(key, expectedTool, chosenTool, nowIso)
                    )
                    db.execSQL(
                        "UPDATE tool_confusion SET hits = hits + 1, last_at = ? WHERE username = ? AND expected_tool = ? AND chosen_tool = ?",
                        arrayOf(nowIso, key, expectedTool, chosenTool)
                    )
                }
            }
            sc.close()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun updateSubPatternMastery(
        db: SQLiteDatabase,
        engine: OfflineLimitsEngine,
        username: String,
        technique: String,
        subPattern: String,
        difficulty: Int,
        isCorrect: Boolean,
        solutionViewed: Boolean,
        hintsUsed: Int,
        wrongAttemptsBefore: Int,
        solveTimeSec: Double,
        currentStreak: Int,
        countAttempt: Boolean,
        countCorrect: Boolean,
        nowIso: String
    ) {
        if (subPattern.isBlank()) return
        db.execSQL(
            "INSERT OR IGNORE INTO sub_pattern_mastery (username, technique, sub_pattern, mastery) VALUES (?, ?, ?, ?)",
            arrayOf(username, technique, subPattern, INITIAL_MASTERY)
        )
        val spc = db.rawQuery(
            "SELECT attempts, correct, mastery, avg_time_sec, consecutive_ok FROM sub_pattern_mastery WHERE username = ? AND technique = ? AND sub_pattern = ?",
            arrayOf(username, technique, subPattern)
        )
        var spAtt = 0
        var spCor = 0
        var spMastery = INITIAL_MASTERY
        var oldAvg: Double? = null
        var prevConsec = 0
        if (spc.moveToFirst()) {
            spAtt = spc.getInt(0)
            spCor = spc.getInt(1)
            spMastery = spc.getDouble(2)
            oldAvg = if (spc.isNull(3)) null else spc.getDouble(3)
            prevConsec = spc.getInt(4)
        }
        spc.close()

        val spEv = engine.evaluateOutcome(
            baseMastery = spMastery,
            attemptsInTech = spAtt,
            difficulty = difficulty,
            isCorrect = isCorrect,
            solutionViewed = solutionViewed,
            hintsUsed = hintsUsed,
            wrongAttemptsBefore = wrongAttemptsBefore,
            solveTimeSec = solveTimeSec,
            currentStreak = currentStreak,
            prevConsecutiveOk = prevConsec
        )

        val newAvg = if (solveTimeSec > 0.0 && isCorrect && !solutionViewed) {
            if (oldAvg == null) round(solveTimeSec * 100.0) / 100.0
            else round((0.7 * oldAvg + 0.3 * solveTimeSec) * 100.0) / 100.0
        } else oldAvg

        val cv = ContentValues().apply {
            put("attempts", spAtt + if (countAttempt) 1 else 0)
            put("correct", spCor + if (countCorrect) 1 else 0)
            put("mastery", spEv.newMastery)
            if (newAvg != null) put("avg_time_sec", newAvg) else putNull("avg_time_sec")
            put("consecutive_ok", spEv.consecutiveOk)
            put("interval_hours", spEv.intervalHours)
            put("last_practiced_at", nowIso)
            put("next_review_at", spEv.nextReviewAt)
        }
        db.update(
            "sub_pattern_mastery",
            cv,
            "username = ? AND technique = ? AND sub_pattern = ?",
            arrayOf(username, technique, subPattern)
        )
    }

    @Synchronized
    fun recordSolutionRevealed(
        usernameKey: String,
        seed: String,
        ex: ExerciseData,
        engine: OfflineLimitsEngine
    ): Triple<FluencyRating, TimerState, StudentStats> {
        val key = usernameKey.lowercase(Locale.US)
        val nowMs = System.currentTimeMillis()
        val nowIso = utcNowIso()
        val db = writableDatabase

        var fluency = engine.classifyFluency(ex.difficulty, false, true, 0, 0, 0.0)
        var elapsedMs = 0L

        db.beginTransaction()
        try {
            val sc = db.rawQuery(
                """
                SELECT active_seed, active_timer_state, active_elapsed_ms, active_resumed_at_ms,
                       active_is_completed, active_outcome_state, active_hints_count,
                       active_wrong_attempts, active_mastery_before, total_attempts
                FROM students WHERE username = ?
                """.trimIndent(),
                arrayOf(key)
            )
            var matchedActive = false
            var alreadyCompleted = false
            var outcomeState = 0
            var hintsUsed = 0
            var wrongBefore = 0
            var masteryBefore: Double? = null
            var totalAttempts = 0
            if (sc.moveToFirst()) {
                matchedActive = sc.getString(0) == seed
                if (matchedActive) {
                    val tState = sc.getString(1) ?: "ready"
                    elapsedMs = sc.getLong(2)
                    val resumedAt = sc.getLong(3)
                    alreadyCompleted = sc.getInt(4) == 1
                    outcomeState = sc.getInt(5)
                    hintsUsed = sc.getInt(6)
                    wrongBefore = sc.getInt(7)
                    masteryBefore = if (sc.isNull(8)) null else sc.getDouble(8)
                    if (tState == "running" && resumedAt > 0L) {
                        elapsedMs += (nowMs - resumedAt).coerceIn(0L, MAX_SEGMENT_MS)
                    }
                }
                totalAttempts = sc.getInt(9)
            }
            sc.close()

            val elapsedSec = round((elapsedMs / 1000.0) * 10.0) / 10.0
            val hc = db.rawQuery(
                "SELECT solved_once, outcome_state FROM history WHERE username = ? AND seed = ?",
                arrayOf(key, seed)
            )
            val alreadySolved = hc.moveToFirst() && hc.getInt(0) == 1
            val histOutcome = if (hc.moveToFirst()) hc.getInt(1) else 0
            hc.close()
            if (!matchedActive) outcomeState = histOutcome

            if (alreadySolved) {
                // Viewing solution after already solving has ZERO penalty!
                val hcv = ContentValues().apply { put("solution_viewed", 1) }
                db.update("history", hcv, "username = ? AND seed = ?", arrayOf(key, seed))
            } else if (outcomeState < 2) {
                val mc = db.rawQuery(
                    "SELECT attempts, correct, mastery FROM mastery WHERE username = ? AND technique = ?",
                    arrayOf(key, ex.technique)
                )
                var mAtt = 0
                var mCor = 0
                var curMastery = INITIAL_MASTERY
                if (mc.moveToFirst()) {
                    mAtt = mc.getInt(0)
                    mCor = mc.getInt(1)
                    curMastery = mc.getDouble(2)
                }
                mc.close()

                val baseM = masteryBefore ?: curMastery
                val firstCounting = outcomeState == 0

                val ev = engine.evaluateOutcome(
                    baseMastery = baseM,
                    attemptsInTech = mAtt,
                    difficulty = ex.difficulty,
                    isCorrect = false,
                    solutionViewed = true,
                    hintsUsed = hintsUsed,
                    wrongAttemptsBefore = wrongBefore,
                    solveTimeSec = elapsedSec,
                    currentStreak = 0
                )
                fluency = ev.fluency

                val mcv = ContentValues().apply {
                    put("attempts", mAtt + if (firstCounting) 1 else 0)
                    put("correct", mCor)
                    put("mastery", ev.newMastery)
                    put("last_practiced_at", nowIso)
                }
                db.update("mastery", mcv, "username = ? AND technique = ?", arrayOf(key, ex.technique))

                updateSubPatternMastery(
                    db = db,
                    engine = engine,
                    username = key,
                    technique = ex.technique,
                    subPattern = ex.subPattern,
                    difficulty = ex.difficulty,
                    isCorrect = false,
                    solutionViewed = true,
                    hintsUsed = hintsUsed,
                    wrongAttemptsBefore = wrongBefore,
                    solveTimeSec = elapsedSec,
                    currentStreak = 0,
                    countAttempt = firstCounting,
                    countCorrect = false,
                    nowIso = nowIso
                )

                val fluJson = JSONObject()
                    .put("code", fluency.code)
                    .put("label", JSONObject().put("ar", fluency.label.ar).put("fr", fluency.label.fr))
                    .toString()

                val hcv = ContentValues().apply {
                    put("solution_viewed", 1)
                    put("is_correct", 0)
                    put("is_revealed", 1)
                    put("outcome_state", 2)
                    put("mastery_before", baseM)
                    put("quality_score", ev.quality)
                    put("elapsed_sec", elapsedSec)
                    put("fluency_code", fluency.code)
                    put("updated_at", nowMs)
                }
                db.update("history", hcv, "username = ? AND seed = ?", arrayOf(key, seed))

                if (matchedActive) {
                    val stCv = ContentValues().apply {
                        if (firstCounting) put("total_attempts", totalAttempts + 1)
                        put("active_solution_shown", 1)
                        put("active_is_revealed", 1)
                        put("active_is_completed", 1)
                        put("active_outcome_state", 2)
                        put("active_timer_state", "completed")
                        put("active_elapsed_ms", elapsedMs)
                        put("active_resumed_at_ms", 0L)
                        put("active_fluency_json", fluJson)
                        if (!alreadyCompleted) put("current_streak", 0)
                        putNull("active_seed")
                        put("updated_at", nowMs)
                    }
                    db.update("students", stCv, "username = ?", arrayOf(key))
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        val timer = TimerState(
            state = "completed",
            elapsedSec = round((elapsedMs / 1000.0) * 100.0) / 100.0,
            liveElapsedSec = round((elapsedMs / 1000.0) * 100.0) / 100.0,
            targetFastSec = ex.targetFastSec,
            targetNormalSec = ex.targetNormalSec
        )
        return Triple(fluency, timer, getStats(key, engine))
    }

    @Synchronized
    fun recordStrategySubmission(
        usernameKey: String,
        ex: ExerciseData,
        submittedTools: List<String>,
        grade: StrategyGradeResult,
        solveTimeSecOverride: Double?,
        engine: OfflineLimitsEngine
    ): Triple<FluencyRating, TimerState, StudentStats> {
        val key = usernameKey.lowercase(Locale.US)
        val nowMs = System.currentTimeMillis()
        val nowIso = utcNowIso()
        val db = writableDatabase

        var elapsedMs = 0L
        var fluency: FluencyRating
        var nextTimerState = if (grade.isCorrect) "completed" else "running"

        db.beginTransaction()
        try {
            val sc = db.rawQuery(
                """
                SELECT total_solved, total_attempts, total_correct, current_streak, best_streak,
                       active_timer_state, active_elapsed_ms, active_resumed_at_ms, active_hints_count,
                       active_wrong_attempts, active_outcome_state, active_mastery_before, active_seed
                FROM students WHERE username = ?
                """.trimIndent(),
                arrayOf(key)
            )
            var totalSolved = 0
            var totalAttempts = 0
            var totalCorrect = 0
            var curStreak = 0
            var bestStreak = 0
            var hintsUsed = 0
            var wrongBefore = 0
            var outcomeState = 0
            var masteryBefore: Double? = null
            var matchedActive = false

            if (sc.moveToFirst()) {
                totalSolved = sc.getInt(0)
                totalAttempts = sc.getInt(1)
                totalCorrect = sc.getInt(2)
                curStreak = sc.getInt(3)
                bestStreak = sc.getInt(4)
                matchedActive = sc.getString(12) == ex.seed
                if (matchedActive) {
                    val tState = sc.getString(5) ?: "ready"
                    elapsedMs = sc.getLong(6)
                    val resumedAt = sc.getLong(7)
                    hintsUsed = sc.getInt(8)
                    wrongBefore = sc.getInt(9)
                    outcomeState = sc.getInt(10)
                    masteryBefore = if (sc.isNull(11)) null else sc.getDouble(11)
                    if (tState == "running" && resumedAt > 0L) {
                        elapsedMs += (nowMs - resumedAt).coerceIn(0L, MAX_SEGMENT_MS)
                    }
                }
            }
            sc.close()

            if (elapsedMs <= 0L && solveTimeSecOverride != null && solveTimeSecOverride > 0.0) {
                elapsedMs = (solveTimeSecOverride * 1000.0).toLong().coerceAtMost(MAX_SEGMENT_MS)
            }
            val elapsedSec = round((elapsedMs / 1000.0) * 10.0) / 10.0

            val hc = db.rawQuery(
                "SELECT solved_once, outcome_state, solution_viewed FROM history WHERE username = ? AND seed = ?",
                arrayOf(key, ex.seed)
            )
            val alreadySolved = hc.moveToFirst() && hc.getInt(0) == 1
            val histOutcome = if (hc.moveToFirst()) hc.getInt(1) else 0
            val solViewed = hc.moveToFirst() && hc.getInt(2) == 1
            hc.close()

            val alreadyFinalized = alreadySolved || solViewed || (if (matchedActive) outcomeState == 2 else histOutcome == 2)
            val gradeJson = JSONObject()
                .put("valid_syntax", grade.validSyntax)
                .put("is_correct", grade.isCorrect)
                .put("status", grade.status)
                .put("submitted", JSONArray(grade.submitted))
                .put("canonical_order", JSONArray(grade.canonicalOrder))
                .put("message", JSONObject().put("ar", grade.message.ar).put("fr", grade.message.fr))
                .toString()
            val submittedJson = JSONArray(submittedTools).toString()

            if (alreadyFinalized) {
                fluency = engine.classifyFluency(
                    ex.difficulty, grade.isCorrect, solViewed, hintsUsed, wrongBefore, elapsedSec
                )
                nextTimerState = "completed"
            } else {
                val mc = db.rawQuery(
                    "SELECT attempts, correct, mastery, avg_time_sec FROM mastery WHERE username = ? AND technique = ?",
                    arrayOf(key, ex.technique)
                )
                var mAtt = 0
                var mCor = 0
                var curMastery = INITIAL_MASTERY
                var oldAvg: Double? = null
                if (mc.moveToFirst()) {
                    mAtt = mc.getInt(0)
                    mCor = mc.getInt(1)
                    curMastery = mc.getDouble(2)
                    oldAvg = if (mc.isNull(3)) null else mc.getDouble(3)
                }
                mc.close()

                val baseM = masteryBefore ?: curMastery
                val firstAttempt = (if (matchedActive) outcomeState else histOutcome) == 0

                val ev = engine.evaluateOutcome(
                    baseMastery = baseM,
                    attemptsInTech = mAtt,
                    difficulty = ex.difficulty,
                    isCorrect = grade.isCorrect,
                    solutionViewed = false,
                    hintsUsed = hintsUsed,
                    wrongAttemptsBefore = wrongBefore,
                    solveTimeSec = elapsedSec,
                    currentStreak = curStreak
                )
                fluency = ev.fluency

                val fluJson = JSONObject()
                    .put("code", fluency.code)
                    .put("label", JSONObject().put("ar", fluency.label.ar).put("fr", fluency.label.fr))
                    .toString()

                if (grade.isCorrect) {
                    val newAvg = if (elapsedSec > 0.0) {
                        if (oldAvg == null) elapsedSec else round((0.7 * oldAvg + 0.3 * elapsedSec) * 100.0) / 100.0
                    } else oldAvg

                    db.update(
                        "mastery",
                        ContentValues().apply {
                            put("attempts", mAtt + if (firstAttempt) 1 else 0)
                            put("correct", mCor + 1)
                            put("mastery", ev.newMastery)
                            if (newAvg != null) put("avg_time_sec", newAvg) else putNull("avg_time_sec")
                            put("last_practiced_at", nowIso)
                        },
                        "username = ? AND technique = ?",
                        arrayOf(key, ex.technique)
                    )

                    updateSubPatternMastery(
                        db, engine, key, ex.technique, ex.subPattern, ex.difficulty,
                        isCorrect = true, solutionViewed = false,
                        hintsUsed = hintsUsed, wrongAttemptsBefore = wrongBefore,
                        solveTimeSec = elapsedSec, currentStreak = curStreak,
                        countAttempt = firstAttempt, countCorrect = true, nowIso = nowIso
                    )

                    curStreak += 1
                    if (curStreak > bestStreak) bestStreak = curStreak
                    totalSolved += 1
                    totalCorrect += 1
                    if (firstAttempt) totalAttempts += 1
                    nextTimerState = "completed"

                    db.update(
                        "students",
                        ContentValues().apply {
                            put("total_solved", totalSolved)
                            put("total_attempts", totalAttempts)
                            put("total_correct", totalCorrect)
                            put("current_streak", curStreak)
                            put("best_streak", bestStreak)
                            put("active_last_grade_json", gradeJson)
                            put("active_submitted_tools_json", submittedJson)
                            put("active_fluency_json", fluJson)
                            put("active_timer_state", "completed")
                            put("active_elapsed_ms", elapsedMs)
                            put("active_resumed_at_ms", 0L)
                            put("active_outcome_state", 2)
                            put("active_is_completed", 1)
                            put("active_solution_shown", 1)
                            putNull("active_seed")
                            put("updated_at", nowMs)
                        },
                        "username = ?",
                        arrayOf(key)
                    )

                    db.update(
                        "history",
                        ContentValues().apply {
                            put("is_correct", 1)
                            put("solved_once", 1)
                            put("outcome_state", 2)
                            put("mastery_before", baseM)
                            put("quality_score", ev.quality)
                            put("elapsed_sec", elapsedSec)
                            put("fluency_code", fluency.code)
                            put("submitted_tools_json", submittedJson)
                            put("updated_at", nowMs)
                        },
                        "username = ? AND seed = ?",
                        arrayOf(key, ex.seed)
                    )
                } else {
                    // Wrong order or wrong tools: allow retry while updating mastery honestly (zero double-counting!)
                    val nextWrong = wrongBefore + 1
                    db.update(
                        "mastery",
                        ContentValues().apply {
                            put("attempts", mAtt + if (firstAttempt) 1 else 0)
                            put("mastery", ev.newMastery)
                            put("last_practiced_at", nowIso)
                        },
                        "username = ? AND technique = ?",
                        arrayOf(key, ex.technique)
                    )

                    updateSubPatternMastery(
                        db, engine, key, ex.technique, ex.subPattern, ex.difficulty,
                        isCorrect = false, solutionViewed = false,
                        hintsUsed = hintsUsed, wrongAttemptsBefore = wrongBefore,
                        solveTimeSec = elapsedSec, currentStreak = 0,
                        countAttempt = firstAttempt, countCorrect = false, nowIso = nowIso
                    )

                    if (firstAttempt) totalAttempts += 1
                    curStreak = 0
                    nextTimerState = "paused"

                    // Record surgical confusion matrix entries (API 24+ safe UPSERT)
                    grade.orderViolation?.let { (firstT, secondT) ->
                        db.execSQL(
                            "INSERT OR IGNORE INTO order_confusion (username, first_tool, second_tool, hits, last_at) VALUES (?, ?, ?, 0, ?)",
                            arrayOf(key, firstT, secondT, nowIso)
                        )
                        db.execSQL(
                            "UPDATE order_confusion SET hits = hits + 1, last_at = ? WHERE username = ? AND first_tool = ? AND second_tool = ?",
                            arrayOf(nowIso, key, firstT, secondT)
                        )
                    }
                    grade.confusionPairs.forEach { (expT, chT) ->
                        db.execSQL(
                            "INSERT OR IGNORE INTO tool_confusion (username, expected_tool, chosen_tool, hits, last_at) VALUES (?, ?, ?, 0, ?)",
                            arrayOf(key, expT, chT, nowIso)
                        )
                        db.execSQL(
                            "UPDATE tool_confusion SET hits = hits + 1, last_at = ? WHERE username = ? AND expected_tool = ? AND chosen_tool = ?",
                            arrayOf(nowIso, key, expT, chT)
                        )
                    }

                    db.update(
                        "students",
                        ContentValues().apply {
                            put("total_attempts", totalAttempts)
                            put("current_streak", 0)
                            put("active_wrong_attempts", nextWrong)
                            put("active_outcome_state", 1)
                            put("active_mastery_before", baseM)
                            put("active_last_grade_json", gradeJson)
                            put("active_submitted_tools_json", submittedJson)
                            put("active_fluency_json", fluJson)
                            put("active_timer_state", "paused")
                            put("active_elapsed_ms", elapsedMs)
                            put("active_resumed_at_ms", 0L)
                            put("updated_at", nowMs)
                        },
                        "username = ?",
                        arrayOf(key)
                    )

                    db.update(
                        "history",
                        ContentValues().apply {
                            put("is_correct", 0)
                            put("outcome_state", 1)
                            put("wrong_attempts", nextWrong)
                            put("mastery_before", baseM)
                            put("quality_score", ev.quality)
                            put("elapsed_sec", elapsedSec)
                            put("fluency_code", fluency.code)
                            put("submitted_tools_json", submittedJson)
                            put("updated_at", nowMs)
                        },
                        "username = ? AND seed = ?",
                        arrayOf(key, ex.seed)
                    )
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        val sec = round((elapsedMs / 1000.0) * 100.0) / 100.0
        val timer = TimerState(
            state = nextTimerState,
            elapsedSec = sec,
            liveElapsedSec = sec,
            targetFastSec = ex.targetFastSec,
            targetNormalSec = ex.targetNormalSec
        )
        return Triple(fluency, timer, getStats(key, engine))
    }

    @Synchronized
    fun getResumeState(usernameKey: String, engine: OfflineLimitsEngine): ResumeState {
        val key = usernameKey.lowercase(Locale.US)
        val c = readableDatabase.rawQuery(
            """
            SELECT active_seed, active_hints_count, active_solution_shown, active_last_grade_json,
                   active_submitted_tools_json, active_timer_state, active_elapsed_ms,
                   active_resumed_at_ms, active_is_revealed, active_is_completed,
                   active_coach_json, active_fluency_json
            FROM students WHERE username = ?
            """.trimIndent(),
            arrayOf(key)
        )
        if (!c.moveToFirst()) {
            c.close()
            return ResumeState(false, null, emptyList(), null, null, emptyList(), null)
        }
        val seed = c.getString(0)
        val hintsCount = c.getInt(1)
        val solShown = c.getInt(2) == 1
        val gradeStr = c.getString(3)
        val toolsStr = c.getString(4)
        val tState = c.getString(5) ?: "ready"
        val elapsedMs = c.getLong(6)
        val resumedAt = c.getLong(7)
        val isRevealed = c.getInt(8) == 1
        val isCompleted = c.getInt(9) == 1
        val coachStr = c.getString(10)
        val fluencyStr = c.getString(11)
        c.close()

        if (seed.isNullOrBlank() || solShown || isCompleted || !engine.isValidSeed(seed)) {
            return ResumeState(false, null, emptyList(), null, null, emptyList(), null)
        }

        val liveMs = if (tState == "running" && resumedAt > 0L) {
            elapsedMs + (System.currentTimeMillis() - resumedAt).coerceIn(0L, MAX_SEGMENT_MS)
        } else elapsedMs

        return try {
            val baseEx = engine.generate("adaptive", 0, explicitSeed = seed)
            val coachObj = if (!coachStr.isNullOrBlank()) {
                try { LimitsJsonParser.parseCoach(JSONObject(coachStr)) } catch (_: Exception) { null }
            } else null

            val resumedEx = baseEx.copy(
                isRevealed = isRevealed,
                isCompleted = false,
                coach = coachObj ?: baseEx.coach,
                timer = TimerState(
                    state = tState,
                    elapsedSec = round((elapsedMs / 1000.0) * 100.0) / 100.0,
                    liveElapsedSec = round((liveMs / 1000.0) * 100.0) / 100.0,
                    targetFastSec = baseEx.targetFastSec,
                    targetNormalSec = baseEx.targetNormalSec
                )
            )
            val hints = if (isRevealed) baseEx.strategyHints.take(hintsCount) else emptyList()
            val lastGrade = if (!gradeStr.isNullOrBlank()) {
                try { LimitsJsonParser.parseStrategyGrade(JSONObject(gradeStr)) } catch (_: Exception) { null }
            } else null
            val selectedTools = if (!toolsStr.isNullOrBlank()) {
                try { LimitsJsonParser.parseStringList(JSONArray(toolsStr)) } catch (_: Exception) { emptyList() }
            } else emptyList()
            val fluency = if (!fluencyStr.isNullOrBlank()) {
                try { LimitsJsonParser.parseFluency(JSONObject(fluencyStr)) } catch (_: Exception) { null }
            } else null

            ResumeState(true, resumedEx, hints, lastGrade, null, selectedTools, fluency)
        } catch (_: Exception) {
            ResumeState(false, null, emptyList(), null, null, emptyList(), null)
        }
    }

    @Synchronized
    fun getStats(usernameKey: String, engine: OfflineLimitsEngine?): StudentStats {
        val key = usernameKey.lowercase(Locale.US)
        val db = readableDatabase
        val sc = db.rawQuery(
            """
            SELECT display_name, total_solved, total_attempts, total_correct,
                   current_streak, best_streak, active_seed, active_is_completed
            FROM students WHERE username = ?
            """.trimIndent(),
            arrayOf(key)
        )
        if (!sc.moveToFirst()) {
            sc.close()
            return StudentStats(key, key, 0, 0, 0, emptyList(), emptyList())
        }
        val display = sc.getString(0)
        val solved = sc.getInt(1)
        val attempts = sc.getInt(2)
        val correct = sc.getInt(3)
        val streak = sc.getInt(4)
        val bestStreak = maxOf(streak, sc.getInt(5))
        val activeSeed = sc.getString(6)
        val activeCompleted = sc.getInt(7) == 1
        sc.close()

        val accuracy = if (attempts == 0) 0 else round((correct * 100.0) / attempts).toInt().coerceIn(0, 100)

        data class RawMastery(val att: Int, val cor: Int, val mastery: Double, val avgT: Double?, val lastIso: String?)
        val rawMap = mutableMapOf<String, RawMastery>()
        val masteryJsonObj = JSONObject()
        val mc = db.rawQuery(
            "SELECT technique, attempts, correct, mastery, avg_time_sec, last_practiced_at FROM mastery WHERE username = ?",
            arrayOf(key)
        )
        while (mc.moveToNext()) {
            val tech = mc.getString(0)
            val att = mc.getInt(1)
            val cor = mc.getInt(2)
            val m = mc.getDouble(3)
            val avgT = if (mc.isNull(4)) null else mc.getDouble(4)
            val lastIsoRaw = normalizeStoredTimestamp(mc.getString(5))
            val lastIso = if (lastIsoRaw == JSONObject.NULL) null else lastIsoRaw.toString()
            rawMap[tech] = RawMastery(att, cor, m, avgT, lastIso)
            masteryJsonObj.put(
                tech,
                JSONObject()
                    .put("technique", tech)
                    .put("attempts", att)
                    .put("correct", cor)
                    .put("mastery", m)
                    .put("avg_time_sec", avgT ?: JSONObject.NULL)
                    .put("last_practiced_at", lastIso ?: JSONObject.NULL)
            )
        }
        mc.close()

        val chapSolved = mutableMapOf("limits" to 0, "sequences" to 0)
        val cc = db.rawQuery(
            "SELECT chapter, COUNT(CASE WHEN is_correct = 1 THEN 1 END) FROM history WHERE username = ? GROUP BY chapter",
            arrayOf(key)
        )
        while (cc.moveToNext()) {
            chapSolved[cc.getString(0) ?: "limits"] = cc.getInt(1)
        }
        cc.close()
        val totalChapSolved = chapSolved.values.sum()
        val solvedByChapJson = JSONObject()
            .put("limits", chapSolved["limits"] ?: 0)
            .put("sequences", chapSolved["sequences"] ?: 0)
            .toString()

        val curriculumMap = if (engine != null && engine.isReady()) {
            try {
                engine.getCurriculumStatus(masteryJsonObj.toString(), totalChapSolved, solvedByChapJson)
            } catch (_: Exception) {
                emptyMap()
            }
        } else emptyMap()

        val masteryList = mutableListOf<TechniqueMastery>()
        val effScores = mutableListOf<Double>()
        for ((idx, tech) in CurriculumCatalog.CORE_TECHNIQUES.withIndex()) {
            val rm = rawMap[tech] ?: RawMastery(0, 0, INITIAL_MASTERY, null, null)
            val ce = curriculumMap[tech]
            val eff = ce?.effectiveMastery ?: rm.mastery
            if (rm.att > 0) effScores.add(eff)
            masteryList.add(
                TechniqueMastery(
                    technique = tech,
                    mastery = rm.mastery,
                    correct = rm.cor,
                    attempts = rm.att,
                    chapter = CurriculumCatalog.chapterOfTechnique(tech),
                    effectiveMastery = eff,
                    avgTimeSec = rm.avgT,
                    isUnlocked = ce?.unlocked ?: (tech == "poly_factor" || tech == "seq_limits"),
                    stage = ce?.stage ?: (idx + 1),
                    unlockHint = ce?.hint
                )
            )
        }

        val overallMastery = if (effScores.isEmpty()) INITIAL_MASTERY else round((effScores.sum() / effScores.size) * 1000.0) / 1000.0

        // Count due SM-2 reviews accurately
        val nowMs = System.currentTimeMillis()
        var dueCount = 0
        val dc = db.rawQuery(
            "SELECT mastery, next_review_at FROM sub_pattern_mastery WHERE username = ?",
            arrayOf(key)
        )
        while (dc.moveToNext()) {
            val m = dc.getDouble(0)
            val nextMs = parseIsoMillis(dc.getString(1))
            if (nextMs != null && nextMs <= nowMs && m < 0.78) {
                dueCount += 1
            }
        }
        dc.close()

        val histList = mutableListOf<HistoryEntry>()
        var avgSum = 0.0
        var avgCnt = 0
        val hc = db.rawQuery(
            """
            SELECT seed, chapter, technique, sub_pattern, difficulty, is_correct,
                   full_limit_latex, is_revealed, solution_viewed, elapsed_sec,
                   fluency_code, canonical_order_json
            FROM history WHERE username = ?
            ORDER BY updated_at DESC LIMIT 40
            """.trimIndent(),
            arrayOf(key)
        )
        while (hc.moveToNext()) {
            val isCorr: Boolean? = if (hc.isNull(5)) null else (hc.getInt(5) == 1)
            val revealed = hc.getInt(7) == 1
            val solViewed = hc.getInt(8) == 1
            val elapsed = hc.getDouble(9)
            if (isCorr == true && !solViewed && elapsed > 0.0) {
                avgSum += elapsed
                avgCnt += 1
            }
            val canonRaw = hc.getString(11)
            val canonList = if (!canonRaw.isNullOrBlank()) {
                try { LimitsJsonParser.parseStringList(JSONArray(canonRaw)) } catch (_: Exception) { emptyList() }
            } else emptyList()

            histList.add(
                HistoryEntry(
                    seed = hc.getString(0),
                    isCorrect = isCorr,
                    fullLimitLatex = if (revealed) (hc.getString(6) ?: "") else "",
                    chapter = hc.getString(1) ?: "",
                    techniqueOverride = hc.getString(2) ?: "",
                    subPattern = hc.getString(3) ?: "",
                    difficultyOverride = hc.getInt(4),
                    isRevealed = revealed,
                    elapsedSec = elapsed,
                    fluencyCode = hc.getString(10)?.takeIf { it.isNotBlank() },
                    solutionViewed = solViewed,
                    canonicalOrder = canonList
                )
            )
        }
        hc.close()

        val toolConfList = mutableListOf<ToolConfusionEntry>()
        val tcc = db.rawQuery(
            "SELECT expected_tool, chosen_tool, hits FROM tool_confusion WHERE username = ? ORDER BY hits DESC LIMIT 5",
            arrayOf(key)
        )
        while (tcc.moveToNext()) {
            toolConfList.add(ToolConfusionEntry(tcc.getString(0), tcc.getString(1), tcc.getInt(2)))
        }
        tcc.close()

        val orderConfList = mutableListOf<OrderConfusionEntry>()
        val occ = db.rawQuery(
            "SELECT first_tool, second_tool, hits FROM order_confusion WHERE username = ? ORDER BY hits DESC LIMIT 5",
            arrayOf(key)
        )
        while (occ.moveToNext()) {
            orderConfList.add(OrderConfusionEntry(occ.getString(0), occ.getString(1), occ.getInt(2)))
        }
        occ.close()

        var readinessLimits: ReadinessVerdict? = null
        var readinessSequences: ReadinessVerdict? = null
        if (engine != null && engine.isReady()) {
            try {
                val rHistArr = JSONArray()
                val rhc = db.rawQuery(
                    "SELECT technique, sub_pattern, is_correct, solution_viewed, wrong_attempts FROM history WHERE username = ? ORDER BY updated_at DESC LIMIT 500",
                    arrayOf(key)
                )
                while (rhc.moveToNext()) {
                    rHistArr.put(
                        JSONObject()
                            .put("technique", rhc.getString(0))
                            .put("sub_pattern", rhc.getString(1) ?: "")
                            .put("is_correct", if (rhc.isNull(2)) JSONObject.NULL else (rhc.getInt(2) == 1))
                            .put("solution_viewed", rhc.getInt(3) == 1)
                            .put("wrong_attempts", rhc.getInt(4))
                    )
                }
                rhc.close()
                val ordArr = JSONArray()
                val aoc = db.rawQuery(
                    "SELECT first_tool, second_tool, hits FROM order_confusion WHERE username = ? ORDER BY hits DESC LIMIT 100",
                    arrayOf(key)
                )
                while (aoc.moveToNext()) {
                    ordArr.put(JSONObject().put("first_tool", aoc.getString(0)).put("second_tool", aoc.getString(1)).put("hits", aoc.getInt(2)))
                }
                aoc.close()
                readinessLimits = engine.evaluateReadiness("limits", masteryJsonObj.toString(), rHistArr.toString(), ordArr.toString())
                readinessSequences = engine.evaluateReadiness("sequences", masteryJsonObj.toString(), rHistArr.toString(), ordArr.toString())
            } catch (_: Exception) {
            }
        }

        val hasActiveLock = !activeSeed.isNullOrBlank() && !activeCompleted
        return StudentStats(
            username = key,
            displayName = display,
            totalSolved = solved,
            accuracy = accuracy,
            currentStreak = streak,
            masteryByTechnique = masteryList,
            recentHistory = histList,
            bestStreak = bestStreak,
            totalAttempted = attempts,
            avgSolveTimeSec = if (avgCnt > 0) round((avgSum / avgCnt) * 10.0) / 10.0 else null,
            overallMastery = overallMastery,
            dueReviewsCount = dueCount,
            activeLock = hasActiveLock,
            activeSeed = if (hasActiveLock) activeSeed else null,
            solvedByChapter = chapSolved,
            readinessLimits = readinessLimits,
            readinessSequences = readinessSequences,
            toolConfusions = toolConfList,
            orderConfusions = orderConfList
        )
    }

    private fun benchmarksFor(difficulty: Int): Pair<Int, Int> = when (difficulty) {
        1 -> 8 to 18
        2 -> 14 to 30
        else -> 22 to 45
    }
}
