package com.rotagozu.app.data.obstacle

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Bildirim ve profil fotoğraflarını uygulamanın özel klasöründe tutar; galeriye ve diğer uygulamalara kapalıdır. */
class PhotoStore(private val context: Context) {

    private val directory = File(context.filesDir, "photos").apply { mkdirs() }

    fun newName(): String = "${UUID.randomUUID()}.jpg"

    fun file(name: String): File = File(directory, name)

    /**
     * Resmi küçültüp yeni bir dosyaya kaydeder. Yeniden kodlandığı için galerideki
     * fotoğrafın çekildiği yer gibi gizli bilgileri kopyalanmaz.
     *
     * @return Dosyanın adı; resim okunamazsa null.
     */
    suspend fun importAvatar(uri: Uri): String? = withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context).data(uri).size(AVATAR_SIZE_PX).allowHardware(false).build()
        val bitmap = context.imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
        newName().also { name ->
            file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        }
    }

    fun delete(name: String) {
        file(name).delete()
    }

    private companion object {
        const val AVATAR_SIZE_PX = 512
    }
}
