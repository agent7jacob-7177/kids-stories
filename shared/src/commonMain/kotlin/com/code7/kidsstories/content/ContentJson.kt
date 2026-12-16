package com.code7.kidsstories.content

import kotlinx.serialization.json.Json

/** JSON configuration for story and kit decoding; unknown keys fail instead of being silently dropped. */
val ContentJson: Json =
    Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = false
    }
