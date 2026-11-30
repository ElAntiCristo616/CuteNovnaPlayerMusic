package com.maxrave.simpmusic.expect

actual fun openDefaultAppSettings() {
    // No "default music app" concept on desktop.
}

actual fun isDefaultMusicApp(): Boolean? = null
