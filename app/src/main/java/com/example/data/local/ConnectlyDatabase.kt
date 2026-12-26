package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pending_messages")
data class PendingMessageEntity(
    @PrimaryKey val clientMessageId: String,
    val conversationId: String,
    val text: String,
    val messageType: String,
    val replyToId: String = "",
    val replyPreviewText: String = "",
    val replySenderName: String = "",
    val mediaLocalUri: String = "",
    val mediaName: String = "",
    val mediaMimeType: String = "",
    val mediaSizeBytes: Long = 0L,
    val voiceDurationMs: Long = 0L,
    val waveformCsv: String = "",
    val attempts: Int = 0,
    val failedReason: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface PendingMessageDao {
    @Query("SELECT * FROM pending_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeForConversation(conversationId: String): Flow<List<PendingMessageEntity>>

    @Query("SELECT * FROM pending_messages ORDER BY createdAtMs ASC")
    suspend fun getAllPending(): List<PendingMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PendingMessageEntity)

    @Query("DELETE FROM pending_messages WHERE clientMessageId = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE pending_messages SET attempts = attempts + 1, failedReason = :reason WHERE clientMessageId = :id")
    suspend fun markFailed(id: String, reason: String)
}

@Database(
    entities = [PendingMessageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ConnectlyDatabase : RoomDatabase() {
    abstract fun pendingMessageDao(): PendingMessageDao

    companion object {
        @Volatile
        private var INSTANCE: ConnectlyDatabase? = null

        fun getInstance(context: Context): ConnectlyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ConnectlyDatabase::class.java,
                    "connectly_offline_queue.db",
                ).build().also { INSTANCE = it }
            }
    }
}
