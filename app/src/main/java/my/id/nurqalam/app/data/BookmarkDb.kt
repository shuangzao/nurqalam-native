package my.id.nurqalam.app.data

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

@Entity(tableName = "bookmarks")
data class BookmarkEntity(@PrimaryKey val key: String)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks")
    fun all(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE `key` = :key")
    fun delete(key: String)
}

@Database(entities = [BookmarkEntity::class], version = 1, exportSchema = false)
abstract class BookmarkDb : RoomDatabase() {
    abstract fun dao(): BookmarkDao

    companion object {
        @Volatile private var instance: BookmarkDb? = null
        fun get(ctx: Context): BookmarkDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                ctx.applicationContext, BookmarkDb::class.java, "nurqalam.db"
            ).allowMainThreadQueries().build().also { instance = it }
        }
    }
}
