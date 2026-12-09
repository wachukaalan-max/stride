package com.example.data

import android.content.Context
import android.database.Cursor
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

/**
 * One-time, crash-recoverable conversion of the legacy plaintext Room file to SQLCipher.
 * The plaintext source is retained until the encrypted copy passes an integrity check.
 */
internal object LocalDatabaseEncryption {
    private const val DATABASE_NAME = "stride_local_vault.db"
    private const val ENCRYPTED_ALIAS = "stride_encrypted"

    @Synchronized
    fun prepare(
        context: Context,
        passphrase: ByteArray,
        databaseName: String = DATABASE_NAME
    ) {
        System.loadLibrary("sqlcipher")

        val database = context.getDatabasePath(databaseName)
        val backup = File(database.parentFile, "$databaseName.plaintext-backup")
        val temporary = File(database.parentFile, "$databaseName.encrypted-tmp")

        if (backup.exists() && !database.exists()) {
            check(backup.renameTo(database)) {
                "Unable to restore the local database after an interrupted encryption migration."
            }
        }

        if (!database.exists()) {
            check(temporary.delete() || !temporary.exists()) {
                "Unable to clear an incomplete encrypted migration file."
            }
            removeDatabaseSidecars(temporary)
            return
        }

        if (!hasPlaintextSqliteHeader(database)) {
            if (isHealthyEncryptedDatabase(database, passphrase)) {
                check(!backup.exists() || backup.delete()) {
                    "Encrypted database is ready, but the plaintext migration backup could not be removed."
                }
                check(temporary.delete() || !temporary.exists()) {
                    "Unable to remove an incomplete encrypted migration file."
                }
                removeDatabaseSidecars(database)
                return
            }
            if (backup.exists()) {
                check(database.delete()) { "Unable to remove an incomplete encrypted database." }
                check(backup.renameTo(database)) { "Unable to restore the original local database." }
            } else {
                error("The local database is neither a recognized plaintext SQLite file nor a valid encrypted database. Original data was left untouched.")
            }
        }

        check(temporary.delete() || !temporary.exists()) {
            "Unable to clear a previous incomplete database migration."
        }
        removeDatabaseSidecars(temporary)

        exportPlaintextDatabase(database, temporary, passphrase)

        if (!isHealthyEncryptedDatabase(temporary, passphrase)) {
            temporary.delete()
            removeDatabaseSidecars(temporary)
            error("Encrypted database failed its integrity check; the original data was preserved.")
        }

        if (!database.renameTo(backup)) {
            temporary.delete()
            removeDatabaseSidecars(temporary)
            error("Unable to preserve the original database before installing the encrypted copy.")
        }
        if (!temporary.renameTo(database)) {
            check(backup.renameTo(database)) {
                "Unable to install the encrypted database and unable to restore the original database."
            }
            temporary.delete()
            removeDatabaseSidecars(temporary)
            error("Unable to install the encrypted database; the original database was restored.")
        }

        if (!isHealthyEncryptedDatabase(database, passphrase)) {
            check(database.delete()) { "Encrypted database verification failed and could not be removed." }
            check(backup.renameTo(database)) {
                "Encrypted database verification failed and the original database could not be restored."
            }
            error("Encrypted database verification failed; the original database was restored.")
        }

        // Only now is it safe to discard the plaintext source.
        check(backup.delete()) {
            "The encrypted database is ready, but the temporary plaintext backup could not be removed."
        }
        removeDatabaseSidecars(database)
    }

    private fun removeDatabaseSidecars(database: File) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File(database.path + suffix)
            check(!sidecar.exists() || sidecar.delete()) {
                "Unable to remove local database sidecar $suffix."
            }
        }
    }

    private fun exportPlaintextDatabase(sourceFile: File, encryptedFile: File, passphrase: ByteArray) {
        val source = SQLiteDatabase.openOrCreateDatabase(
            sourceFile,
            ByteArray(0),
            null,
            NO_OP_ERROR_HANDLER,
            null
        )
        try {
            source.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getInt(0) == 0) {
                    "Unable to checkpoint the existing local database before encryption."
                }
            }
            source.rawQuery("PRAGMA journal_mode=DELETE", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0).equals("delete", ignoreCase = true)) {
                    "Unable to close the legacy database journal before encryption."
                }
            }
            source.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                check(cursor.moveToFirst() && cursor.getString(0) == "ok" && !cursor.moveToNext()) {
                    "The existing local database failed its integrity check; original data was preserved."
                }
            }
            val schemaVersion = source.version
            val keyLiteral = passphrase.toString(Charsets.UTF_8).replace("'", "''")
            val escapedPath = encryptedFile.absolutePath.replace("'", "''")
            source.rawExecSQL(
                "ATTACH DATABASE '$escapedPath' AS $ENCRYPTED_ALIAS KEY '$keyLiteral'"
            )
            try {
                source.rawExecSQL("SELECT sqlcipher_export('$ENCRYPTED_ALIAS')")
                source.rawExecSQL("PRAGMA $ENCRYPTED_ALIAS.user_version = $schemaVersion")
            } finally {
                source.rawExecSQL("DETACH DATABASE $ENCRYPTED_ALIAS")
            }
        } finally {
            source.close()
        }
        check(
            !File(sourceFile.path + "-wal").exists() &&
                !File(sourceFile.path + "-shm").exists() &&
                !File(sourceFile.path + "-journal").exists()
        ) {
            "Legacy database journal files remain after checkpointing; refusing to swap database files."
        }
    }

    private fun isHealthyEncryptedDatabase(file: File, passphrase: ByteArray): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val database = try {
            SQLiteDatabase.openOrCreateDatabase(file, passphrase, null, NO_OP_ERROR_HANDLER, null)
        } catch (_: Exception) {
            return false
        }

        return try {
            database.rawQuery("PRAGMA integrity_check", null).use { cursor: Cursor ->
                cursor.moveToFirst() && cursor.getString(0) == "ok"
            }
        } catch (_: Exception) {
            false
        } finally {
            database.close()
        }
    }

    private fun hasPlaintextSqliteHeader(file: File): Boolean {
        if (!file.exists() || file.length() < SQLITE_HEADER.length) return false
        return runCatching {
            file.inputStream().buffered().use { input ->
                val header = ByteArray(SQLITE_HEADER.length)
                var offset = 0
                while (offset < header.size) {
                    val count = input.read(header, offset, header.size - offset)
                    if (count < 0) return@use false
                    offset += count
                }
                String(header, Charsets.US_ASCII) == SQLITE_HEADER
            }
        }.getOrDefault(false)
    }

    private val NO_OP_ERROR_HANDLER = DatabaseErrorHandler { _, _ -> }
    private const val SQLITE_HEADER = "SQLite format 3\u0000"
}
