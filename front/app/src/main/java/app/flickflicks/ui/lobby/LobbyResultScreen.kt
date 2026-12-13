package app.flickflicks.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flickflicks.R
import app.flickflicks.model.Group
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.components.FilmButton

@Composable
internal fun NoMatchScreen(
    group: Group,
    catalog: LobbyCatalog,
    uid: String,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onStartNextRound: (MovieFilters) -> Unit,
    onSyncRetry: (() -> Unit)?,
) {
    val canPlayAgain = group.round == 1
    val isHost = group.ownerUid == uid
    var filters by rememberMovieFilters(group.filters)
    LobbyPage(onBack = onBack) {
        Column(
            Modifier.widthIn(max = LobbyWidth).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LobbyHeadline(stringResource(if (canPlayAgain) R.string.lobby_no_match else R.string.lobby_final_no_match), size = 44.sp)
            if (onSyncRetry != null) {
                TextButton(onClick = onSyncRetry) { Text(stringResource(R.string.lobby_retry_sync)) }
            }
            if (canPlayAgain) {
                LobbyBody(stringResource(if (isHost) R.string.lobby_second_round_hint else R.string.lobby_second_round_wait))
            }
            if (canPlayAgain && isHost) {
                MovieFilterControls(filters, catalog, enabled = !busy) { filters = it }
                FilmButton(
                    text = stringResource(R.string.lobby_second_round_start),
                    onClick = { onStartNextRound(filters) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                )
            }
            LobbyError(error)
            if (!canPlayAgain) FilmButton(stringResource(R.string.night_back), onBack, Modifier.fillMaxWidth())
        }
    }
}
