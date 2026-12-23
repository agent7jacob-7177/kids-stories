package com.code7.kidsstories.pack

import androidx.compose.runtime.Composable

/**
 * The system's file picker (task 1974): Android's Storage Access Framework (no storage permission), the iPad's
 * document picker. Returns a function that opens it. The chosen file is copied into the app's private [target] path
 * (at most [FamilyLimits.FILE_BYTES]), and [onPicked] gets that path on the main thread, or null when it could not be
 * read or is too big. Nothing is called when the grown-up cancels. The file is only copied here: checking and
 * installing it is [FamilyImporter]'s job.
 */
@Composable
expect fun rememberPackFilePicker(
    target: String,
    onPicked: (String?) -> Unit,
): () -> Unit
