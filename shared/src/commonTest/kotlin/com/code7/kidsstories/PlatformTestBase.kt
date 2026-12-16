package com.code7.kidsstories

/**
 * Base class of tests that read Compose resources. On Android host tests it runs under Robolectric (resources need
 * an Android context); on iOS it is empty.
 */
expect abstract class PlatformTestBase()
