package com.code7.kidsstories.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

/**
 * For words a screen reader must not say: a "?" that is a picture, or a label that its button already says. Unlike
 * `clearAndSetSemantics {}` it leaves the text in the tree for tests, so `LargeTextTest` still checks its size.
 * Put it on the text itself: on a box around it, the text inside is still read.
 */
fun Modifier.hiddenFromReaders(): Modifier = semantics { hideFromAccessibility() }
