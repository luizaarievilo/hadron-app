package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.astro.AstroFactsCatalog
import com.example.astro.AstroMath
import com.example.astro.CelestialBodySnapshot
import com.example.viewmodel.AiTextState
import com.example.viewmodel.BodyRenderState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CelestialDetailSheet(
    body: CelestialBodySnapshot,
    renderState: BodyRenderState,
    insightState: AiTextState,
    onDismiss: () -> Unit,
    onEnsurePhotoRender: () -> Unit,
    onRegenerate3D: () -> Unit,
    onRequestInsight: () -> Unit,
    onLogObservation: () -> Unit,
    onCenterOnSky: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullscreen3D by remember(body.id) { mutableStateOf(false) }
    val facts = remember(body.id, body.magnitude, body.distanceLabel, body.spectralOrPhase) {
        AstroFactsCatalog.factsFor(body)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${body.kind.labelPt.uppercase()} · ${if (body.isVisibleAboveHorizon) "VISÍVEL" else "ABAIXO DO HORIZONTE"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = body.name,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = body.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (body.kind != com.example.astro.CelestialKind.CONSTELLATION) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .background(
                                        color = AstroFactsCatalog.realBodyColor(body),
                                        shape = CircleShape
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = AstroFactsCatalog.realColorLabel(body),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_detail_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet)
                    )
                }
            }

            // Interactive Continuously Rotating Realistic 3D View
            Celestial3DHeroView(
                body = body,
                renderState = renderState,
                onEnsurePhotoRender = onEnsurePhotoRender,
                onRegenerate = onRegenerate3D,
                onExpandFullscreen = { showFullscreen3D = true }
            )

            // Description
            Text(
                text = body.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Action Buttons right below hero & summary for quick access
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCenterOnSky,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("center_on_sky_button")
                ) {
                    Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("No Céu", style = MaterialTheme.typography.titleSmall)
                }
                Button(
                    onClick = onLogObservation,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("log_observation_button")
                ) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Registrar", style = MaterialTheme.typography.titleSmall)
                }
            }

            // Live Coordinate & Telemetry Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "COORDENADAS EM TEMPO REAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TelemetryCell("ASCENSÃO RETA", AstroMath.formatRa(body.equatorial.raHours), Modifier.weight(1f))
                            TelemetryCell("DECLINAÇÃO", AstroMath.formatDec(body.equatorial.decDeg), Modifier.weight(1f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TelemetryCell(
                                "AZIMUTE",
                                "${"%.1f".format(body.horizontal.azimuthDeg)}° ${AstroMath.cardinalDirection(body.horizontal.azimuthDeg)}",
                                Modifier.weight(1f)
                            )
                            TelemetryCell("ALTITUDE", "${"%.1f".format(body.horizontal.altitudeDeg)}°", Modifier.weight(1f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TelemetryCell("MAGNITUDE", "%.2f".format(body.magnitude), Modifier.weight(1f))
                            TelemetryCell("DISTÂNCIA", body.distanceLabel, Modifier.weight(1f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TelemetryCell("CLASSE / FASE", body.spectralOrPhase, Modifier.weight(1f))
                            TelemetryCell("CONSTELAÇÃO", body.constellationName, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Physical & Scientific Facts Grid
            if (facts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DADOS FÍSICOS E ASTRONÔMICOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            facts.chunked(2).forEachIndexed { rowIdx, pair ->
                                if (rowIdx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TelemetryCell(pair[0].label, pair[0].value, Modifier.weight(1f))
                                    if (pair.size > 1) {
                                        TelemetryCell(pair[1].label, pair[1].value, Modifier.weight(1f))
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // AI Insight Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ANÁLISE DO OBSERVATÓRIO",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (insightState is AiTextState.Idle || insightState is AiTextState.Error) {
                            OutlinedButton(
                                onClick = onRequestInsight,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("ai_insight_button")
                            ) {
                                Text("Gerar", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }

                    when (insightState) {
                        is AiTextState.Idle -> Text(
                            text = "Receba uma nota astronômica personalizada e dicas práticas de observação para sua posição atual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        is AiTextState.Loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Calculando recomendações…", style = MaterialTheme.typography.bodySmall)
                        }
                        is AiTextState.Streaming -> Text(
                            text = insightState.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        is AiTextState.Success -> Text(
                            text = insightState.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        is AiTextState.Error -> Text(
                            text = insightState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showFullscreen3D) {
        Celestial3DFullscreenDialog(
            body = body,
            renderState = renderState,
            onEnsurePhotoRender = onEnsurePhotoRender,
            onRegenerate = onRegenerate3D,
            onDismiss = { showFullscreen3D = false }
        )
    }
}

@Composable
private fun TelemetryCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
