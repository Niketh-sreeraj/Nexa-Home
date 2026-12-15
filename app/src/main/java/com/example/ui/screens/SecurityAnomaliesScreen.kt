package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AnomalyCategory
import com.example.data.model.AnomalyEvent
import com.example.data.model.AnomalySeverity
import com.example.data.model.HubConfig
import com.example.data.model.SentryMode
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityAnomaliesScreen(
    hubState: UiState<HubConfig>,
    anomaliesState: UiState<List<AnomalyEvent>>,
    analyzingAnomalyId: String?,
    onSetSentryMode: (SentryMode) -> Unit,
    onAcknowledgeAll: () -> Unit,
    onAcknowledgeAnomaly: (String) -> Unit,
    onAnalyzeAnomaly: (AnomalyEvent) -> Unit,
    onLogAnomaly: (String, String, AnomalyCategory, AnomalySeverity, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val anomalies = (anomaliesState as? UiState.Success)?.data ?: emptyList()
    val activeCount = anomalies.count { !it.acknowledged }
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm:ss", Locale.getDefault()) }

    var showLogDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Alerts (Fire & Anomaly Center)", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Fire, smoke, VOC, Wi-Fi radar & household security monitoring",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Security Status Banner (ALL CLEAR / ALERT ACTIVE) + Acknowledge / Clear Alert
            item {
                val alertActive = activeCount > 0
                val bannerColor = if (alertActive) nexaColors.critical else nexaColors.healthy
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = bannerColor.copy(alpha = 0.14f)),
                    border = BorderStroke(1.5.dp, bannerColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("security_status_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (alertActive) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                contentDescription = "Security status",
                                tint = bannerColor,
                                modifier = Modifier.size(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (alertActive) "ALERT ACTIVE ($activeCount)" else "ALL CLEAR",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = bannerColor
                                )
                                Text(
                                    text = if (alertActive) {
                                        "Review active incidents below and inspect with Nexa AI."
                                    } else {
                                        "No active fire, gas, or Wi-Fi intrusion incidents."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onAcknowledgeAll,
                                enabled = alertActive,
                                colors = ButtonDefaults.buttonColors(containerColor = bannerColor),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("acknowledge_clear_alert_btn")
                            ) {
                                Text("Acknowledge / Clear Alert")
                            }
                            OutlinedButton(
                                onClick = { showLogDialog = true },
                                modifier = Modifier.height(48.dp).testTag("report_incident_btn")
                            ) {
                                Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Report")
                            }
                        }
                    }
                }
            }

            // Sentry Surveillance Mode
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Sentry Mode", style = MaterialTheme.typography.titleMedium)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SentryMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = hub.sentryMode == mode.name,
                                    onClick = { onSetSentryMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Incident History Log
            item {
                Text("Incident History Log", style = MaterialTheme.typography.titleMedium)
            }

            if (anomalies.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, nexaColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No incidents recorded", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Fire sensors, air hazard thresholds, bin odor alerts, and Wi-Fi radar alerts appear here with timestamps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(anomalies, key = { it.id }) { item ->
                    val severity = AnomalySeverity.fromRaw(item.severity)
                    val category = AnomalyCategory.fromRaw(item.category)
                    val sevColor = when (severity) {
                        AnomalySeverity.CRITICAL, AnomalySeverity.HIGH -> nexaColors.critical
                        AnomalySeverity.MEDIUM -> nexaColors.warning
                        AnomalySeverity.LOW -> nexaColors.healthy
                    }
                    val tsLabel = item.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (item.acknowledged) nexaColors.hairline else sevColor.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = sevColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = "${severity.label} • ${category.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sevColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = tsLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(item.description, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Node: ${item.sourceDevice} • Action: ${item.actionTaken.ifBlank { "Pending" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (item.aiSummary.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Nexa AI: ${item.aiSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onAnalyzeAnomaly(item) },
                                    enabled = analyzingAnomalyId != item.id,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    if (analyzingAnomalyId == item.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI Diagnosis")
                                }

                                if (!item.acknowledged) {
                                    Button(
                                        onClick = { onAcknowledgeAnomaly(item.id) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Acknowledge")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showLogDialog) {
        ReportIncidentDialog(
            onDismiss = { showLogDialog = false },
            onSubmit = { title, desc, cat, sev, src ->
                onLogAnomaly(title, desc, cat, sev, src)
                showLogDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportIncidentDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, AnomalyCategory, AnomalySeverity, String) -> Unit,
) {
    var title by remember { mutableStateOf("Thermal / Smoke Spike") }
    var description by remember { mutableStateOf("Elevated VOC & thermal reading near kitchen hub.") }
    var selectedCategory by remember { mutableStateOf(AnomalyCategory.FIRE_ALERT) }
    var selectedSeverity by remember { mutableStateOf(AnomalySeverity.HIGH) }
    var sourceNode by remember { mutableStateOf("Hub ESP32-S3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Fire / Anomaly Incident") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Details") })
                OutlinedTextField(value = sourceNode, onValueChange = { sourceNode = it }, label = { Text("Sensor / Node") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnomalyCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnomalySeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = sev },
                            label = { Text(sev.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSubmit(title, description, selectedCategory, selectedSeverity, sourceNode) },
                enabled = title.isNotBlank()
            ) { Text("Log Alert") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
