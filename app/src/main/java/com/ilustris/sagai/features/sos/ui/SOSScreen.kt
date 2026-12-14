package com.ilustris.sagai.features.sos.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ilustris.sagai.BuildConfig
import com.ilustris.sagai.R
import com.ilustris.sagai.core.permissions.PermissionService
import com.ilustris.sagai.features.sos.presentation.SOSViewModel

@Composable
fun SOSScreen(
    errorMessage: String,
    isDatabaseError: Boolean,
    exceptionClass: String,
    viewModel: SOSViewModel,
    onRestart: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var showConfirmDialog by remember { mutableStateOf(false) }

    val exportLauncher =
        PermissionService.rememberDatabaseExportLauncher { uri ->
            uri?.let { viewModel.exportDatabase(it) }
        }

    LaunchedEffect(Unit) {
        if (isDatabaseError) {
            viewModel.loadBackups()
        }
    }

    LaunchedEffect(state.recoverySuccess) {
        if (state.recoverySuccess) {
            onRestart()
        }
    }

    fun restartApp() {
        if (isDatabaseError) {
            showConfirmDialog = true
        } else {
            onRestart()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize(),
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxSize()
                    .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_spark),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(50.dp),
            )

            Text(
                text = stringResource(R.string.unexpected_error),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(16.dp),
            )

            if (BuildConfig.DEBUG) {
                Text(
                    text = exceptionClass,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier =
                        Modifier
                            .background(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.shapes.medium,
                            ).padding(32.dp),
                )
            }

            Text(
                text = stringResource(R.string.sos_recovery_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )

            if (BuildConfig.DEBUG) {
                Text(
                    errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceContainer,
                                MaterialTheme.shapes.large,
                            ),
                )
            }

            TextButton(
                onClick = {
                    restartApp()
                },
                modifier =
                    Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
            ) {
                Text(
                    stringResource(R.string.continue_text),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (BuildConfig.DEBUG) {
                TextButton(
                    onClick = {
                        exportLauncher.launch("sagai_sos_database_backup.db")
                    },
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_restore),
                        contentDescription = null,
                        modifier = Modifier.padding(horizontal = 8.dp).size(24.dp),
                    )
                    Text(
                        stringResource(R.string.export_database_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            icon = {
                AnimatedContent(state.isLoading) {
                    if (it) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(40.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_spark),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            },
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(stringResource(R.string.sos_restore_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.sos_restore_dialog_message))

                    state.error?.let {
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.sos_restore_failed, it),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.restoreFullDatabase(state.dbBackups.first())
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.restore_sagas))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showConfirmDialog = false
                    onRestart()
                }) {
                    Text(stringResource(R.string.continue_button))
                }
            },
        )
    }
}
