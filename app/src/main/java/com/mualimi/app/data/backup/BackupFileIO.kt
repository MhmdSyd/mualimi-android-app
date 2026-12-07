package com.mualimi.app.data.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads/writes backup bytes at a user-chosen location (Storage Access Framework, e.g. Google Drive). */
@Singleton
class BackupFileIO @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        (context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("cannot open $uri")).use { it.write(bytes) }
    }

    suspend fun read(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        (context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri")).use { it.readBytes() }
    }
}
