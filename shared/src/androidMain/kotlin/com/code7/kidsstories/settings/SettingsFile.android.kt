package com.code7.kidsstories.settings

import com.code7.kidsstories.platform.AppContext

internal actual fun settingsFilePath(): String =
    AppContext.app.filesDir
        .resolve("giggle_hollow.preferences_pb")
        .path
