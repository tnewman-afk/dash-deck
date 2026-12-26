// Copyright (C) 2026 Thomas Newman (https://javalsta.com)
// Part of DashDeck: https://github.com/tnewman-afk/dash-deck
// SPDX-License-Identifier: GPL-3.0-or-later

package net.prototux.aare.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.prototux.aare.R
import net.prototux.aare.Settings
import net.prototux.aare.permissions.Capability
import net.prototux.aare.privileged.ShizukuAccess
import net.prototux.aare.setup.SetupPermissions
import net.prototux.aare.setup.SetupStep
import net.prototux.aare.setup.ShizukuSetupClient

/** "Set up everything", as a screen holds it: whether it runs, and the tap that starts it. */
internal class SetupRun(val working: Boolean, val start: () -> Unit)

/**
 * The one button. With Shizuku it allows all it can ([ShizukuSetupClient.grantEverything]), asking
 * Shizuku for access first where that is missing and going on by itself once given. What is then
 * still missing, or everything when Shizuku can't help, is shown by [SetupGuide].
 */
@Composable
internal fun rememberSetupEverything(settings: Settings, refresh: Int, recheck: () -> Unit): SetupRun {
    val ctx = LocalContext.current
    val privileged = rememberPrivileged()
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    // Waiting for Shizuku's own prompt to be answered.
    var waiting by remember { mutableStateOf(false) }
    // Kept through a visit to the settings, where Android may restart this screen.
    var guide by rememberSaveable { mutableStateOf(false) }
    var said by remember { mutableStateOf<Map<SetupStep, String>>(emptyMap()) }
    var noHelper by rememberSaveable { mutableStateOf(false) }

    fun run() {
        if (working) return
        working = true
        scope.launch {
            val left = withContext(Dispatchers.IO) { ShizukuSetupClient(ctx).grantEverything() }
            said = left.orEmpty()
            noHelper = left == null
            settings.setupExtrasOffered = true
            working = false
            guide = true
            recheck()
        }
    }
    LaunchedEffect(privileged.setupGrants, waiting) { if (waiting && privileged.setupGrants) { waiting = false; run() } }

    if (guide) SetupGuide(refresh, said, noHelper, recheck) { guide = false; noHelper = false; recheck() }
    return SetupRun(working) {
        when {
            privileged.setupGrants -> run()
            privileged.shizukuNeedsPermission -> { waiting = true; ShizukuAccess.ask(ctx) }
            else -> { noHelper = true; guide = true }
        }
    }
}

@Composable
internal fun SetupEverythingButton(run: SetupRun) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(stringResource(R.string.setup_all_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Pill(stringResource(if (run.working) R.string.setup_all_working else R.string.setup_all_action), null) { if (!run.working) run.start() }
    }
}

/** The same button for later, in the advanced settings: an update or the system may have taken something back. */
@Composable
internal fun SetupEverythingCard(settings: Settings, refresh: Int, recheck: () -> Unit) {
    val ctx = LocalContext.current
    val run = rememberSetupEverything(settings, refresh, recheck)
    val missing = remember(refresh, run.working) { SetupStep.missing(ctx) }
    Section(stringResource(R.string.setup_all_card)) {
        if (missing.isEmpty()) Text(stringResource(R.string.setup_all_card_done), style = MaterialTheme.typography.bodyMedium)
        else SetupEverythingButton(run)
    }
}

/**
 * What is still missing: each with what it is for, how it is allowed, and a button to the screen
 * where that is done. Read again whenever the user comes back ([refresh]).
 */
@Composable
private fun SetupGuide(refresh: Int, said: Map<SetupStep, String>, noHelper: Boolean, recheck: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val missing = remember(refresh) { SetupStep.missing(ctx) }
    // Android's own dialogs first, for the permissions; it no longer shows one refused twice, so its settings page then.
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        recheck()
        if (result.any { !it.value }) ctx.startSafely(Capability.appDetails(ctx))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (missing.isEmpty()) stringResource(R.string.setup_guide_done) else stringResource(R.string.setup_guide_left, missing.size)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(when {
                    missing.isEmpty() -> R.string.setup_guide_done_text
                    noHelper -> R.string.setup_guide_no_helper
                    else -> R.string.setup_guide_intro
                }))
                missing.forEach { step ->
                    GuideStep(step, said[step].orEmpty()) {
                        if (step == SetupStep.PERMISSIONS) permissions.launch(SetupPermissions.forSdk(Build.VERSION.SDK_INT).toTypedArray())
                        else step.screen(ctx)?.let { ctx.startSafely(it, Capability.appDetails(ctx)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) } },
    )
}

@Composable
private fun GuideStep(step: SetupStep, said: String, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(step.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            if (!step.essential) Text(stringResource(R.string.setup_guide_optional), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelSmall)
        }
        Text(stringResource(step.why), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(step.how), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (said.isNotBlank()) Text(stringResource(R.string.setup_guide_said, said.take(140)), style = MaterialTheme.typography.labelSmall)
        if (step.screen(ctx) != null) TextButton(onClick = onOpen, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.setup_guide_open)) }
    }
}
