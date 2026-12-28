package com.code7.kidsstories.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

actual fun Modifier.hiddenFromReaders(): Modifier = semantics { hideFromAccessibility() }
