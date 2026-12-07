package com.brewledger.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CoffeeBeanDao {
    @Query("SELECT * FROM coffee_beans WHERE isArchived = 0 AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeActiveBeans(): Flow<List<CoffeeBeanEntity>>

    @Query("SELECT * FROM coffee_beans WHERE isDeleted = 0 ORDER BY isArchived ASC, createdAt DESC")
    fun observeAllBeans(): Flow<List<CoffeeBeanEntity>>

    @Query("SELECT * FROM coffee_beans ORDER BY createdAt ASC")
    suspend fun getAllBeansIncludingDeleted(): List<CoffeeBeanEntity>

    @Query("SELECT * FROM coffee_beans WHERE syncUuid = :syncUuid LIMIT 1")
    suspend fun getBySyncUuid(syncUuid: String): CoffeeBeanEntity?

    @Query("SELECT COUNT(*) FROM coffee_beans WHERE isDeleted = 0")
    suspend fun countBeans(): Int

    @Query(
        """
        SELECT COUNT(*) FROM coffee_beans
        WHERE isDeleted = 1
           OR (isSubstanceCatalog = 0 AND (lastSyncedAt IS NULL OR updatedAt > lastSyncedAt))
           OR (isSubstanceCatalog = 1 AND lastSyncedAt IS NOT NULL AND updatedAt > lastSyncedAt)
        """
    )
    fun observePendingBeanSyncCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bean: CoffeeBeanEntity): Long

    @Update
    suspend fun update(bean: CoffeeBeanEntity)

    @Delete
    suspend fun delete(bean: CoffeeBeanEntity)

    @Query("UPDATE coffee_beans SET isDeleted = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: Long, updatedAt: Long)

    @Query("DELETE FROM coffee_beans WHERE id = :id")
    suspend fun hardDeleteById(id: Long)

    @Query("UPDATE coffee_beans SET lastSyncedAt = NULL, lastSyncedHash = NULL")
    suspend fun resetSyncMetadata()

    @Query("DELETE FROM coffee_beans")
    suspend fun deleteAll()
}

@Dao
interface EquipmentDao {
    @Query("SELECT * FROM equipment_profiles ORDER BY isDefault DESC, id ASC LIMIT 1")
    fun observeDefaultEquipment(): Flow<EquipmentProfileEntity?>

    @Query("SELECT * FROM equipment_profiles ORDER BY isDefault DESC, id ASC")
    suspend fun getAllEquipment(): List<EquipmentProfileEntity>

    @Query("SELECT COUNT(*) FROM equipment_profiles")
    suspend fun countEquipment(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: EquipmentProfileEntity): Long

    @Update
    suspend fun update(profile: EquipmentProfileEntity)

    @Query("DELETE FROM equipment_profiles")
    suspend fun deleteAll()
}

@Dao
interface ShotProfileDao {
    @Query("SELECT * FROM shot_profiles ORDER BY sortOrder ASC, id ASC")
    fun observeAllProfiles(): Flow<List<ShotProfileEntity>>

    @Query("SELECT * FROM shot_profiles ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllProfiles(): List<ShotProfileEntity>

    @Query("SELECT * FROM shot_profiles WHERE meticulousProfileId = :profileId LIMIT 1")
    suspend fun getByMeticulousProfileId(profileId: String): ShotProfileEntity?

    @Query("SELECT * FROM shot_profiles WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): ShotProfileEntity?

    @Query("SELECT COUNT(*) FROM shot_profiles")
    suspend fun countProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ShotProfileEntity): Long

    @Update
    suspend fun update(profile: ShotProfileEntity)

    @Query("UPDATE shot_profiles SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Delete
    suspend fun delete(profile: ShotProfileEntity)

    @Query("DELETE FROM shot_profiles")
    suspend fun deleteAll()
}

@Dao
interface ShotTelemetryDao {
    @Query("SELECT * FROM shot_telemetry WHERE brewEntryId = :brewEntryId LIMIT 1")
    fun observeByBrewId(brewEntryId: Long): Flow<ShotTelemetryEntity?>

    @Query("SELECT * FROM shot_telemetry WHERE brewEntryId = :brewEntryId LIMIT 1")
    suspend fun getByBrewId(brewEntryId: Long): ShotTelemetryEntity?

    @Query("SELECT * FROM shot_telemetry ORDER BY brewEntryId ASC")
    suspend fun getAllTelemetry(): List<ShotTelemetryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(telemetry: ShotTelemetryEntity)

    @Query("DELETE FROM shot_telemetry WHERE brewEntryId = :brewEntryId")
    suspend fun deleteByBrewId(brewEntryId: Long)

    @Query("DELETE FROM shot_telemetry")
    suspend fun deleteAll()
}

@Dao
interface BrewEntryDao {
    @Query("SELECT * FROM brew_entries WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAllBrews(): Flow<List<BrewEntryEntity>>

    @Query("SELECT * FROM brew_entries ORDER BY createdAt ASC")
    suspend fun getAllBrewsIncludingDeleted(): List<BrewEntryEntity>

    @Query("SELECT * FROM brew_entries WHERE syncUuid = :syncUuid LIMIT 1")
    suspend fun getBySyncUuid(syncUuid: String): BrewEntryEntity?

    @Query("SELECT * FROM brew_entries WHERE meticulousShotId = :shotId AND isDeleted = 0 LIMIT 1")
    suspend fun getByMeticulousShotId(shotId: String): BrewEntryEntity?

    @Query("SELECT meticulousShotId FROM brew_entries WHERE meticulousShotId IS NOT NULL AND isDeleted = 0")
    suspend fun getAllMeticulousShotIds(): List<String>

    @Query("SELECT COUNT(*) FROM brew_entries WHERE isDeleted = 1 OR lastSyncedAt IS NULL OR updatedAt > lastSyncedAt")
    fun observePendingBrewSyncCount(): Flow<Int>

    @Query("SELECT * FROM brew_entries WHERE coffeeBeanId = :beanId AND isDeleted = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestBrewForBean(beanId: Long): BrewEntryEntity?

    @Query("SELECT * FROM brew_entries WHERE coffeeBeanId = :beanId AND isDialedIn = 1 AND isDeleted = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun getDialedInBrewForBean(beanId: Long): BrewEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BrewEntryEntity): Long

    @Update
    suspend fun update(entry: BrewEntryEntity)

    @Delete
    suspend fun delete(entry: BrewEntryEntity)

    @Query("UPDATE brew_entries SET isDeleted = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: Long, updatedAt: Long)

    @Query("DELETE FROM brew_entries WHERE id = :id")
    suspend fun hardDeleteById(id: Long)

    @Query("UPDATE brew_entries SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE brew_entries SET isDialedIn = :dialedIn, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setDialedIn(id: Long, dialedIn: Boolean, updatedAt: Long)

    @Query("UPDATE brew_entries SET lastSyncedAt = NULL, lastSyncedHash = NULL")
    suspend fun resetSyncMetadata()

    @Query("DELETE FROM brew_entries")
    suspend fun deleteAll()
}
