package com.tagcopy.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedCaptionDao {

    @Query("SELECT * FROM saved_captions ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<SavedCaption>>

    @Insert
    suspend fun insert(item: SavedCaption): Long

    @Delete
    suspend fun delete(item: SavedCaption)
}
