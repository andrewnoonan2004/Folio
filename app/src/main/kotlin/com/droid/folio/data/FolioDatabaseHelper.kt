package com.droid.folio.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLite database schema for Folio's library, reading progress, and bookmarks.
 */
class FolioDatabaseHelper(
    context: Context,
    databaseName: String = DATABASE_NAME,
) : SQLiteOpenHelper(context, databaseName, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE books (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                author TEXT NOT NULL,
                language TEXT NOT NULL,
                description TEXT NOT NULL,
                file_path TEXT NOT NULL,
                cover_path TEXT,
                chapter_count INTEGER NOT NULL,
                added_at_ms INTEGER NOT NULL,
                last_opened_at_ms INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE reading_progress (
                book_id TEXT PRIMARY KEY,
                chapter_index INTEGER NOT NULL,
                block_index INTEGER NOT NULL,
                page_index INTEGER NOT NULL,
                progress_fraction REAL NOT NULL,
                updated_at_ms INTEGER NOT NULL,
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id TEXT PRIMARY KEY,
                book_id TEXT NOT NULL,
                chapter_index INTEGER NOT NULL,
                block_index INTEGER NOT NULL,
                chapter_title TEXT NOT NULL,
                excerpt TEXT NOT NULL,
                note TEXT NOT NULL,
                created_at_ms INTEGER NOT NULL,
                FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_bookmarks_book ON bookmarks(book_id, created_at_ms DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val DATABASE_NAME = "folio_library.db"
        const val DATABASE_VERSION = 1
    }
}
