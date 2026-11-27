package com.example.agent.adapter.storage.room

import android.content.Context

internal object RoomPlaceholder {
    val nameResId: Int = R.string.room_storage_placeholder

    fun describe(context: Context): String = context.getString(nameResId)
}
