package com.example.ui.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.astro.AstroEvent
import com.example.astro.AstronomicalCatalog
import com.example.data.EventAlertPreference
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.viewmodel.BriefingState
import com.example.viewmodel.UiState
import kotlin.math.max

@Composable
fun EventsScreen(
    alertsState: UiState<List<EventAlertPreference>>,
    briefingState: BriefingState,
    onToggleAlert: (AstroEvent, Boolean) -> Unit,
    onRefreshBriefing: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val events = remember { AstronomicalCatalog.upcomingEvents }
    val featured = remember(events) { events.firstOrNull { it.isFeatured } ?: events.first() }
    val daysRemaining = remember(featured) {
        val diff = featured.epochMillis - System.currentTimeMillis()
        max(0L, diff / 86_400_000L)
    }

    val alertMap = remember(alertsState) {
        ((alertsState as? UiState.Success)?.data ?: emptyList()).associateBy { it.eventId }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hadron_eclipse_banner_1798305255793)
    } else {
        null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Featured Eclipse Monochrome Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianVoid)
            ) {
                AsyncImage(
                    model = R.drawable.img_hadron_eclipse_banner_1798305255793,
                    contentDescription = stringResource(R.string.cd_eclipse_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to ObsidianVoid.copy(alpha = 0.25f),
                                1f to ObsidianVoid.copy(alpha = 0.90f)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (daysRemaining == 0L) "PRÓXIMO EVENTO · HOJE" else "EM $daysRemaining DIAS · ${featured.displayDate.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.78f)
                    )
                    Text(
                        text = featured.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite
                    )
                    Text(
                        text = featured.visibilityLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.72f)
                    )
                }
            }
        }

        // AI Sky Briefing Card
        item {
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
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("BOLETIM DO CÉU", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onRefreshBriefing,
                            enabled = briefingState !is BriefingState.Loading,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("refresh_briefing_button")
                        ) {
                            Text("Atualizar", style = MaterialTheme.typography.titleSmall)
                        }
                    }

                    when (briefingState) {
                        is BriefingState.Idle -> Text(
                            text = "Gere um resumo instantâneo dos melhores alvos visíveis e janelas de observação para sua localização.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        is BriefingState.Loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Consultando efemérides…", style = MaterialTheme.typography.bodySmall)
                        }
                        is BriefingState.Success -> {
                            val b = briefingState.briefing
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(b.headline, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Melhor janela: ${b.bestWindow}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                b.highlights.forEach { itemText ->
                                    Text(
                                        text = "· $itemText",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = b.observationTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is BriefingState.Error -> Text(
                            text = briefingState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Test notification button row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CALENDÁRIO 2027",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onSendTestNotification,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("test_notification_button")
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testar alerta", style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        items(events, key = { it.id }) { event ->
            val alertEnabled = alertMap[event.id]?.enabled == true
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${event.category.labelPt.uppercase()} · ${event.displayDate.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Switch(
                            checked = alertEnabled,
                            onCheckedChange = { onToggleAlert(event, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("event_alert_switch_${event.id}")
                        )
                    }

                    Text(
                        text = event.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = event.peakTimeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = event.constellation.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
