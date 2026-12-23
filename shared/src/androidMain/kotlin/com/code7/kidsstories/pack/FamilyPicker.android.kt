package com.code7.kidsstories.pack

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

@Composable
actual fun rememberPackFilePicker(
    target: String,
    onPicked: (String?) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val latest = rememberUpdatedState(onPicked)
    // OpenDocument is the system picker (Storage Access Framework): the app asks for no storage permission.
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val copied = withContext(Dispatchers.IO) { copyUri(context, uri, target) }
                    latest.value(copied)
                }
            }
        }
    // A pack has no registered MIME type, so the picker shows every file; the importer checks what is picked.
    return { launcher.launch(arrayOf("*/*")) }
}

/** Copies what [uri] points to into [target], at most [FamilyLimits.FILE_BYTES]. Null when it fails or is too big. */
internal fun copyUri(
    context: Context,
    uri: Uri,
    target: String,
): String? {
    val file = File(target)
    return try {
        file.parentFile?.mkdirs()
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { copyCapped(it, file) }
        if (file.length() > FamilyLimits.FILE_BYTES) {
            file.delete()
            null
        } else {
            target
        }
    } catch (ignored: IOException) {
        file.delete()
        null
    } catch (ignored: SecurityException) {
        file.delete()
        null
    }
}

/** Copies up to the size limit plus one byte, so a file over the limit shows as too big without filling the disk. */
internal fun copyCapped(
    input: InputStream,
    file: File,
) {
    var left = FamilyLimits.FILE_BYTES + 1
    file.outputStream().use { out ->
        val buffer = ByteArray(BUFFER)
        while (left > 0) {
            val n = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (n < 0) break
            out.write(buffer, 0, n)
            left -= n
        }
    }
}

private const val BUFFER = 64 * 1024

/**
 * A `.ghpack` opened from another app (a file manager, mail) arrives here from `MainActivity`. It is only copied into
 * the private inbox and held: a grown-up must confirm it in settings, behind the gate, before anything is imported.
 */
fun receiveOpenedPack(
    context: Context,
    uri: Uri,
) {
    val family =
        com.code7.kidsstories.AppContainer.shared.family as? FamilyPackManager ?: return
    val path = copyUri(context.applicationContext, uri, family.incomingPath) ?: return
    family.offer(path)
}
