package app.flickflicks.ui.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.flickflicks.R
import app.flickflicks.model.MovieFilters
import app.flickflicks.ui.theme.FlickColors
import java.time.Year
import java.time.ZoneOffset
import java.util.Locale

@Composable
internal fun MovieFilterDialog(
    filters: MovieFilters,
    catalog: LobbyCatalog,
    onDismiss: () -> Unit,
    onSave: (MovieFilters) -> Unit,
) {
    var draft by rememberMovieFilters(filters)
    var minutes by rememberSaveable(filters) { mutableStateOf(filters.maxMinutes?.toString().orEmpty()) }
    var year by rememberSaveable(filters) { mutableStateOf(filters.yearFrom?.toString().orEmpty()) }
    var rating by rememberSaveable(filters) { mutableStateOf(filters.minRating?.toString().orEmpty()) }
    val maxYear = Year.now(ZoneOffset.UTC).value + 5
    val parsedMinutes = minutes.trim().toIntOrNull()
    val parsedYear = year.trim().toIntOrNull()
    val parsedRating = rating.trim().replace(',', '.').toDoubleOrNull()
    val minutesValid = minutes.isBlank() || (parsedMinutes != null && parsedMinutes in 1..600)
    val yearValid = year.isBlank() || (parsedYear != null && parsedYear in 1880..maxYear)
    val ratingValid = rating.isBlank() || (parsedRating != null && parsedRating in 0.0..10.0)
    val options = catalog.options?.takeIf { it.region == draft.region }
    LaunchedEffect(draft.region) { catalog.load(draft.region) }

    val countries = remember {
        Locale.getISOCountries().map { code ->
            FilterChoice(code, Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH))
        }.sortedBy { it.label }
    }
    val languages = remember {
        Locale.getISOLanguages().map { code ->
            FilterChoice(code, Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH))
        }.sortedBy { it.label }
    }
    val services = remember(options) { options?.providers.orEmpty().map { FilterChoice(it.id.toString(), it.name) } }
    val genres = remember(options) { options?.genres.orEmpty().map { FilterChoice(it.id.toString(), it.name) } }
    val genreNames = genres.filter { it.key.toInt() in draft.genres }.joinToString(", ") { it.label }
    val genreLabel = when {
        draft.genres.isEmpty() -> stringResource(R.string.lobby_category_any)
        genreNames.isEmpty() -> stringResource(R.string.lobby_category_current)
        else -> genreNames
    }
    val selectedProviders = draft.providers.map { it.toString() }.toSet()
    val anyLanguage = stringResource(R.string.filter_any_language)
    val anyProvider = stringResource(R.string.filter_any_service)
    val providerLabel = when (selectedProviders.size) {
        0 -> anyProvider
        1 -> services.firstOrNull { it.key in selectedProviders }?.label
        else -> null
    } ?: pluralStringResource(R.plurals.filter_services_selected, selectedProviders.size, selectedProviders.size)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(stringResource(R.string.filter_title)) },
        containerColor = FlickColors.Cream,
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilterPicker(
                    title = stringResource(R.string.filter_genres), value = genreLabel,
                    options = genres, selectedKeys = draft.genres.map(Int::toString).toSet(),
                    clearLabel = stringResource(R.string.lobby_category_any), multiple = true,
                    enabled = genres.isNotEmpty() || draft.genres.isNotEmpty(),
                    onChoose = { draft = draft.copy(genres = draft.genres.toggleChoice(it)) },
                )
                FilterPicker(
                    title = stringResource(R.string.filter_country),
                    value = countries.firstOrNull { it.key == draft.region }?.label ?: draft.region,
                    options = countries, selectedKeys = setOf(draft.region),
                    onChoose = { region ->
                        if (region != null && region != draft.region) draft = draft.copy(region = region, providers = emptyList())
                    },
                )
                FilterPicker(
                    title = stringResource(R.string.filter_services), value = providerLabel,
                    options = services, selectedKeys = selectedProviders, clearLabel = anyProvider,
                    multiple = true, enabled = services.isNotEmpty() || selectedProviders.isNotEmpty(),
                    onChoose = { draft = draft.copy(providers = draft.providers.toggleChoice(it)) },
                )
                CatalogFeedback(catalog)
                if (options != null && services.isEmpty()) {
                    LobbyBody(stringResource(R.string.filter_no_providers), centered = false)
                }
                FilterPicker(
                    title = stringResource(R.string.filter_language),
                    value = languages.firstOrNull { it.key == draft.originalLanguage }?.label ?: draft.originalLanguage ?: anyLanguage,
                    options = languages, selectedKeys = setOfNotNull(draft.originalLanguage), clearLabel = anyLanguage,
                    onChoose = { draft = draft.copy(originalLanguage = it) },
                )
                NumericFilter(
                    minutes, { minutes = it }, stringResource(R.string.filter_minutes),
                    if (minutesValid) null else stringResource(R.string.filter_minutes_error),
                )
                NumericFilter(
                    year, { year = it }, stringResource(R.string.filter_from_year),
                    if (yearValid) null else stringResource(R.string.filter_year_error, maxYear),
                )
                NumericFilter(
                    rating, { rating = it }, stringResource(R.string.filter_minimum_rating),
                    if (ratingValid) null else stringResource(R.string.filter_rating_error),
                    keyboard = KeyboardType.Decimal, imeAction = ImeAction.Done,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.lobby_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = minutesValid && yearValid && ratingValid,
                onClick = { onSave(draft.copy(maxMinutes = parsedMinutes, yearFrom = parsedYear, minRating = parsedRating)) },
            ) { Text(stringResource(R.string.filter_apply)) }
        },
    )
}

private fun List<Int>.toggleChoice(key: String?): List<Int> {
    val id = key?.toInt() ?: return emptyList()
    return if (id in this) this - id else this + id
}

@Composable
private fun NumericFilter(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboard: KeyboardType = KeyboardType.Number,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(label) }, isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
    )
}
