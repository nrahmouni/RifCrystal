package com.example.data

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
import com.example.domain.PhoneticCrystallizer
import com.example.domain.PhonolithSpecimen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "specimens")
data class SpecimenEntity(
    @PrimaryKey val id: String,
    val sourceText: String,
    val isHybrid: Boolean,
    val alphaSourceText: String?,
    val betaSourceText: String?,
    val alphaParentId: String?,
    val betaParentId: String?,
    val forgePressureGpa: Float?,
    val forgeTempCelsius: Int?,
    val originalHz: Float? = null,
    val createdAtMs: Long
)

@Dao
interface SpecimenDao {
    @Query("SELECT * FROM specimens ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<SpecimenEntity>>

    @Query("SELECT COUNT(*) FROM specimens")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SpecimenEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SpecimenEntity>)

    @Query("DELETE FROM specimens WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [SpecimenEntity::class], version = 2, exportSchema = false)
abstract class PhonolithDatabase : RoomDatabase() {
    abstract fun specimenDao(): SpecimenDao

    companion object {
        @Volatile private var instance: PhonolithDatabase? = null

        fun getInstance(context: Context): PhonolithDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PhonolithDatabase::class.java,
                    "phonolith_vault.db"
                ).addMigrations(object: androidx.room.migration.Migration(1,2) {
                    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("ALTER TABLE specimens ADD COLUMN originalHz REAL")
                    }
                })
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class SpecimenRepository(private val dao: SpecimenDao) {

    val allSpecimens: Flow<List<PhonolithSpecimen>> = dao.observeAll().map { rows ->
        rows.map { entity -> entity.toDomain() }
    }

    suspend fun seedStartersIfEmpty() {
        if (dao.count() == 0) {
            val baseTime = System.currentTimeMillis() - 10_000L
            val starters = PhoneticCrystallizer.starterSpecimens().mapIndexed { idx, s ->
                s.toEntity().copy(createdAtMs = baseTime + idx * 100L)
            }
            dao.upsertAll(starters)
        }
    }

    suspend fun save(specimen: PhonolithSpecimen) {
        dao.upsert(specimen.toEntity())
    }

    suspend fun deleteById(id: String) {
        dao.deleteById(id)
    }

    private fun PhonolithSpecimen.toEntity(): SpecimenEntity = SpecimenEntity(
        id = id,
        originalHz = fundamentalHz,
        sourceText = sourceText,
        isHybrid = isHybrid,
        alphaSourceText = parentTexts.getOrNull(0),
        betaSourceText = parentTexts.getOrNull(1),
        alphaParentId = parentIds.getOrNull(0),
        betaParentId = parentIds.getOrNull(1),
        forgePressureGpa = forgePressureGpa,
        forgeTempCelsius = forgeTempCelsius,
        createdAtMs = createdAtMs
    )

    private fun SpecimenEntity.toDomain(): PhonolithSpecimen {
        if (isHybrid && alphaSourceText != null && betaSourceText != null) {
            val alpha = PhoneticCrystallizer.crystallize(alphaSourceText, fixedId = alphaParentId)
            val beta = PhoneticCrystallizer.crystallize(betaSourceText, fixedId = betaParentId)
            val alloy=PhoneticCrystallizer.alloySpecimens(
                alpha = alpha,
                beta = beta,
                pressureGpa = forgePressureGpa ?: 5.4f,
                tempCelsius = forgeTempCelsius ?: 820
            )
            val root=originalHz ?: alloy.fundamentalHz
            return alloy.copy(
                fundamentalHz=root,
                acousticModes=alloy.acousticModes.map { it.copy(frequencyHz=it.frequencyHz*root/alloy.fundamentalHz) },
                id = id,
                parentIds = listOfNotNull(alphaParentId, betaParentId),
                createdAtMs = createdAtMs
            )
        }
        if (id == "starter_obsidiana") {
            return PhoneticCrystallizer.starterSpecimens().first().copy(createdAtMs = createdAtMs)
        }
        return PhoneticCrystallizer.crystallize(sourceText, fixedId = id).copy(
            createdAtMs = createdAtMs
        )
    }
}
