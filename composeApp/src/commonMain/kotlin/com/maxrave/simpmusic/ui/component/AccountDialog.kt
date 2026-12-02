package com.maxrave.simpmusic.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maxrave.simpmusic.account.CuteNovnaAccount
import com.maxrave.simpmusic.account.SyncReport
import com.maxrave.simpmusic.ui.theme.typo
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import simpmusic.composeapp.generated.resources.Res
import simpmusic.composeapp.generated.resources.account
import simpmusic.composeapp.generated.resources.account_close
import simpmusic.composeapp.generated.resources.account_email
import simpmusic.composeapp.generated.resources.account_email_invalid
import simpmusic.composeapp.generated.resources.account_have_account
import simpmusic.composeapp.generated.resources.account_last_sync
import simpmusic.composeapp.generated.resources.account_no_account
import simpmusic.composeapp.generated.resources.account_password
import simpmusic.composeapp.generated.resources.account_password_short
import simpmusic.composeapp.generated.resources.account_sign_in
import simpmusic.composeapp.generated.resources.account_sign_out
import simpmusic.composeapp.generated.resources.account_sign_up
import simpmusic.composeapp.generated.resources.account_signed_in_as
import simpmusic.composeapp.generated.resources.account_subtitle
import simpmusic.composeapp.generated.resources.account_sync_done
import simpmusic.composeapp.generated.resources.account_sync_now
import simpmusic.composeapp.generated.resources.account_sync_summary

/**
 * CuteNovna v1.2.0: cuenta con correo.
 *
 * Crear cuenta / iniciar sesión / cerrar sesión / sincronizar ahora. Los
 * rótulos son neutros ("Cuenta", "Correo", "Contraseña"): ningún nombre de
 * tercero en la UI. Al entrar, la app sube lo local y baja lo de la nube;
 * al salir, los datos locales se quedan donde están.
 */
@Composable
fun AccountDialog(
    account: CuteNovnaAccount,
    onDismiss: () -> Unit,
) {
    val session by account.sessionState.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSignUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<SyncReport?>(null) }
    var lastSyncMs by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    val emailInvalidText = stringResource(Res.string.account_email_invalid)
    val passwordShortText = stringResource(Res.string.account_password_short)

    LaunchedEffect(Unit) {
        account.loadSession()
        lastSyncMs = account.lastSyncAtEpochMs()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier =
                    Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(Res.string.account),
                    style = typo().titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (session == null) {
                    Text(
                        text = stringResource(Res.string.account_subtitle),
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; error = null },
                        label = { Text(stringResource(Res.string.account_email)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = null },
                        label = { Text(stringResource(Res.string.account_password)) },
                        singleLine = true,
                        visualTransformation =
                            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(if (passwordVisible) "Ocultar" else "Mostrar")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = it,
                            style = typo().bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val cleanEmail = email.trim()
                            if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                error = emailInvalidText
                                return@Button
                            }
                            if (password.length < 6) {
                                error = passwordShortText
                                return@Button
                            }
                            busy = true
                            error = null
                            scope.launch {
                                val result =
                                    if (isSignUp) account.signUp(cleanEmail, password)
                                    else account.signIn(cleanEmail, password)
                                result.onSuccess {
                                    // Al entrar: subir lo local y bajar lo de la nube.
                                    val sync = account.syncNow()
                                    sync.onSuccess { report = it }
                                    sync.onFailure { error = it.message }
                                    lastSyncMs = account.lastSyncAtEpochMs()
                                }.onFailure {
                                    error = it.message
                                }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                if (isSignUp) stringResource(Res.string.account_sign_up)
                                else stringResource(Res.string.account_sign_in),
                            )
                        }
                    }
                    TextButton(
                        onClick = { isSignUp = !isSignUp; error = null },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            if (isSignUp) stringResource(Res.string.account_have_account)
                            else stringResource(Res.string.account_no_account),
                        )
                    }
                } else {
                    val currentSession = session
                    if (currentSession != null) {
                        Text(
                            text = stringResource(Res.string.account_signed_in_as),
                            style = typo().bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentSession.email,
                            style = typo().bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (lastSyncMs > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text =
                                    stringResource(
                                        Res.string.account_last_sync,
                                        formatSyncTime(lastSyncMs),
                                    ),
                                style = typo().bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        report?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text =
                                    stringResource(
                                        Res.string.account_sync_summary,
                                        it.uploadedPlaylists,
                                        it.uploadedSongs,
                                        it.uploadedHistory,
                                        it.downloadedPlaylists,
                                        it.downloadedSongs,
                                        it.downloadedHistory,
                                    ),
                                style = typo().bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            // CuteNovna v1.2.2: si la sincronización no movió
                            // nada (todo en 0), no decir "Todo guardado" — los
                            // números ya lo dicen solos.
                            if (
                                it.uploadedPlaylists + it.uploadedSongs + it.uploadedHistory +
                                    it.downloadedPlaylists + it.downloadedSongs + it.downloadedHistory > 0
                            ) {
                                Text(
                                    text = stringResource(Res.string.account_sync_done),
                                    style = typo().bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        error?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = it,
                                style = typo().bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                busy = true
                                error = null
                                scope.launch {
                                    val sync = account.syncNow()
                                    sync.onSuccess {
                                        report = it
                                        lastSyncMs = account.lastSyncAtEpochMs()
                                    }.onFailure {
                                        error = it.message
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(stringResource(Res.string.account_sync_now))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                scope.launch {
                                    account.signOut()
                                    report = null
                                    lastSyncMs = 0L
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(Res.string.account_sign_out))
                        }
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(Res.string.account_close))
                }
            }
        }
    }
}

/** "02/12/2026 14:30" en la zona horaria del teléfono. */
private fun formatSyncTime(epochMs: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${two(dt.dayOfMonth)}/${two(dt.monthNumber)}/${dt.year} ${two(dt.hour)}:${two(dt.minute)}"
}
