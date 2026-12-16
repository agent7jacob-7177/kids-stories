package com.code7.kidsstories.stage

import com.code7.kidsstories.content.Pose

/**
 * How a friend looks right now beyond what its scene says (task 1335): a [pose] that replaces the scene's, closed
 * happy eyes while it is petted ([bliss]), or the middle of a blink ([blink]). [None] is the scene as written.
 */
data class FriendLook(
    val pose: Pose? = null,
    val bliss: Boolean = false,
    val blink: Boolean = false,
) {
    companion object {
        val None = FriendLook()
    }
}
