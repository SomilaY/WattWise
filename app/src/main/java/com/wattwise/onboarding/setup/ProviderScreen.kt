package com.wattwise.onboarding.setup

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.SelectionCard

@Composable
fun ProviderScreen(viewModel: SetupViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val municipality = SouthAfricaData.findOrCustom(draft.municipality)

    SetupScaffold(
        step = 3,
        title = "Who supplies your electricity?",
        subtitle = "Check your token slip or bill if you're not sure.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = draft.effectiveProvider.isNotBlank(),   // "Other" needs a name typed in
        onPrimary = onContinue,
    ) {
        // Helper so each option is one line.
        @Composable
        fun Option(title: String, subtitle: String) {
            SelectionCard(
                title = title,
                subtitle = subtitle,
                selected = draft.provider == title,
                onClick = { viewModel.update { it.copy(provider = title) } },
            )
            Spacer(Modifier.height(12.dp))
        }

        Option(municipality.defaultProvider, "Most likely for ${municipality.name}")
        // The municipality's own name might equal its provider; don't list Eskom twice.
        if (municipality.defaultProvider != SetupOptions.ESKOM) {
            Option(SetupOptions.ESKOM, "Some areas inside many municipalities are supplied directly by Eskom")
        }
        Option(SetupOptions.RESELLER, "Your electricity is sub-metered by a landlord, body corporate or reseller")
        Option(SetupOptions.OTHER_PROVIDER, "Something else")

        if (draft.provider == SetupOptions.OTHER_PROVIDER) {
            OutlinedTextField(
                value = draft.providerOther,
                onValueChange = { text -> viewModel.update { it.copy(providerOther = text.take(60)) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Provider name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(12.dp))
        }

        InfoNote("A provider is whoever sells you the electricity. A municipality can have more than one, which is why we ask separately.")
    }
}