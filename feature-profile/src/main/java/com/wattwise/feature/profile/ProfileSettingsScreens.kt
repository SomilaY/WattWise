package com.wattwise.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Villa
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.NumberStepper
import com.wattwise.designsystem.components.SelectionTile
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.model.PropertyType
import java.util.Locale

@Composable
fun HouseholdSettingsScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val home = settings ?: return
    val types = listOf(
        Triple(PropertyType.APARTMENT, "Apartment", Icons.Rounded.Apartment),
        Triple(PropertyType.HOUSE, "House", Icons.Rounded.Home),
        Triple(PropertyType.TOWNHOUSE, "Townhouse", Icons.Rounded.Villa),
        Triple(PropertyType.RURAL_HOME, "Rural home", Icons.Rounded.Cottage),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { PageHeader("Household", onBack) }
        item {
            Text("What kind of home do you live in?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                types.chunked(2).forEach { rowTypes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowTypes.forEach { (type, label, icon) ->
                            SelectionTile(
                                title = label,
                                icon = icon,
                                selected = home.propertyType == type,
                                onClick = { viewModel.updateSettings { it.copy(propertyType = type) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                NumberStepper(
                    label = "Bedrooms",
                    valueText = if (home.householdSize >= 6) "6+" else home.householdSize.toString(),
                    onDecrement = { viewModel.updateSettings { it.copy(householdSize = (it.householdSize - 1).coerceAtLeast(1)) } },
                    onIncrement = { viewModel.updateSettings { it.copy(householdSize = (it.householdSize + 1).coerceAtMost(6)) } },
                    canDecrement = home.householdSize > 1,
                    canIncrement = home.householdSize < 6,
                )
                NumberStepper(
                    label = "People living here",
                    valueText = if (home.occupants >= 12) "12+" else home.occupants.toString(),
                    onDecrement = { viewModel.updateSettings { it.copy(occupants = (it.occupants - 1).coerceAtLeast(1)) } },
                    onIncrement = { viewModel.updateSettings { it.copy(occupants = (it.occupants + 1).coerceAtMost(12)) } },
                    canDecrement = home.occupants > 1,
                    canIncrement = home.occupants < 12,
                )
            }
        }
        item {
            Text(
                "These details help personalise your energy estimates.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun TariffSettingsScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val home = settings ?: return
    var municipality by rememberSaveable(home.municipality) { mutableStateOf(home.municipality) }
    var provider by rememberSaveable(home.provider) { mutableStateOf(home.provider) }
    var rate by rememberSaveable(home.costPerKwh) {
        mutableStateOf(if (home.costPerKwh > 0) String.format(Locale.US, "%.2f", home.costPerKwh) else "")
    }
    var tariffName by rememberSaveable(home.tariffName) { mutableStateOf(home.tariffName) }
    var meterTypeExpanded by remember { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { PageHeader("Tariff and provider", onBack) }
        item {
            Text(
                "Your provider and electricity rate help WattWise estimate costs and remaining usage.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = municipality,
                onValueChange = { municipality = it.take(80); saved = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Municipality") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = provider,
                onValueChange = { provider = it.take(80); saved = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Electricity provider") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            Column {
                Text("Meter type", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { meterTypeExpanded = true }) {
                        Text(if (home.meterType == MeterType.PREPAID) "Prepaid meter  ▾" else "Postpaid meter  ▾")
                    }
                    DropdownMenu(
                        expanded = meterTypeExpanded,
                        onDismissRequest = { meterTypeExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Prepaid") },
                            onClick = {
                                meterTypeExpanded = false
                                viewModel.updateSettings { it.copy(meterType = MeterType.PREPAID) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Postpaid") },
                            onClick = {
                                meterTypeExpanded = false
                                viewModel.updateSettings { it.copy(meterType = MeterType.POSTPAID) }
                            },
                        )
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = rate,
                onValueChange = { input ->
                    if (input.matches(Regex("^\\d{0,5}([.,]\\d{0,2})?$"))) {
                        rate = input
                        saved = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Cost per kWh") },
                prefix = { Text("R") },
                suffix = { Text("/ kWh") },
                supportingText = { Text("Use the rate shown on your bill or token receipt.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = tariffName,
                onValueChange = { tariffName = it.take(60); saved = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tariff name (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            Button(
                onClick = {
                    val parsedRate = rate.trim().replace(',', '.').toDoubleOrNull()
                    if (parsedRate != null && parsedRate in 0.0..1000.0) {
                        viewModel.updateSettings {
                            it.copy(
                                municipality = municipality.trim(),
                                provider = provider.trim(),
                                costPerKwh = parsedRate,
                                tariffName = tariffName.trim(),
                            )
                        }
                        saved = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = rate.trim().replace(',', '.').toDoubleOrNull()?.let { it in 0.0..1000.0 } == true,
            ) { Text(if (saved) "Saved" else "Save tariff details") }
        }
    }
}

@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
    }
}
