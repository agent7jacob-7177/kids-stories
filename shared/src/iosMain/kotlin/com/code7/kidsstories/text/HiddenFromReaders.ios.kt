package com.code7.kidsstories.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics

actual fun Modifier.hiddenFromReaders(): Modifier = clearAndSetSemantics {}
