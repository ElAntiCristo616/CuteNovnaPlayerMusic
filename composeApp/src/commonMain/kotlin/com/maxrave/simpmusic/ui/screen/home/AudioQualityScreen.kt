package com.maxrave.simpmusic.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.common.QUALITY
import com.maxrave.simpmusic.ui.icon.ArrowBackIosNew
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.SettingsViewModel
import com.maxrave.simpmusic.viewModel.SharedViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.audio_quality
import simpmusic.composeapp.generated.resources.quality_high
import simpmusic.composeapp.generated.resources.quality_high_desc
import simpmusic.composeapp.generated.resources.quality_max
import simpmusic.composeapp.generated.resources.quality_max_desc
import simpmusic.composeapp.generated.resources.quality_now_playing
import simpmusic.composeapp.generated.resources.quality_saver
import simpmusic.composeapp.generated.resources.quality_saver_desc
import simpmusic.composeapp.generated.resources.quality_clear_cache
import simpmusic.composeapp.generated.resources.quality_clear_cache_desc
import simpmusic.composeapp.generated.resources.quality_source_note
import simpmusic.composeapp.generated.resources.quality_unknown
import kotlin.math.roundToInt

/**
 * CuteNovna v1.3.3: selector de calidad de audio.
 *
 * El ajuste heredado de calidad vivía en la pantalla de ajustes sin entrada visible y su
 * valor por defecto era el más bajo (66 kbps). Esta pantalla lo saca a la vista desde
 * Inicio, junto al ecualizador, sin poner nada sobre el reproductor: el indicador de la
 * calidad real que suena vive aquí dentro, no flotando sobre ninguna pantalla.
 *
 * Las tres opciones escriben las mismas etiquetas persistentes de siempre ([QUALITY]),
 * así que la selección de stream y los ajustes heredados quedan de acuerdo.
 */
@Composable
fun AudioQualityScreen(
    navController: NavController,
    innerPadding: PaddingValues = PaddingValues(),
    viewModel: SettingsViewModel = koinViewModel(),
    sharedViewModel: SharedViewModel = koinInject(),
) {
    val quality by viewModel.quality.collectAsStateWithLifecycle()
    val format by sharedViewModel.format.collectAsState(initial = null)
    LaunchedEffect(Unit) { viewModel.getQuality() }

    // Máxima = High Opus 256 (con su gemelo AAC y el mejor disponible como respaldo en
    // StreamRepository), Alta = Medium 129, Ahorro = Low 66.
    val options =
        listOf(
            Triple(QUALITY.items[2].toString(), Res.string.quality_max, Res.string.quality_max_desc),
            Triple(QUALITY.items[1].toString(), Res.string.quality_high, Res.string.quality_high_desc),
            Triple(QUALITY.items[0].toString(), Res.string.quality_saver, Res.string.quality_saver_desc),
        )
    // High AAC guardado desde los ajustes heredados también es calidad máxima.
    val selected =
        if (quality == QUALITY.items[3].toString()) QUALITY.items[2].toString() else quality

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { navController.navigateUp() }) {
                Icon(
                    imageVector = SimpIcons.ArrowBackIosNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.size(2.dp))
            Text(
                text = stringResource(Res.string.audio_quality),
                style = typo().titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            options.forEach { (label, titleRes, descRes) ->
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { viewModel.changeQuality(label) },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == label,
                            onClick = { viewModel.changeQuality(label) },
                        )
                        Column(Modifier.padding(start = 4.dp)) {
                            Text(
                                text = stringResource(titleRes),
                                style = typo().titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = typo().bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            // Indicador de la calidad real que suena, solo dentro de esta pantalla.
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(Res.string.quality_now_playing),
                        style = typo().titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val bitrate = format?.bitrate?.takeIf { it > 0 }
                    val sampleRate = format?.sampleRate?.takeIf { it > 0 }
                    Text(
                        text =
                            if (bitrate != null) {
                                buildString {
                                    append("${(bitrate / 1000.0).roundToInt()} kbps")
                                    if (sampleRate != null) {
                                        append(" · ${sampleRate / 1000} kHz")
                                    }
                                    format?.codecs?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                                }
                            } else {
                                stringResource(Res.string.quality_unknown)
                            },
                        style = typo().bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            // CuteNovna v1.3.4: el caché del reproductor se guarda por canción, sin
            // calidad en la clave, así que lo escuchado a 66 kbps sigue sonando bajo
            // aunque se elija Calidad máxima. Botón para borrar solo ese caché;
            // clearPlayerCache no toca descargas (caché aparte) ni la biblioteca.
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(Res.string.quality_clear_cache_desc),
                        style = typo().bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(12.dp))
                    Button(
                        onClick = { viewModel.clearPlayerCache() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.quality_clear_cache))
                    }
                }
            }
            Text(
                text = stringResource(Res.string.quality_source_note),
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}
