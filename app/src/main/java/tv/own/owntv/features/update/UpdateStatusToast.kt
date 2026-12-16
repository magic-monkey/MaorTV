package tv.own.owntv.features.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import androidx.tv.material3.Text
import tv.own.owntv.R
import tv.own.owntv.ui.stage.stageGlass
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.stageText
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.core.update.UpdateManager
import tv.own.owntv.ui.components.OwnTVSpinner
import tv.own.owntv.ui.components.trapAllFocusExit

/**
 * Centred status panel for the automatic startup update check: "Checking…" → "You're up to date"
 * (auto-hides after ~2s) — or, when an update exists, a modal glass panel with What's New / Later
 * over a scrim. Update now downloads with progress and hands off to the system installer.
 * Only the Available state takes D-pad focus and traps it; the transient states float over the
 * page without a scrim so they never interrupt browsing.
 */
@Composable
fun UpdateStatusToast(onDone: () -> Unit, onViewChangelog: () -> Unit, modifier: Modifier = Modifier) {
    val manager: UpdateManager = koinInject()
    val state by manager.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }

    // Transient outcomes hide themselves; an available update keeps the card up.
    LaunchedEffect(state) {
        when (state) {
            UpdateManager.State.UpToDate -> { delay(2_000); manager.reset(); onDone() }
            is UpdateManager.State.Failed -> { delay(2_500); manager.reset(); onDone() }
            is UpdateManager.State.Available -> runCatching { focus.requestFocus() }
            UpdateManager.State.Idle -> onDone()
            else -> Unit
        }
    }

    val modal = state is UpdateManager.State.Available || state is UpdateManager.State.Downloading
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (modal) Modifier.background(StageColors.Scrim) else Modifier)
            .then(if (modal) Modifier.trapAllFocusExit() else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                // Same glass panel as the Stage popups: radius 30, 30 px padding.
                .widthIn(min = 560.mpx, max = 760.mpx)
                .stageGlass(30.mpx, overContent = true)
                .padding(30.mpx)
                .focusGroup(),
        ) {
            when (val s = state) {
                UpdateManager.State.Idle, UpdateManager.State.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                    OwnTVSpinner(sizeDp = 18)
                    Spacer(Modifier.width(14.mpx))
                    Text(stringResource(R.string.update_checking), style = stageText(17, 500), color = StageColors.Muted)
                }
                UpdateManager.State.UpToDate -> Text(
                    stringResource(R.string.update_latest, manager.currentVersion),
                    style = stageText(17, 500), color = StageColors.Muted,
                )
                is UpdateManager.State.Failed -> Text(
                    updateFailureText(s.failure),
                    style = stageText(17, 500), color = StageColors.Muted,
                )
                is UpdateManager.State.Available -> {
                    BackHandler { onDone() } // Back = Later
                    Text(stringResource(R.string.update_available), style = stageText(28, 800), color = StageColors.Text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.update_ready, s.info.version, manager.currentVersion),
                        style = stageText(18, 500), color = StageColors.Muted,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        // "What's New" opens the full changelog dialog (same view the manual check uses);
                        // both update paths show the changelog before downloading.
                        tv.own.owntv.ui.stage.StageButton(stringResource(R.string.update_whats_new), onClick = onViewChangelog, height = 56.mpx, textSize = 19, tinted = true, modifier = Modifier.focusRequester(focus))
                        tv.own.owntv.ui.stage.StageButton(stringResource(R.string.update_later), onClick = onDone, height = 56.mpx, textSize = 19)
                    }
                }
                is UpdateManager.State.Downloading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    OwnTVSpinner(sizeDp = 18)
                    Spacer(Modifier.width(14.mpx))
                    Text(stringResource(R.string.update_downloading, s.percent), style = stageText(17, 500), color = StageColors.Muted)
                }
            }
        }
    }
}
