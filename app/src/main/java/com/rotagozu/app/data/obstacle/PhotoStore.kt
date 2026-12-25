package com.rotagozu.app.data.obstacle

import android.content.Context
import java.io.File
import java.util.UUID

/** Bildirim fotoğraflarını uygulamanın özel klasöründe tutar; galeriye ve diğer uygulamalara kapalıdır. */
class PhotoStore(context: Context) {

    private val directory = File(context.filesDir, "photos").apply { mkdirs() }

    fun newName(): String = "${UUID.randomUUID()}.jpg"

    fun file(name: String): File = File(directory, name)

    fun delete(name: String) {
        file(name).delete()
    }
}
