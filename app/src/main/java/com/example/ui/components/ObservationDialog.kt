package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ObservationInstrument
import com.example.data.SkyCondition

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObservationDialog(
    dialogTitle: String,
    initialTargetName: String,
    initialInstrument: ObservationInstrument = ObservationInstrument.NAKED_EYE,
    initialSkyCondition: SkyCondition = SkyCondition.CLEAR,
    initialNotes: String = "",
    onDismiss: () -> Unit,
    onSave: (targetName: String, instrument: ObservationInstrument, skyCondition: SkyCondition, notes: String) -> Unit
) {
    var targetName by remember { mutableStateOf(initialTargetName) }
    var instrument by remember { mutableStateOf(initialInstrument) }
    var skyCondition by remember { mutableStateOf(initialSkyCondition) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(text = dialogTitle, style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = targetName,
                    onValueChange = { targetName = it.take(120) },
                    label = { Text("Astro observado") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("observation_target_input")
                )

                Text("Instrumento", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ObservationInstrument.entries.forEach { option ->
                        FilterChip(
                            selected = instrument == option,
                            onClick = { instrument = option },
                            label = { Text(option.labelPt, style = MaterialTheme.typography.bodySmall) },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                Text("Condição do céu", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SkyCondition.entries.forEach { option ->
                        FilterChip(
                            selected = skyCondition == option,
                            onClick = { skyCondition = option },
                            label = { Text(option.labelPt, style = MaterialTheme.typography.bodySmall) },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Notas de observação (opcional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("observation_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (targetName.isNotBlank()) {
                        onSave(targetName.trim(), instrument, skyCondition, notes.trim())
                    }
                },
                enabled = targetName.isNotBlank(),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("save_observation_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
