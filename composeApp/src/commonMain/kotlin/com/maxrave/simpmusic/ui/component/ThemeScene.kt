package com.maxrave.simpmusic.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import com.maxrave.simpmusic.ui.theme.CuteNovnaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.theme_bg_atardecer
import simpmusic.composeapp.generated.resources.theme_bg_aurora
import simpmusic.composeapp.generated.resources.theme_bg_bosque
import simpmusic.composeapp.generated.resources.theme_bg_claro
import simpmusic.composeapp.generated.resources.theme_bg_desierto
import simpmusic.composeapp.generated.resources.theme_bg_dulce
import simpmusic.composeapp.generated.resources.theme_bg_fuego
import simpmusic.composeapp.generated.resources.theme_bg_galaxia
import simpmusic.composeapp.generated.resources.theme_bg_invierno
import simpmusic.composeapp.generated.resources.theme_bg_jardin
import simpmusic.composeapp.generated.resources.theme_bg_lluvia
import simpmusic.composeapp.generated.resources.theme_bg_navidad
import simpmusic.composeapp.generated.resources.theme_bg_neon
import simpmusic.composeapp.generated.resources.theme_bg_oceano
import simpmusic.composeapp.generated.resources.theme_bg_otono
import simpmusic.composeapp.generated.resources.theme_bg_sakura

/**
 * CuteNovna v1.2.0: escenas vivas de los temas.
 *
 * Cada tema es una escena: foto de fondo casi opaca (alfa ~235) + sus propias
 * partículas ambientales + sus propias criaturas vivas (peces, tortuga y un
 * submarino que cruza el océano; mariposas en el jardín; una bola de maleza
 * que rueda por el desierto; dulces flotando; pájaros al atardecer...).
 *
 * Todo va DETRÁS del contenido: el fondo se dibuja primero en la caja raíz
 * de la app y nada de lo animado tapa la navegación ni el texto. El velo
 * vertical oscurece (o aclara, en Claro) la foto justo lo necesario para que
 * el texto se lea, sin esconder la escena.
 */

/** Foto de fondo de cada tema (9:16, 720 px). */
fun sceneBackgroundFor(theme: CuteNovnaTheme): DrawableResource =
    when (theme.id) {
        CuteNovnaTheme.NAVIDAD.id -> Res.drawable.theme_bg_navidad
        CuteNovnaTheme.INVIERNO.id -> Res.drawable.theme_bg_invierno
        CuteNovnaTheme.SAKURA.id -> Res.drawable.theme_bg_sakura
        CuteNovnaTheme.FUEGO.id -> Res.drawable.theme_bg_fuego
        CuteNovnaTheme.OCEANO.id -> Res.drawable.theme_bg_oceano
        CuteNovnaTheme.GALAXIA.id -> Res.drawable.theme_bg_galaxia
        CuteNovnaTheme.BOSQUE.id -> Res.drawable.theme_bg_bosque
        CuteNovnaTheme.ATARDECER.id -> Res.drawable.theme_bg_atardecer
        CuteNovnaTheme.NEON.id -> Res.drawable.theme_bg_neon
        CuteNovnaTheme.OTONO.id -> Res.drawable.theme_bg_otono
        CuteNovnaTheme.DULCE.id -> Res.drawable.theme_bg_dulce
        CuteNovnaTheme.LLUVIA.id -> Res.drawable.theme_bg_lluvia
        CuteNovnaTheme.CLARO.id -> Res.drawable.theme_bg_claro
        CuteNovnaTheme.DESIERTO.id -> Res.drawable.theme_bg_desierto
        CuteNovnaTheme.AURORA.id -> Res.drawable.theme_bg_aurora
        CuteNovnaTheme.JARDIN.id -> Res.drawable.theme_bg_jardin
        else -> Res.drawable.theme_bg_navidad
    }

@Composable
fun ThemeSceneBackground(
    theme: CuteNovnaTheme,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Foto casi opaca: 0.92 ≈ alfa 235.
        Image(
            painter = painterResource(sceneBackgroundFor(theme)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.92f,
            modifier = Modifier.fillMaxSize(),
        )
        // Velo: más oscuro arriba (barra) y abajo (mini reproductor), leve al centro.
        Box(
            modifier =
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            theme.palette.background.copy(alpha = 0.42f),
                            theme.palette.background.copy(alpha = 0.10f),
                            theme.palette.background.copy(alpha = 0.38f),
                        ),
                    ),
                ),
        )
        // Partículas ambientales del tema (nieve, pétalos, brasas...), detrás del contenido.
        ThemeParticlesOverlay(theme = theme, modifier = Modifier.fillMaxSize())
        // Criaturas vivas propias de cada mundo.
        ThemeCreatures(theme = theme, modifier = Modifier.fillMaxSize())
    }
}

private enum class CreatureKind {
    FISH,
    TURTLE,
    SUBMARINE,
    BUTTERFLY,
    TUMBLEWEED,
    BIRD,
    FIREFLY,
    SHOOTING_STAR,
    CLOUD,
    SMOKE,
    CANDY_FLOAT,
    NEBULA,
    AURORA_RIBBON,
    SUN_GLOW,
    LEAF_BIG,
    STREAK,
    LIGHTNING,
}

private data class CreatureSpec(
    val kind: CreatureKind,
    val count: Int,
    val yMin: Float,
    val yMax: Float,
    val sizeMin: Float,
    val sizeMax: Float,
    /** Cruces de pantalla por bucle de 120 s (continuos) o periodo en segundos (periódicos). */
    val speedMin: Float,
    val speedMax: Float,
    val periodSec: Float = 0f,
    val colors: List<Color>,
    /** Posición horizontal fija (0..1) cuando el elemento va en un sitio concreto. */
    val xFixed: Float? = null,
)

private data class Creature(
    val kind: CreatureKind,
    val yBase: Float,
    val xBase: Float,
    val size: Float,
    val speed: Float,
    val phase: Float,
    val color: Color,
    val flip: Boolean,
    val periodSec: Float,
    val xFixed: Float? = null,
)

/** Las criaturas vivas de cada mundo. Navidad vive de su nieve + sus luces y adornos. */
private fun sceneCreaturesFor(theme: CuteNovnaTheme): List<CreatureSpec> =
    when (theme.id) {
        CuteNovnaTheme.NAVIDAD.id -> emptyList()
        CuteNovnaTheme.INVIERNO.id ->
            listOf(
                CreatureSpec(CreatureKind.AURORA_RIBBON, 1, 0.02f, 0.10f, 0.10f, 0.14f, 0.3f, 0.5f, colors = listOf(Color(0xFF7FE3D8))),
            )
        CuteNovnaTheme.SAKURA.id ->
            listOf(
                CreatureSpec(CreatureKind.BUTTERFLY, 2, 0.15f, 0.55f, 0.035f, 0.05f, 0.4f, 0.7f, colors = listOf(Color(0xFFFF8FB3), Color(0xFFFFD6E0))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.06f, 0.06f, 0.28f, 0.28f, 0.2f, 0.2f, colors = listOf(Color(0xFFFFF1A8)), xFixed = 0.80f),
            )
        CuteNovnaTheme.FUEGO.id ->
            listOf(
                CreatureSpec(CreatureKind.SMOKE, 3, 0.55f, 0.85f, 0.05f, 0.09f, 0.4f, 0.7f, colors = listOf(Color(0xFF8A8A8A))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.86f, 0.86f, 0.45f, 0.45f, 0.2f, 0.2f, colors = listOf(Color(0xFFFF6B35)), xFixed = 0.50f),
            )
        CuteNovnaTheme.OCEANO.id ->
            listOf(
                CreatureSpec(CreatureKind.FISH, 6, 0.15f, 0.75f, 0.05f, 0.10f, 1.2f, 2.2f, colors = listOf(Color(0xFFFF9F43), Color(0xFF4CC9F0), Color(0xFFFFD166), Color(0xFFFF6B9D))),
                CreatureSpec(CreatureKind.TURTLE, 1, 0.35f, 0.6f, 0.11f, 0.13f, 0.5f, 0.6f, colors = listOf(Color(0xFF5E9B4D))),
                CreatureSpec(CreatureKind.SUBMARINE, 1, 0.45f, 0.6f, 0.20f, 0.22f, 0f, 0f, periodSec = 36f, colors = listOf(Color(0xFF5A6B7A))),
            )
        CuteNovnaTheme.GALAXIA.id ->
            listOf(
                CreatureSpec(CreatureKind.SHOOTING_STAR, 2, 0.05f, 0.35f, 0.10f, 0.14f, 0f, 0f, periodSec = 26f, colors = listOf(Color(0xFFFFFFFF))),
                CreatureSpec(CreatureKind.NEBULA, 1, 0.55f, 0.7f, 0.35f, 0.45f, 0.2f, 0.3f, colors = listOf(Color(0xFF7B4DFF))),
            )
        CuteNovnaTheme.BOSQUE.id ->
            listOf(
                CreatureSpec(CreatureKind.FIREFLY, 8, 0.25f, 0.8f, 0.008f, 0.014f, 0.3f, 0.6f, colors = listOf(Color(0xFFD6FF7F), Color(0xFFFFE9B8))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.04f, 0.04f, 0.30f, 0.30f, 0.2f, 0.2f, colors = listOf(Color(0xFFFFE9B8)), xFixed = 0.50f),
            )
        CuteNovnaTheme.ATARDECER.id ->
            listOf(
                CreatureSpec(CreatureKind.BIRD, 3, 0.12f, 0.3f, 0.05f, 0.08f, 0f, 0f, periodSec = 28f, colors = listOf(Color(0xFF2A1A12))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.55f, 0.55f, 0.34f, 0.34f, 0.2f, 0.2f, colors = listOf(Color(0xFFFFB347)), xFixed = 0.50f),
            )
        CuteNovnaTheme.NEON.id ->
            listOf(
                CreatureSpec(CreatureKind.STREAK, 3, 0.2f, 0.8f, 0.16f, 0.28f, 0.6f, 1.1f, colors = listOf(Color(0xFFFF2E97), Color(0xFF00E5FF), Color(0xFFB967FF))),
            )
        CuteNovnaTheme.OTONO.id ->
            listOf(
                CreatureSpec(CreatureKind.LEAF_BIG, 2, 0.1f, 0.4f, 0.03f, 0.05f, 0.3f, 0.5f, colors = listOf(Color(0xFFE67E22), Color(0xFFD9A441))),
                CreatureSpec(CreatureKind.BIRD, 1, 0.10f, 0.18f, 0.05f, 0.06f, 0f, 0f, periodSec = 34f, colors = listOf(Color(0xFF2A1A12))),
            )
        CuteNovnaTheme.DULCE.id ->
            listOf(
                CreatureSpec(CreatureKind.CANDY_FLOAT, 4, 0.15f, 0.7f, 0.045f, 0.07f, 0.35f, 0.6f, colors = listOf(Color(0xFFFF6B9D), Color(0xFFB388FF), Color(0xFFFFF1A8), Color(0xFF7FE3D8))),
            )
        CuteNovnaTheme.LLUVIA.id ->
            listOf(
                CreatureSpec(CreatureKind.CLOUD, 2, 0.02f, 0.10f, 0.30f, 0.42f, 0.25f, 0.4f, colors = listOf(Color(0xFF3A4A5A))),
                CreatureSpec(CreatureKind.LIGHTNING, 1, 0f, 0f, 0f, 0f, 0f, 0f, periodSec = 45f, colors = listOf(Color(0xFFCFE8FF))),
            )
        CuteNovnaTheme.CLARO.id ->
            listOf(
                CreatureSpec(CreatureKind.CLOUD, 3, 0.06f, 0.22f, 0.22f, 0.34f, 0.3f, 0.5f, colors = listOf(Color(0xFFFFFFFF))),
                CreatureSpec(CreatureKind.BIRD, 1, 0.14f, 0.22f, 0.05f, 0.06f, 0f, 0f, periodSec = 40f, colors = listOf(Color(0xFF5A6B7A))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.05f, 0.05f, 0.26f, 0.26f, 0.2f, 0.2f, colors = listOf(Color(0xFFFFE9B8)), xFixed = 0.80f),
            )
        CuteNovnaTheme.DESIERTO.id ->
            listOf(
                CreatureSpec(CreatureKind.TUMBLEWEED, 1, 0.86f, 0.90f, 0.07f, 0.09f, 0f, 0f, periodSec = 26f, colors = listOf(Color(0xFFC9A86A))),
                CreatureSpec(CreatureKind.SUN_GLOW, 1, 0.10f, 0.10f, 0.30f, 0.30f, 0.2f, 0.2f, colors = listOf(Color(0xFFFFD27F)), xFixed = 0.80f),
            )
        CuteNovnaTheme.AURORA.id ->
            listOf(
                CreatureSpec(CreatureKind.AURORA_RIBBON, 2, 0.02f, 0.12f, 0.10f, 0.16f, 0.25f, 0.45f, colors = listOf(Color(0xFF4ADE9E), Color(0xFF7FE3D8))),
                CreatureSpec(CreatureKind.SHOOTING_STAR, 1, 0.05f, 0.25f, 0.10f, 0.12f, 0f, 0f, periodSec = 30f, colors = listOf(Color(0xFFFFFFFF))),
            )
        CuteNovnaTheme.JARDIN.id ->
            listOf(
                CreatureSpec(CreatureKind.BUTTERFLY, 3, 0.15f, 0.6f, 0.03f, 0.05f, 0.4f, 0.8f, colors = listOf(Color(0xFFFF8FB3), Color(0xFFFFD166), Color(0xFFB388FF))),
                CreatureSpec(CreatureKind.FIREFLY, 4, 0.4f, 0.8f, 0.008f, 0.013f, 0.3f, 0.6f, colors = listOf(Color(0xFFD6FF7F))),
            )
        else -> emptyList()
    }

@Composable
private fun ThemeCreatures(
    theme: CuteNovnaTheme,
    modifier: Modifier = Modifier,
) {
    val creatures =
        remember(theme.id) {
            sceneCreaturesFor(theme).flatMap { spec ->
                List(spec.count) {
                    Creature(
                        kind = spec.kind,
                        yBase = spec.yMin + Random.nextFloat() * (spec.yMax - spec.yMin),
                        xBase = spec.xFixed ?: Random.nextFloat(),
                        size = spec.sizeMin + Random.nextFloat() * (spec.sizeMax - spec.sizeMin),
                        speed = spec.speedMin + Random.nextFloat() * (spec.speedMax - spec.speedMin),
                        phase = Random.nextFloat(),
                        color = spec.colors.random(),
                        flip = Random.nextBoolean(),
                        periodSec = spec.periodSec,
                        xFixed = spec.xFixed,
                    )
                }
            }
        }
    if (creatures.isEmpty()) return
    val transition = rememberInfiniteTransition(label = "cutenovna-creatures")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(120_000, easing = LinearEasing)),
        label = "cutenovna-creatures-time",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val timeSec = time * 120f
        val tau = (2 * PI).toFloat()
        for (c in creatures) {
            val r = c.size * width
            when (c.kind) {
                CreatureKind.FISH, CreatureKind.TURTLE, CreatureKind.CLOUD, CreatureKind.STREAK, CreatureKind.NEBULA -> {
                    // Cruzan la pantalla de lado a lado y vuelven a aparecer.
                    val progress = (time * c.speed + c.phase) % 1f
                    val x =
                        if (c.flip) {
                            (1.15f - progress * 1.3f) * width
                        } else {
                            (progress * 1.3f - 0.15f) * width
                        }
                    val y = c.yBase * height + sin(timeSec * 0.5f + c.phase * tau) * height * 0.02f
                    val dir = if (c.flip) -1f else 1f
                    when (c.kind) {
                        CreatureKind.FISH -> drawFish(Offset(x, y), r, c.color, dir, timeSec + c.phase * tau)
                        CreatureKind.TURTLE -> drawTurtle(Offset(x, y), r, c.color, dir)
                        CreatureKind.CLOUD -> drawCloud(Offset(x, y), r, c.color)
                        CreatureKind.STREAK -> drawStreak(Offset(x, y), r, c.color, timeSec)
                        CreatureKind.NEBULA -> drawNebula(Offset(x, y), r, c.color)
                        else -> Unit
                    }
                }
                CreatureKind.SMOKE, CreatureKind.CANDY_FLOAT, CreatureKind.LEAF_BIG -> {
                    // Suben (humo, dulces) o caen (hojas grandes) con balanceo.
                    val progress = (time * c.speed + c.phase) % 1f
                    val y =
                        when (c.kind) {
                            CreatureKind.LEAF_BIG -> progress * height
                            else -> (1f - progress) * height
                        }
                    val x = (c.xBase * width + sin(progress * tau * 2f + c.phase * tau) * width * 0.05f).coerceIn(0f, width)
                    when (c.kind) {
                        CreatureKind.SMOKE -> drawSmoke(Offset(x, y), r, progress)
                        CreatureKind.CANDY_FLOAT -> drawCandyFloat(Offset(x, y), r, c.color, progress * 360f)
                        CreatureKind.LEAF_BIG -> drawLeaf(Offset(x, y), r, c.color, progress * tau)
                        else -> Unit
                    }
                }
                CreatureKind.BUTTERFLY, CreatureKind.FIREFLY -> {
                    // Deambulan por su zona con vaivén.
                    val angle = timeSec * 0.35f + c.phase * tau
                    val x = (c.xBase * width + sin(angle) * width * 0.12f).coerceIn(0f, width)
                    val y = (c.yBase * height + cos(angle * 0.7f) * height * 0.06f).coerceIn(0f, height)
                    when (c.kind) {
                        CreatureKind.BUTTERFLY -> drawButterfly(Offset(x, y), r, c.color, angle)
                        CreatureKind.FIREFLY -> {
                            val glow = 0.5f + 0.5f * sin(angle * 3f)
                            drawCircle(color = c.color, radius = r * 3f, center = Offset(x, y), alpha = 0.12f * glow)
                            drawCircle(color = c.color, radius = r, center = Offset(x, y), alpha = 0.55f + 0.45f * glow)
                        }
                        else -> Unit
                    }
                }
                CreatureKind.SUBMARINE, CreatureKind.TUMBLEWEED, CreatureKind.BIRD, CreatureKind.SHOOTING_STAR -> {
                    // Periódicos: cruzan y desaparecen un rato, luego vuelven.
                    val period = c.periodSec.coerceAtLeast(10f)
                    val t = (timeSec + c.phase * period) % period
                    val crossSec = 14f
                    if (t < crossSec) {
                        val p = t / crossSec
                        val x = (-0.2f + p * 1.4f) * width
                        val y = c.yBase * height
                        when (c.kind) {
                            CreatureKind.SUBMARINE -> drawSubmarine(Offset(x, y), r, c.color, t)
                            CreatureKind.TUMBLEWEED -> drawTumbleweed(Offset(x, y), r, c.color, p * 720f)
                            CreatureKind.BIRD -> drawBird(Offset(x, y), r, c.color, t)
                            CreatureKind.SHOOTING_STAR -> drawShootingStar(Offset(x, y), r, c.color, p)
                            else -> Unit
                        }
                    }
                }
                CreatureKind.AURORA_RIBBON -> {
                    val shift = sin(timeSec * 0.08f + c.phase * tau) * width * 0.05f
                    drawAuroraRibbon(c.yBase * height, r, c.color, shift, timeSec + c.phase * tau)
                }
                CreatureKind.SUN_GLOW -> {
                    val breathe = 0.10f + 0.04f * sin(timeSec * 0.4f + c.phase * tau)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(c.color.copy(alpha = breathe + 0.10f), c.color.copy(alpha = 0f)), center = Offset(c.xBase * width, c.yBase * height), radius = r * 2.2f),
                        radius = r * 2.2f,
                        center = Offset(c.xBase * width, c.yBase * height),
                    )
                }
                CreatureKind.LIGHTNING -> {
                    // Destello muy suave cada cierto tiempo: apenas un parpadeo.
                    val period = c.periodSec.coerceAtLeast(20f)
                    val t = (timeSec + c.phase * period) % period
                    if (t < 0.8f) {
                        val a = 0.05f * sin(PI.toFloat() * t / 0.8f)
                        drawRect(color = c.color, alpha = a, size = size)
                    }
                }
            }
        }
    }
}

/** Pez: cuerpo ovalado + cola triangular + ojo. `dir` = 1 nada a la derecha, -1 a la izquierda. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFish(
    center: Offset,
    r: Float,
    color: Color,
    dir: Float,
    wiggle: Float,
) {
    val bodyW = r * 2.2f
    val bodyH = r * 1.1f
    val tailPath =
        Path().apply {
            moveTo(center.x - dir * bodyW * 0.45f, center.y)
            lineTo(center.x - dir * bodyW * 0.95f, center.y - bodyH * 0.55f + sin(wiggle * 3f) * r * 0.15f)
            lineTo(center.x - dir * bodyW * 0.95f, center.y + bodyH * 0.55f + sin(wiggle * 3f) * r * 0.15f)
            close()
        }
    drawPath(tailPath, color)
    drawOval(color, Offset(center.x - bodyW / 2f, center.y - bodyH / 2f), Size(bodyW, bodyH))
    drawCircle(Color.White, radius = r * 0.12f, center = Offset(center.x + dir * bodyW * 0.28f, center.y - bodyH * 0.15f))
}

/** Tortuga marina: caparazón + cabeza + aletas, despacio. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTurtle(
    center: Offset,
    r: Float,
    color: Color,
    dir: Float,
) {
    val w = r * 2.4f
    val h = r * 1.3f
    drawOval(color, Offset(center.x - w / 2f, center.y - h / 2f), Size(w, h))
    drawOval(color.copy(alpha = 0.5f), Offset(center.x - w * 0.32f, center.y - h * 0.32f), Size(w * 0.64f, h * 0.64f))
    drawCircle(color, radius = r * 0.35f, center = Offset(center.x + dir * w * 0.55f, center.y - h * 0.1f))
    drawOval(color, Offset(center.x - w * 0.3f, center.y - h * 0.75f), Size(w * 0.25f, h * 0.5f))
    drawOval(color, Offset(center.x + w * 0.1f, center.y - h * 0.75f), Size(w * 0.25f, h * 0.5f))
    drawOval(color, Offset(center.x - w * 0.3f, center.y + h * 0.25f), Size(w * 0.25f, h * 0.5f))
    drawOval(color, Offset(center.x + w * 0.1f, center.y + h * 0.25f), Size(w * 0.25f, h * 0.5f))
}

/** Submarino: casco redondeado + torre + escotillas + burbujas detrás. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSubmarine(
    center: Offset,
    r: Float,
    color: Color,
    t: Float,
) {
    val len = r * 2f
    val h = r * 0.55f
    drawRoundRect(color, Offset(center.x - len / 2f, center.y - h / 2f), Size(len, h), CornerRadius(h / 2f, h / 2f))
    drawRoundRect(color, Offset(center.x - len * 0.12f, center.y - h * 1.15f), Size(len * 0.24f, h * 0.7f), CornerRadius(h * 0.2f, h * 0.2f))
    drawLine(Color(0xFF1E3A2C), Offset(center.x - len * 0.02f, center.y - h * 1.15f), Offset(center.x - len * 0.02f, center.y - h * 1.5f), strokeWidth = 2f)
    for (i in 0 until 3) {
        drawCircle(Color(0xFFBFE9FF), radius = h * 0.16f, center = Offset(center.x - len * 0.22f + i * len * 0.22f, center.y))
    }
    // Burbujas que suben detrás del submarino.
    for (i in 0 until 3) {
        val bt = ((t * 0.5f + i * 0.33f) % 1f)
        drawCircle(
            color = Color(0xFFBFE9FF),
            radius = 2.5f + i * 1.2f,
            center = Offset(center.x - len * 0.55f - i * 8f, center.y - h * 0.6f - bt * 26f),
            alpha = 0.55f * (1f - bt),
        )
    }
}

/** Mariposa: dos alas que aletean + cuerpo. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawButterfly(
    center: Offset,
    r: Float,
    color: Color,
    angle: Float,
) {
    val flap = 0.35f + 0.65f * kotlin.math.abs(sin(angle * 4f))
    drawOval(color, Offset(center.x - r * 2.1f * flap, center.y - r), Size(r * 1.9f * flap, r * 2f))
    drawOval(color, Offset(center.x + r * 0.2f, center.y - r), Size(r * 1.9f * flap, r * 2f))
    drawOval(color.copy(alpha = 0.7f), Offset(center.x - r * 1.7f * flap, center.y + r * 0.4f), Size(r * 1.5f * flap, r * 1.4f))
    drawOval(color.copy(alpha = 0.7f), Offset(center.x + r * 0.2f, center.y + r * 0.4f), Size(r * 1.5f * flap, r * 1.4f))
    drawLine(Color(0xFF2A1A12), Offset(center.x, center.y - r * 1.2f), Offset(center.x, center.y + r * 1.2f), strokeWidth = 2f)
}

/** Bola de maleza rodando: círculo de trazos cruzados que gira. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTumbleweed(
    center: Offset,
    r: Float,
    color: Color,
    rotation: Float,
) {
    rotate(rotation, center) {
        drawCircle(color, radius = r, center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        drawCircle(color, radius = r * 0.65f, center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
        drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = 1.5f)
        drawLine(color, Offset(center.x, center.y - r), Offset(center.x, center.y + r), strokeWidth = 1.5f)
        drawLine(color, Offset(center.x - r * 0.7f, center.y - r * 0.7f), Offset(center.x + r * 0.7f, center.y + r * 0.7f), strokeWidth = 1.5f)
        drawLine(color, Offset(center.x + r * 0.7f, center.y - r * 0.7f), Offset(center.x - r * 0.7f, center.y + r * 0.7f), strokeWidth = 1.5f)
    }
}

/** Pájaro en silueta: dos alas en arco que aletean. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBird(
    center: Offset,
    r: Float,
    color: Color,
    t: Float,
) {
    val flap = sin(t * 6f) * r * 0.5f
    val leftWing =
        Path().apply {
            moveTo(center.x - r * 1.6f, center.y - flap * 0.4f)
            quadraticTo(center.x - r * 0.8f, center.y + r * 0.5f + flap, center.x, center.y)
        }
    val rightWing =
        Path().apply {
            moveTo(center.x + r * 1.6f, center.y - flap * 0.4f)
            quadraticTo(center.x + r * 0.8f, center.y + r * 0.5f + flap, center.x, center.y)
        }
    drawPath(leftWing, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f))
    drawPath(rightWing, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f))
}

/** Estrella fugaz: trazo con cola que se desvanece en diagonal. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShootingStar(
    center: Offset,
    r: Float,
    color: Color,
    p: Float,
) {
    val fade = if (p < 0.15f) p / 0.15f else if (p > 0.7f) (1f - p) / 0.3f else 1f
    val len = r * 3f
    for (i in 0 until 3) {
        val a = fade * (1f - i * 0.3f)
        drawLine(
            color = color,
            start = Offset(center.x - i * len * 0.22f, center.y + i * len * 0.13f),
            end = Offset(center.x - (i + 1) * len * 0.22f, center.y + (i + 1) * len * 0.13f),
            strokeWidth = (3f - i).coerceAtLeast(1f),
            alpha = a.coerceIn(0f, 1f),
        )
    }
    drawCircle(color, radius = 3f, center = center, alpha = fade)
}

/** Nube: varios círculos superpuestos, translúcida. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloud(
    center: Offset,
    r: Float,
    color: Color,
) {
    drawCircle(color, radius = r * 0.45f, center = Offset(center.x - r * 0.5f, center.y + r * 0.1f), alpha = 0.14f)
    drawCircle(color, radius = r * 0.6f, center = Offset(center.x, center.y - r * 0.15f), alpha = 0.14f)
    drawCircle(color, radius = r * 0.5f, center = Offset(center.x + r * 0.55f, center.y + r * 0.1f), alpha = 0.14f)
    drawCircle(color, radius = r * 0.4f, center = Offset(center.x + r * 0.1f, center.y + r * 0.2f), alpha = 0.12f)
}

/** Humo: círculos grises que crecen y se desvanecen al subir. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoke(
    center: Offset,
    r: Float,
    progress: Float,
) {
    val a = 0.16f * (1f - progress)
    drawCircle(Color(0xFF9A9A9A), radius = r * (0.6f + progress), center = center, alpha = a)
    drawCircle(Color(0xFF7A7A7A), radius = r * (0.4f + progress * 0.7f), center = Offset(center.x + r * 0.3f, center.y - r * 0.4f), alpha = a * 0.8f)
}

/** Dulce flotando: caramelo envuelto que gira despacio. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCandyFloat(
    center: Offset,
    r: Float,
    color: Color,
    rotation: Float,
) {
    rotate(rotation, center) {
        val candyPath =
            Path().apply {
                moveTo(center.x - r * 1.6f, center.y)
                lineTo(center.x - r * 0.9f, center.y - r * 0.6f)
                lineTo(center.x + r * 0.9f, center.y - r * 0.6f)
                lineTo(center.x + r * 1.6f, center.y)
                lineTo(center.x + r * 0.9f, center.y + r * 0.6f)
                lineTo(center.x - r * 0.9f, center.y + r * 0.6f)
                close()
            }
        drawPath(candyPath, color, alpha = 0.85f)
        drawCircle(Color.White, radius = r * 0.18f, center = Offset(center.x - r * 0.3f, center.y - r * 0.2f), alpha = 0.6f)
    }
}

/** Hoja grande cayendo con balanceo. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLeaf(
    center: Offset,
    r: Float,
    color: Color,
    angle: Float,
) {
    rotate(sin(angle) * 30f, center) {
        drawOval(color, Offset(center.x - r, center.y - r * 0.6f), Size(r * 2f, r * 1.2f), alpha = 0.9f)
        drawLine(color, Offset(center.x, center.y + r * 0.6f), Offset(center.x + r * 0.7f, center.y + r * 1.1f), strokeWidth = 2f)
    }
}

/** Nebulosa: mancha suave que se mueve despacio. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNebula(
    center: Offset,
    r: Float,
    color: Color,
) {
    drawCircle(color, radius = r, center = center, alpha = 0.10f)
    drawCircle(color.copy(alpha = 0.6f), radius = r * 0.55f, center = Offset(center.x + r * 0.2f, center.y - r * 0.1f), alpha = 0.08f)
}

/** Cinta de aurora: banda ondulada con degradado vertical. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAuroraRibbon(
    topY: Float,
    height: Float,
    color: Color,
    shift: Float,
    time: Float,
) {
    val width = size.width
    val path =
        Path().apply {
            moveTo(0f, topY)
            var x = 0f
            while (x <= width) {
                val y = topY + sin(x / width * 6.2832f * 1.5f + time * 0.3f) * height * 0.25f + shift * 0.2f
                lineTo(x, y)
                x += width / 24f
            }
            var xb = width
            while (xb >= 0f) {
                val y = topY + height + sin(xb / width * 6.2832f * 1.5f + time * 0.3f + 1f) * height * 0.25f + shift * 0.2f
                lineTo(xb, y)
                xb -= width / 24f
            }
            close()
        }
    drawPath(
        path,
        Brush.verticalGradient(
            listOf(color.copy(alpha = 0.16f), color.copy(alpha = 0.05f), Color.Transparent),
            startY = topY,
            endY = topY + height * 1.4f,
        ),
    )
}

/** Estela neón: línea horizontal brillante con halo, a la deriva. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStreak(
    center: Offset,
    r: Float,
    color: Color,
    timeSec: Float,
) {
    val pulse = 0.5f + 0.5f * sin(timeSec * 2f + center.y)
    drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = 8f, alpha = 0.10f * pulse)
    drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = 2.5f, alpha = 0.55f * pulse)
}
