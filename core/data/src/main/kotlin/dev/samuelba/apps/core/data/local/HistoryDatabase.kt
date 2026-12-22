package dev.samuelba.apps.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "code_records",
    indices = [Index(value = ["raw_value", "format", "source"], unique = true)],
)
data class CodeRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "raw_value") val rawValue: String,
    val format: String,
    val source: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
)

@Dao
interface CodeRecordDao {
    @Query("SELECT * FROM code_records ORDER BY created_at DESC")
    fun observeAll(): Flow<List<CodeRecordEntity>>

    @Query("SELECT * FROM code_records WHERE id = :id")
    fun observe(id: Long): Flow<CodeRecordEntity?>

    @Query("SELECT * FROM code_records WHERE raw_value = :rawValue AND format = :format AND source = :source LIMIT 1")
    suspend fun find(rawValue: String, format: String, source: String): CodeRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CodeRecordEntity): Long

    @Query("UPDATE code_records SET created_at = :createdAt WHERE id = :id")
    suspend fun touch(id: Long, createdAt: Long)

    @Query("UPDATE code_records SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM code_records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM code_records")
    suspend fun clear()
}

@Database(entities = [CodeRecordEntity::class], version = 1, exportSchema = false)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun codeRecordDao(): CodeRecordDao
}
