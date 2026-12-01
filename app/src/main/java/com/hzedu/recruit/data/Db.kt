package com.hzedu.recruit.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.RecruitChannel
import com.hzedu.recruit.model.Stage

@Entity(
    tableName = "notices",
    indices = [Index("publishedOn")],
)
data class NoticeEntity(
    @PrimaryKey val url: String,
    val title: String,
    val publishedOn: String?,
    val sourceId: String,
    val sourceName: String,
    val district: String,
    val employment: String,
    val stage: String,
    val headcount: Int?,
    val salaryMonthly: Int? = null,
    val signupText: String?,
    val excerpt: String?,
    val firstSeenAt: Long,
    val updatedAt: Long,
    val conditions: String? = null,
    val exam: String? = null,
    val recruitChannel: String = RecruitChannel.UNKNOWN.name,
    val summarized: Boolean = false,
    val briefByLlm: Boolean = false,
)

@Dao
interface NoticeDao {
    @Query(
        """
        SELECT * FROM notices
        ORDER BY CASE WHEN publishedOn IS NULL THEN 1 ELSE 0 END, publishedOn DESC
        """,
    )
    suspend fun all(): List<NoticeEntity>

    @Query("SELECT * FROM notices WHERE url = :url")
    suspend fun find(url: String): NoticeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: NoticeEntity): Long

    @Update
    suspend fun update(entity: NoticeEntity)
}

@Database(entities = [NoticeEntity::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notices(): NoticeDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val migration3to4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notices ADD COLUMN salaryMonthly INTEGER")
            }
        }

        private val migration2to3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notices ADD COLUMN briefByLlm INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val migration1to2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notices ADD COLUMN conditions TEXT")
                db.execSQL("ALTER TABLE notices ADD COLUMN exam TEXT")
                db.execSQL("ALTER TABLE notices ADD COLUMN recruitChannel TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE notices ADD COLUMN summarized INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hz-teacher.db",
                ).addMigrations(migration1to2, migration2to3, migration3to4).build().also { instance = it }
            }
        }
    }
}

fun NoticeEntity.toNotice(): Notice = Notice(
    url = url,
    title = title,
    publishedOn = publishedOn,
    sourceId = sourceId,
    sourceName = sourceName,
    district = district,
    employment = Employment.valueOf(employment),
    stage = Stage.valueOf(stage),
    headcount = headcount,
    salaryMonthly = salaryMonthly,
    signupText = signupText,
    excerpt = excerpt,
    firstSeenAt = firstSeenAt,
    conditions = conditions,
    exam = exam,
    recruitChannel = runCatching { RecruitChannel.valueOf(recruitChannel) }.getOrDefault(RecruitChannel.UNKNOWN),
    summarized = summarized,
    briefByLlm = briefByLlm,
)
