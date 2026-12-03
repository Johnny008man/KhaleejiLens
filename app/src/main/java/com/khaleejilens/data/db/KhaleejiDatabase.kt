package com.khaleejilens.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "corrections",
    indices = [Index(value = ["dialectId", "createdAt"]), Index(value = ["sourceText", "dialectId"])],
)
data class CorrectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val requestText: String,
    val sourceText: String,
    val correctedText: String,
    val dialectId: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "word_book", indices = [Index(value = ["arabic"], unique = true), Index(value = ["dueAt"])])
data class WordEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val english: String,
    val arabic: String,
    val arabizi: String = "",
    val dialectId: String = "emirati",
    val note: String = "",
    val example: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dueAt: Long = System.currentTimeMillis(),
    val intervalDays: Int = 0,
    val ease: Double = 2.5,
    val reps: Int = 0,
    val lapses: Int = 0,
    val learnedAt: Long = 0L,
)

@Entity(tableName = "history", indices = [Index(value = ["createdAt"])])
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceText: String,
    val primaryText: String,
    val targetDialect: String,
    val sourceDialect: String? = null,
    val payload: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface CorrectionDao {
    @Query("SELECT * FROM corrections WHERE dialectId = :dialectId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recent(dialectId: String, limit: Int = 20): List<CorrectionEntity>

    @Query("SELECT * FROM corrections ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CorrectionEntity>>

    @Insert
    suspend fun insert(correction: CorrectionEntity): Long

    @Query("DELETE FROM corrections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM corrections")
    suspend fun count(): Int

    @Query("DELETE FROM corrections")
    suspend fun clearAll()
}

@Dao
interface WordDao {
    @Query("SELECT * FROM word_book ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WordEntry>>

    @Query("SELECT * FROM word_book WHERE dueAt <= :now ORDER BY dueAt ASC")
    fun observeDue(now: Long): Flow<List<WordEntry>>

    @Query("SELECT * FROM word_book WHERE arabic = :arabic LIMIT 1")
    suspend fun byArabic(arabic: String): WordEntry?

    @Query("SELECT * FROM word_book ORDER BY RANDOM() LIMIT :limit")
    suspend fun random(limit: Int): List<WordEntry>

    @Query("SELECT COUNT(*) FROM word_book")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM word_book WHERE dueAt <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: WordEntry): Long

    @Update
    suspend fun update(entry: WordEntry)

    @Query("DELETE FROM word_book WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY createdAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<HistoryEntry>>

    @Query("SELECT * FROM history ORDER BY createdAt DESC LIMIT 1")
    suspend fun latest(): HistoryEntry?

    @Query("SELECT * FROM history WHERE sourceText = :sourceText AND targetDialect = :target LIMIT 1")
    suspend fun find(sourceText: String, target: String): HistoryEntry?

    @Insert
    suspend fun insert(entry: HistoryEntry): Long

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM history")
    suspend fun count(): Int
}

@Database(
    entities = [CorrectionEntity::class, WordEntry::class, HistoryEntry::class],
    version = 1,
    exportSchema = true,
)
abstract class KhaleejiDatabase : RoomDatabase() {
    abstract fun correctionDao(): CorrectionDao
    abstract fun wordDao(): WordDao
    abstract fun historyDao(): HistoryDao

    companion object {
        const val NAME = "khaleejilens.db"
    }
}
