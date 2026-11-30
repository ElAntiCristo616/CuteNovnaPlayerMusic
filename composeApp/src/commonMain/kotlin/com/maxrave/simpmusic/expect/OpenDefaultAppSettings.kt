package com.maxrave.simpmusic.expect

/**
 * Opens the system "Open by default" screen for this app, where the user can
 * choose it as the app that opens YouTube links.
 *
 * Android only in practice: on other platforms this does nothing.
 */
expect fun openDefaultAppSettings()

/**
 * Whether this app is already the default handler for the YouTube links it
 * declares (youtube.com, youtu.be, music.youtube.com).
 *
 * - true: links open in CuteNovna Player.
 * - false: another app (usually YouTube / YouTube Music) still keeps them.
 * - null: unknown on this platform or Android version (do not guess a state).
 */
expect fun isDefaultMusicApp(): Boolean?
