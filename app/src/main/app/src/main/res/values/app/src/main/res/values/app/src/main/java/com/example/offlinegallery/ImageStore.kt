package com.example.offlinegallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

object ImageStore {
    fun query(context: Context): List<Uri> {
        val result = ArrayList<Uri>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Images.Media._ID),
            null, null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (c.moveToNext()) {
                result.add(ContentUris.withAppendedId(collection, c.getLong(idCol)))
            }
        }
        return result
    }
}
