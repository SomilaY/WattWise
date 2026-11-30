package com.wattwise.onboarding.setup

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.SelectionCard
import com.wattwise.designsystem.theme.SoftAmber

@Composable
fun MunicipalityScreen(viewModel: SetupViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    // remember(key) = "only recalculate when the key changes", so typing stays smooth.
    val results = remember(query) { SouthAfricaData.search(query) }
    val favouriteItems = remember(favourites) { favourites.sorted().map { SouthAfricaData.findOrCustom(it) } }
    val recentItems = remember(recents, favourites) {
        recents.filter { it !in favourites }.map { SouthAfricaData.findOrCustom(it) }
    }

    // One row, reused in every section below.
    val renderRow: @Composable (Municipality) -> Unit = { m ->
        MunicipalityRow(
            municipality = m,
            selected = draft.municipality == m.name,
            favourite = m.name in favourites,
            onSelect = { viewModel.selectMunicipality(m.name) },
            onToggleFavourite = { viewModel.toggleFavourite(m.name) },
        )
    }

    SetupScaffold(
        step = 2,
        title = "Where is your meter?",
        subtitle = "Choose your municipality. You can search by town, for example “Pretoria” or “Durban”.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = draft.municipality.isNotBlank(),
        onPrimary = {
            viewModel.rememberMunicipality(draft.municipality)   // goes into "Recent" for next time
            onContinue()
        },
        scrollable = false,     // the list below scrolls by itself
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search municipality or town") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(16.dp),
        )

        // Confirms the choice, which matters most for a custom entry that isn't in the list.
        if (draft.municipality.isNotBlank()) {
            Text(
                "Selected: ${draft.municipality}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            // Favourites and recents only show when the search box is empty.
            if (query.isBlank()) {
                if (favouriteItems.isNotEmpty()) {
                    item { SectionLabel("Favourites") }
                    items(favouriteItems, key = { "fav-${it.name}" }) { renderRow(it) }
                }
                if (recentItems.isNotEmpty()) {
                    item { SectionLabel("Recent") }
                    items(recentItems, key = { "recent-${it.name}" }) { renderRow(it) }
                }
                item { SectionLabel("All municipalities") }
            }

            items(results, key = { "all-${it.name}" }) { renderRow(it) }

            // EMPTY STATE: friendly message instead of a blank list.
            if (results.isEmpty()) {
                item {
                    Text(
                        "No match for “$query”. You can use it as typed below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Not in our starter list? Let the user use exactly what they typed.
            if (query.isNotBlank()) {
                item(key = "custom") {
                    SelectionCard(
                        title = "Use “${query.trim()}”",
                        subtitle = "My municipality isn't listed",
                        selected = draft.municipality == query.trim().replace("|", " "),
                        onClick = { viewModel.selectMunicipality(query) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun MunicipalityRow(
    municipality: Municipality,
    selected: Boolean,
    favourite: Boolean,
    onSelect: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    SelectionCard(
        title = municipality.name,
        subtitle = municipality.province,
        selected = selected,
        onClick = onSelect,
        trailing = {
            // IconButton gives us the 48dp touch target. The description says what tapping WILL do.
            IconButton(onClick = onToggleFavourite) {
                Icon(
                    imageVector = if (favourite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (favourite) "Remove ${municipality.name} from favourites"
                    else "Add ${municipality.name} to favourites",
                    tint = if (favourite) SoftAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}