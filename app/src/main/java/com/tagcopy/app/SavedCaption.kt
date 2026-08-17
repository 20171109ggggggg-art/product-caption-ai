package com.tagcopy.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_captions")
data class SavedCaption(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productName: String,
    val title: String,
    val caption: String,
    val style: String,
    val savedAt: Long = System.currentTimeMillis()
)
