package com.maxrave.simpmusic.ui.screen.home

import kotlin.math.abs

/**
 * A named curve for the ten ISO band centres the equalizer runs on, in dB per band.
 *
 * Names and order follow the list Spotify shows, because that is the set most listeners already
 * recognise. The gains are ours: neither Spotify nor Apple — whose preset list Spotify took — has
 * ever published the numbers behind those names, and both run a six-band equalizer, so there is
 * nothing to copy across to ten bands even in principle. Each curve here is written to the sense of
 * its own name and can be re-tuned freely without breaking anything that reads it.
 */
data class EqualizerPreset(
    val name: String,
    val bandsDb: List<Float>,
    /** CuteNovna extras this preset dials in alongside the curve, in dB. */
    val bassBoostDb: Float = 0f,
    val loudnessDb: Float = 0f,
) {
    /**
     * The preamp this curve wants, in dB.
     *
     * Derived instead of written out per preset: it is always the tallest boost pulled back down to
     * make room, so listing it twenty-two times would only be twenty-two chances to get it wrong.
     * A preset that only cuts asks for no headroom and comes out at zero — spelled out rather than
     * negating a max, which would hand storage a negative zero for every such preset.
     */
    val preampDb: Float
        get() {
            val loudest = bandsDb.maxOrNull() ?: 0f
            return if (loudest > 0f) -loudest else 0f
        }
}

/**
 * The preset list, in the order it is shown.
 *
 * Gains run left to right over 31, 62, 125, 250, 500 Hz, 1, 2, 4, 8, 16 kHz — the centres named in
 * `EQUALIZER_BAND_LABELS`.
 */
val EQUALIZER_PRESETS: List<EqualizerPreset> =
    listOf(
        preset("Plano", 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        preset("Acústico", 4f, 4f, 3f, 1f, 1.5f, 1.5f, 3f, 3.5f, 3f, 1.5f),
        preset("Refuerzo de graves", 6f, 5.5f, 4.5f, 2.5f, 0.5f, 0f, 0f, 0f, 0f, 0f),
        preset("Reducir graves", -6f, -5.5f, -4.5f, -2.5f, -0.5f, 0f, 0f, 0f, 0f, 0f),
        preset("Clásica", 4.5f, 3.5f, 3f, 2.5f, -1.5f, -1.5f, 0f, 2f, 3f, 3.5f),
        preset("Baile", 5f, 6f, 3.5f, 0f, 2f, 3f, 4f, 4f, 3f, 0f),
        preset("Profundo", 6f, 5f, 3f, 1.5f, 3f, 2f, 0.5f, -2.5f, -4f, -5f),
        preset("Electrónica", 5f, 4.5f, 1.5f, 0f, -1.5f, 2f, 1f, 1.5f, 4.5f, 5f),
        preset("Hip hop", 6f, 5f, 1.5f, 3f, -1f, -1f, 1.5f, -1f, 2f, 3f),
        preset("Jazz", 4f, 3f, 1.5f, 2f, -1.5f, -1.5f, 0f, 1.5f, 3f, 4f),
        preset("Latino", 5f, 3f, 0f, 0f, -1.5f, -1.5f, -1.5f, 0f, 3f, 5f),
        preset("Sonoridad", 6f, 5f, 0f, 0f, -2f, 0f, -1f, -5f, 5f, 1f),
        preset("Suave", -3f, -1.5f, -0.5f, 1.5f, 4f, 2.5f, 0f, -1.5f, 2f, 1f),
        preset("Piano", 3f, 2f, 0f, 2.5f, 3f, 1f, 2f, 4f, 3f, 3f),
        preset("Pop", -1.5f, -1f, 0f, 2f, 4f, 4f, 2f, 0f, -1f, -1.5f),
        preset("R&B", 5.5f, 6f, 4.5f, 1f, -2.5f, -1f, 2.5f, 3f, 3.5f, 4f),
        preset("Rock", 5f, 4f, 3f, 1.5f, -0.5f, -1f, 0.5f, 3f, 4f, 4.5f),
        preset("Bocinas pequeñas", 6f, 5f, 3.5f, 2f, 0f, -0.5f, 0f, 1.5f, 2.5f, 2f),
        preset("Voz hablada", -4f, -3.5f, -2f, 0f, 3f, 4.5f, 5f, 4f, 2f, -1f),
        preset("Refuerzo de agudos", 0f, 0f, 0f, 0f, 0f, 0f, 2.5f, 4.5f, 5.5f, 6f),
        preset("Reducir agudos", 0f, 0f, 0f, 0f, 0f, 0f, -2.5f, -4.5f, -5.5f, -6f),
        preset("Vocal", -2.5f, -3f, -2.5f, 1.5f, 4f, 4f, 3.5f, 2f, 0f, -1.5f),
        // CuteNovna presets for the two sounds Remy actually plays: heavy riddim drops want the
        // sub and the 60 Hz punch with the mids scooped and a loudness push through the limiter;
        // girly pop wants sparkle on top, present vocals and only a gentle bass lift.
        EqualizerPreset(
            name = "Electrónica / Riddim",
            bandsDb = listOf(7f, 7f, 5f, 1f, -2f, -1f, 1f, 3f, 5f, 4f),
            bassBoostDb = 6f,
            loudnessDb = 4f,
        ),
        EqualizerPreset(
            name = "Girly Pop",
            bandsDb = listOf(2f, 2.5f, 1f, 0f, 2f, 3.5f, 4f, 4.5f, 5f, 4f),
            bassBoostDb = 2f,
            loudnessDb = 3f,
        ),
    )

private fun preset(
    name: String,
    vararg bandsDb: Float,
) = EqualizerPreset(name, bandsDb.toList())

/**
 * The preset [bandsDb] currently sits on, or null once the curve has been dragged off every one.
 *
 * Read back off the curve rather than stored alongside it, so there is only one thing to keep
 * right: dragging a band drops the label to Custom by itself, and a preset re-selects itself if the
 * curve is ever put back on it. The tolerance is there because the stored gains are floats that
 * have been through text.
 */
fun equalizerPresetFor(bandsDb: List<Float>): EqualizerPreset? =
    EQUALIZER_PRESETS.firstOrNull { preset ->
        preset.bandsDb.indices.all { i -> abs(preset.bandsDb[i] - bandsDb.getOrElse(i) { 0f }) < 0.01f }
    }

/**
 * The imported AutoEq profile's label for [bandsDb], or null once the curve has moved off it.
 *
 * [stored] is the `"<label>\n<gains>"` pair written at import. Read the same way a preset is —
 * by comparing against the curve actually in force — so dragging a band drops the headphone name
 * without anything having to notice and clear it.
 */
fun autoEqLabelFor(
    stored: String,
    bandsDb: List<Float>,
): String? {
    if (stored.isBlank()) return null
    val label = stored.substringBefore('\n').takeIf { it.isNotBlank() } ?: return null
    val saved =
        stored
            .substringAfter('\n', "")
            .split(",")
            .mapNotNull { it.trim().toFloatOrNull() }
    if (saved.isEmpty()) return null
    val matches = bandsDb.indices.all { i -> abs(saved.getOrElse(i) { 0f } - bandsDb[i]) < 0.01f }
    return label.takeIf { matches }
}
