package com.maxrave.simpmusic.ui.screen.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.maxrave.domain.manager.DataStoreManager
import com.maxrave.simpmusic.ui.icon.ArrowBackIosNew
import com.maxrave.simpmusic.ui.icon.GraphicEq
import com.maxrave.simpmusic.ui.icon.SimpIcons
import com.maxrave.simpmusic.ui.theme.typo
import com.maxrave.simpmusic.viewModel.SettingsViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.equalizer
import simpmusic.composeapp.generated.resources.equalizer_description
import simpmusic.composeapp.generated.resources.equalizer_off_hint
import simpmusic.composeapp.generated.resources.equalizer_on_hint
import simpmusic.composeapp.generated.resources.equalizer_presets

private val PastelPeach = Color(0xFFFFC9A3)
private val PastelLavender = Color(0xFFC9B8F0)
private val PastelMint = Color(0xFFA8E6CF)

/**
 * CuteNovna v1.3.1: pantalla propia del ecualizador.
 *
 * La pantalla de ajustes heredada quedó sin entrada visible desde v1.0.3, así que el
 * ecualizador de v1.3.0 no se podía abrir. Esta pantalla lo saca a la vista: interruptor
 * grande, presets en fila con el activo marcado y el bloque de curva/graves/sonoridad
 * ([EqualizerSection]) tal cual, con los mismos ajustes persistentes y cambios en vivo.
 */
@Composable
fun EqualizerScreen(
    navController: NavController,
    innerPadding: PaddingValues = PaddingValues(),
) {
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
            Icon(
                imageVector = SimpIcons.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(Res.string.equalizer),
                style = typo().titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        EqualizerScreenContent(modifier = Modifier.weight(1f))
    }
}

/** Contenido reutilizable: pantalla completa desde Inicio y hoja completa desde el reproductor. */
@Composable
fun EqualizerScreenContent(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val enabled by viewModel.equalizerEnabled.collectAsStateWithLifecycle()
    val bands by viewModel.equalizerBands.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.getEqualizer() }
    val activePreset = remember(bands) { equalizerPresetFor(bands) }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    ) {
        // Tarjeta de encendido con el degradado pastel del icono.
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(18.dp)) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(listOf(PastelPeach, PastelLavender, PastelMint)),
                            ),
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.equalizer),
                            style = typo().titleMedium,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text =
                                stringResource(
                                    if (enabled) Res.string.equalizer_on_hint else Res.string.equalizer_off_hint,
                                ),
                            style = typo().bodyMedium,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            // El ecualizador propio es el que trae graves/sonoridad; al
                            // encender desde aquí se asegura ese motor, nunca el del sistema.
                            if (on) viewModel.setEqualizerType(DataStoreManager.EQUALIZER_TYPE_BUILT_IN)
                            viewModel.setEqualizerEnabled(on)
                        },
                        modifier = Modifier.size(width = 64.dp, height = 40.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.equalizer_description),
                    style = typo().bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Presets en fila, con el activo marcado.
        Text(
            text = stringResource(Res.string.equalizer_presets),
            style = typo().titleSmall,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EQUALIZER_PRESETS.forEach { preset ->
                val selected = activePreset?.name == preset.name
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (!enabled) {
                            viewModel.setEqualizerType(DataStoreManager.EQUALIZER_TYPE_BUILT_IN)
                            viewModel.setEqualizerEnabled(true)
                        }
                        viewModel.applyEqualizerPreset(
                            preset.bandsDb,
                            preset.preampDb,
                            preset.bassBoostDb,
                            preset.loudnessDb,
                        )
                    },
                    label = { Text(preset.name, fontSize = 15.sp) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PastelLavender,
                            selectedLabelColor = Color(0xFF2A2140),
                        ),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // Curva de 10 bandas, preamp, refuerzo de graves, sonoridad y Restaurar.
        EqualizerSection(viewModel = viewModel)
        Spacer(Modifier.height(24.dp))
    }
}
