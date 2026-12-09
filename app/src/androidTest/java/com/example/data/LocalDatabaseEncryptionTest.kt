package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase as FrameworkSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SQLiteDatabase as EncryptedSQLiteDatabase
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LocalDatabaseEncryptionTest {
    @Test
    fun databasePassphraseIsStableAndStoredAsKeystoreWrappedMaterial() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val keyStore = LocalDatabaseKeyStore(context)
        val first = keyStore.getOrCreatePassphrase()
        val second = keyStore.getOrCreatePassphrase()

        assertEquals(64, first.size)
        assertArrayEquals(first, second)
        first.fill(0)
        second.fill(0)
    }

    @Test
    fun plaintextDatabaseIsMigratedWithoutLosingRowsAndMigrationIsIdempotent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "stride_encryption_migration_test.db"
        val file = context.getDatabasePath(databaseName)
        val backup = File(file.parentFile, "$databaseName.plaintext-backup")
        val temporary = File(file.parentFile, "$databaseName.encrypted-tmp")
        val passphrase = "9f2a6c0e8b4d1f735a9c2e6d0b8f4a1c".toByteArray(Charsets.UTF_8)

        file.delete()
        backup.delete()
        temporary.delete()

        val plaintext = FrameworkSQLiteDatabase.openOrCreateDatabase(file.absolutePath, null)
        plaintext.execSQL("CREATE TABLE migration_probe (id INTEGER PRIMARY KEY, value TEXT NOT NULL)")
        plaintext.execSQL("INSERT INTO migration_probe (id, value) VALUES (1, 'preserved')")
        plaintext.version = 7
        plaintext.close()

        LocalDatabaseEncryption.prepare(context, passphrase, databaseName)

        val header = file.inputStream().buffered().use { input -> ByteArray(16).also { input.read(it) } }
        assertNotEquals("SQLite format 3\u0000", String(header, Charsets.US_ASCII))
        assertFalse("Plaintext backup should be removed after successful verification", backup.exists())
        assertFalse("Temporary migration file should be removed", temporary.exists())

        EncryptedSQLiteDatabase.openOrCreateDatabase(file, passphrase, null, null, null).use { encrypted ->
            encrypted.rawQuery("SELECT value FROM migration_probe WHERE id = 1", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("preserved", cursor.getString(0))
            }
            assertEquals(7, encrypted.version)
        }

        LocalDatabaseEncryption.prepare(context, passphrase, databaseName)
        EncryptedSQLiteDatabase.openOrCreateDatabase(file, passphrase, null, null, null).use { encrypted ->
            encrypted.rawQuery("SELECT COUNT(*) FROM migration_probe", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }

        file.delete()
        File(file.path + "-wal").delete()
        File(file.path + "-shm").delete()
        File(file.path + "-journal").delete()
    }
}
