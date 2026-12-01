package pl.kaucjuz.app.data.session

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Zdjęcie profilowe: tylko lokalnie na telefonie (osobny plik na konto), nigdy nie trafia na serwer. */
@Singleton
class AvatarStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: SessionStore,
) {
    private val version = MutableStateFlow(0)

    private fun file(userId: String?) = File(context.filesDir, "avatar_${userId ?: "anon"}.jpg")

    val bitmap: Flow<Bitmap?> = combine(sessionStore.session, version) { s, _ -> s?.userId }
        .map { id -> file(id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }
        .flowOn(Dispatchers.IO)

    /** Wczytuje obraz z [uri], kadruje do kwadratu 512 px i zapisuje jako JPEG. */
    suspend fun save(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
            val src = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            val side = minOf(src.width, src.height)
            val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(square, 512, 512, true)
            file(sessionStore.currentSession?.userId).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            version.value++
            true
        }.getOrDefault(false)
    }

    fun remove() {
        file(sessionStore.currentSession?.userId).delete()
        version.value++
    }
}
