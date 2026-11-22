package com.lpms.app.data

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions

@Fts4(
    contentEntity = Chunk::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
)
@Entity(tableName = "chunks_fts")
data class ChunkFts(
    val text: String,
)
