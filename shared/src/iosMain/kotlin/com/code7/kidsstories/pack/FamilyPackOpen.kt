package com.code7.kidsstories.pack

import com.code7.kidsstories.AppContainer
import platform.Foundation.NSURL

/**
 * Called from `SceneDelegate` when a `.ghpack` is opened in the app or AirDropped to it. The file is only copied into
 * the private inbox and held: a grown-up must confirm it in settings, behind the gate, before anything is imported.
 */
fun receiveOpenedFamilyPack(url: NSURL) {
    val family = AppContainer.shared.family as? FamilyPackManager ?: return
    val path = copyUrl(url, family.incomingPath) ?: return
    family.offer(path)
}
