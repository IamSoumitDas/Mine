package com.soumit.mine.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.mine.sync.RepeatUnit
import com.soumit.mine.ui.theme.MineTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CreateRecurringEventScreen(
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    onBack: () -> Unit = {},
    onCreate: (name: String, intervalValue: Int, intervalUnit: RepeatUnit) -> Unit = { _, _, _ -> }
) {
    var name by rememberSaveable { mutableStateOf("") }
    var intervalText by rememberSaveable { mutableStateOf("1") }
    var selectedUnit by rememberSaveable { mutableStateOf(RepeatUnit.DAY) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val intervalValue = intervalText.toIntOrNull() ?: 0
    val isIntervalValid = intervalValue >= 1
    val canCreate = name.isNotBlank() && isIntervalValid && !isSaving

    val unitLabel = selectedUnit.labelFor(intervalValue.coerceAtLeast(1))

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Recurring Event",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Event name") },
                placeholder = { Text("e.g. Morning workout") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Repeat interval",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isIntervalValid) {
                            val nextText = remember(intervalValue, selectedUnit) {
                                com.soumit.mine.sync.RecurringEventEntity(
                                    id = "",
                                    uid = "",
                                    name = "",
                                    intervalValue = intervalValue,
                                    intervalUnit = selectedUnit.name,
                                    createdAtMillis = System.currentTimeMillis(),
                                    updatedAtMillis = System.currentTimeMillis()
                                ).formatNextOccurrence()
                            }
                            Text(
                                text = "Next: $nextText",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = intervalText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }
                                if (digits.length <= 4) {
                                    intervalText = digits
                                }
                            },
                            label = { Text("Every") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            isError = intervalText.isNotEmpty() && !isIntervalValid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(112.dp)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        ExposedDropdownMenuBox(
                            expanded = unitMenuExpanded,
                            onExpandedChange = { unitMenuExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = unitLabel.replaceFirstChar { it.uppercase() },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Unit") },
                                shape = MaterialTheme.shapes.large,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                        expanded = unitMenuExpanded
                                    )
                                },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )

                            DropdownMenu(
                                expanded = unitMenuExpanded,
                                onDismissRequest = { unitMenuExpanded = false },
                                modifier = Modifier.exposedDropdownSize()
                            ) {
                                RepeatUnit.entries.forEach { unit ->
                                    val itemLabel = unit.labelFor(intervalValue.coerceAtLeast(1))
                                        .replaceFirstChar { it.uppercase() }
                                    DropdownMenuItem(
                                        text = { Text(itemLabel) },
                                        onClick = {
                                            selectedUnit = unit
                                            unitMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = { onCreate(name.trim(), intervalValue, selectedUnit) },
                enabled = canCreate,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonDefaults.MediumContainerHeight)
            ) {
                Text(
                    text = if (isSaving) "Creating..." else "Create",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Preview(name = "Create Recurring Event - Light", showBackground = true)
@Composable
fun CreateRecurringEventScreenLightPreview() {
    MineTheme(darkTheme = false) {
        CreateRecurringEventScreen()
    }
}

@Preview(name = "Create Recurring Event - Dark", showBackground = true)
@Composable
fun CreateRecurringEventScreenDarkPreview() {
    MineTheme(darkTheme = true) {
        CreateRecurringEventScreen()
    }
}
