package vex.sonance.app.db.daos

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import vex.sonance.app.db.entities.RecommendationExclusionEntity

@Dao
interface RecommendationExclusionDao {
  @Upsert suspend fun upsert(entity: RecommendationExclusionEntity)

  @Upsert suspend fun upsertAll(entities: List<RecommendationExclusionEntity>)

  @Query("SELECT * FROM recommendation_exclusions ORDER BY excludedAtMillis DESC")
  suspend fun getAll(): List<RecommendationExclusionEntity>

  @Query("SELECT * FROM recommendation_exclusions ORDER BY excludedAtMillis DESC")
  fun observeAll(): Flow<List<RecommendationExclusionEntity>>

  @Query("SELECT COUNT(1) FROM recommendation_exclusions") suspend fun count(): Int

  @Query("SELECT COUNT(1) > 0 FROM recommendation_exclusions WHERE trackKey = :trackKey")
  suspend fun isExcluded(trackKey: String): Boolean

  @Query("DELETE FROM recommendation_exclusions WHERE trackKey = :trackKey")
  suspend fun delete(trackKey: String)

  @Query("DELETE FROM recommendation_exclusions") suspend fun clear()
}
