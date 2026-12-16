package com.code7.kidsstories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.content.ContentRepository

/** Warm paper background of every screen. */
internal val PaperColor = Color(0xFFFFF5DF)
private val InkColor = Color(0xFF3B2A1A)

/** Placeholder home screen: the app title and the titles of the bundled stories. */
@Composable
fun App() {
    var titles by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        val repository = ContentRepository()
        titles = repository.storyIds().map { repository.story(it).title }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(PaperColor).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Giggle Hollow", color = InkColor, fontSize = 56.sp, fontWeight = FontWeight.Bold)
        titles.forEach { title -> Text(title, color = InkColor, fontSize = 28.sp) }
    }
}
