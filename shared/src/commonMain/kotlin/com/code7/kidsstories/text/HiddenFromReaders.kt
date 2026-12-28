package com.code7.kidsstories.text

import androidx.compose.ui.Modifier

/**
 * For words a screen reader must not say: a "?" that is a picture, or a label that its button already says. On
 * Android it leaves the text in the tree for tests, so `LargeTextTest` still checks its size. VoiceOver reads a node
 * that is only marked hidden (task 3032), so on iOS the node's semantics are cleared.
 * Put it on the text itself: on a box around it, the text inside is still read. On a node with other semantics,
 * put it before them: iOS clears only what comes after it.
 */
expect fun Modifier.hiddenFromReaders(): Modifier
