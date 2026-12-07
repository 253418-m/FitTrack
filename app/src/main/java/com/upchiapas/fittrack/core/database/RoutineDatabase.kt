package com.upchiapas.fittrack.core.database

import androidx.room.*

@Entity(tableName = "cached_routines", primaryKeys = ["ownerId", "id"],
    indices = [Index(value = ["ownerId", "relationshipId"])])
data class CachedRoutineEntity(
    val ownerId: String, val id: String, val relationshipId: String,
    val trainerId: String, val scheduledDate: String, val revision: Int,
    val status: String, val syncedAt: Long, val publicPayload: String
)
@Entity(tableName = "cached_exercises", primaryKeys = ["ownerId", "routineId", "id"],
    foreignKeys = [ForeignKey(entity = CachedRoutineEntity::class,
        parentColumns = ["ownerId", "id"], childColumns = ["ownerId", "routineId"],
        onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["ownerId", "routineId", "position"], unique = true)])
data class CachedExerciseEntity(
    val ownerId: String, val routineId: String, val id: String,
    val name: String, val sets: Int, val repetitions: Int, val position: Int, val completedAt: String? = null
)
@Entity(tableName = "routine_sync", primaryKeys = ["ownerId"])
data class RoutineSyncEntity(
    val ownerId: String, val relationshipId: String, val trainerId: String,
    val syncedAt: Long, val relationshipPayload: String
)
@Dao
abstract class RoutineCacheDao {
    @Query("SELECT * FROM cached_routines WHERE ownerId = :owner ORDER BY scheduledDate, id")
    abstract suspend fun routines(owner: String): List<CachedRoutineEntity>
    @Query("SELECT * FROM cached_exercises WHERE ownerId = :owner AND routineId = :id ORDER BY position")
    abstract suspend fun exercises(owner: String, id: String): List<CachedExerciseEntity>
    @Query("SELECT * FROM routine_sync WHERE ownerId = :owner")
    abstract suspend fun metadata(owner: String): RoutineSyncEntity?
    @Insert abstract suspend fun insertRoutines(rows: List<CachedRoutineEntity>)
    @Insert abstract suspend fun insertExercises(rows: List<CachedExerciseEntity>)
    @Insert abstract suspend fun insertMetadata(row: RoutineSyncEntity)
    @Query("DELETE FROM cached_routines WHERE ownerId = :owner")
    abstract suspend fun deleteRoutines(owner: String)
    @Query("DELETE FROM routine_sync WHERE ownerId = :owner")
    abstract suspend fun deleteMetadata(owner: String)
    @Query("DELETE FROM cached_routines WHERE ownerId = :owner AND id = :id")
    abstract suspend fun deleteRoutine(owner: String, id: String)
    @Query("DELETE FROM cached_routines") abstract suspend fun deleteAllRoutines()
    @Query("DELETE FROM routine_sync") abstract suspend fun deleteAllMetadata()
    @Transaction open suspend fun replace(
        metadata: RoutineSyncEntity, routines: List<CachedRoutineEntity>,
        exercises: List<CachedExerciseEntity>
    ) {
        require(routines.all { it.ownerId == metadata.ownerId && it.relationshipId == metadata.relationshipId })
        require(exercises.all { e -> e.ownerId == metadata.ownerId && routines.any { it.id == e.routineId } })
        clear(metadata.ownerId)
        insertRoutines(routines)
        insertExercises(exercises)
        insertMetadata(metadata)
    }
    @Transaction open suspend fun clear(owner: String) { deleteRoutines(owner); deleteMetadata(owner) }
    @Transaction open suspend fun clearAll() { deleteAllRoutines(); deleteAllMetadata() }
}
@Database(entities = [CachedRoutineEntity::class, CachedExerciseEntity::class, RoutineSyncEntity::class, OfflineRow::class],
    version = 2, exportSchema = true)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun routines(): RoutineCacheDao
    abstract fun offline(): OfflineDao
}
