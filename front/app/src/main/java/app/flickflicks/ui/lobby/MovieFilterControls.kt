package app.flickflicks.ui.lobby

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.model.CatalogOptions
import app.flickflicks.model.MovieFilters

internal data class LobbyCatalog(
    val options: CatalogOptions?,
    val loading: Boolean,
    val error: String?,
    val load: (String) -> Unit,
    val retry: () -> Unit,
)

private val filterSaver = mapSaver(
    save = { filters: MovieFilters -> mapOf(
        "genres" to filters.genres.toIntArray(), "providers" to filters.providers.toIntArray(),
        "region" to filters.region, "minutes" to filters.maxMinutes, "year" to filters.yearFrom,
        "language" to filters.originalLanguage, "rating" to filters.minRating,
    ) },
    restore = { MovieFilters(
        genres = (it.getValue("genres") as IntArray).toList(),
        providers = (it.getValue("providers") as IntArray).toList(), region = it.getValue("region") as String,
        maxMinutes = it["minutes"] as Int?, yearFrom = it["year"] as Int?,
        originalLanguage = it["language"] as String?, minRating = it["rating"] as Double?,
    ) },
)

@Composable
internal fun rememberMovieFilters(initial: MovieFilters = MovieFilters()) =
    rememberSaveable(initial, stateSaver = filterSaver) { mutableStateOf(initial) }

@Composable
internal fun MovieFilterControls(filters: MovieFilters, catalog: LobbyCatalog, enabled: Boolean, onChange: (MovieFilters) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(filters.region, editing) { if (!editing) catalog.load(filters.region) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CategoryField(filters.genres, catalog.options?.genres.orEmpty(), { onChange(filters.copy(genres = it)) }, enabled)
        CatalogFeedback(catalog)
        val count = listOf(filters.providers.isNotEmpty(), filters.maxMinutes != null, filters.yearFrom != null,
            filters.originalLanguage != null, filters.minRating != null, filters.region != MovieFilters().region).count { it }
        TextButton(onClick = { editing = true }, enabled = enabled) {
            Text(if (count == 0) stringResource(R.string.lobby_more_filters) else stringResource(R.string.lobby_active_filters, count))
        }
    }
    if (editing) {
        MovieFilterDialog(filters, catalog, onDismiss = { editing = false }, onSave = { onChange(it); editing = false })
    }
}

@Composable
internal fun CatalogFeedback(catalog: LobbyCatalog) {
    if (catalog.loading) LinearProgressIndicator(Modifier.padding(top = 5.dp).width(120.dp))
    if (catalog.error != null) {
        LobbyError(catalog.error)
        TextButton(onClick = catalog.retry) { Text(stringResource(R.string.lobby_retry)) }
    }
}
