package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.AppConfigBounds
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.OWNER_ADMIN_EMAIL
import com.example.data.model.OwnerPreviewMode
import com.example.data.model.ProBillingCycle
import com.example.data.model.ProEntitlement
import com.example.ui.OwnerEditorUiState
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerConfigScreen(
    policy: EffectiveAccessPolicy,
    editorState: OwnerEditorUiState,
    proEntitlements: List<ProEntitlement>,
    onSetPreviewMode: (OwnerPreviewMode) -> Unit,
    onUpdateDraft: ((AppConfig) -> AppConfig) -> Unit,
    onResetDraft: () -> Unit,
    onPublishConfig: () -> Unit,
    onGrantOrUpdateProMember: (String, ProBillingCycle, Boolean) -> Unit,
    onRevokeProMember: (String) -> Unit,
    onOpenProPreview: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    activeProOnly: Boolean = false,
    hasMoreEntitlements: Boolean = false,
    isLoadingMoreEntitlements: Boolean = false,
    onSetActiveProOnly: (Boolean) -> Unit = {},
    onLoadMoreEntitlements: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = stringResource(R.string.owner_console_kicker),
                        style = TelemetryMonoSmall,
                        color = AmberAltitude
                    )
                    Text(
                        text = stringResource(R.string.owner_console_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("owner_console_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        if (!policy.isOwner) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(1.dp, SquawkRed.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = SquawkRed,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.owner_access_denied),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.cd_navigate_back))
                        }
                    }
                }
            }
            return
        }

        val draft = editorState.draft

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Verified Owner Status + Preview Toggle
                item(key = "owner_status") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                        ),
                        border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.6f))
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = AmberAltitude
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.owner_verified_badge),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = OWNER_ADMIN_EMAIL,
                                            style = TelemetryMonoSmall,
                                            color = SkyCyan
                                        )
                                    }
                                }

                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (policy.isOnline) {
                                        EmeraldAirborne.copy(alpha = 0.16f)
                                    } else {
                                        SquawkRed.copy(alpha = 0.16f)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (policy.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                                            contentDescription = null,
                                            tint = if (policy.isOnline) EmeraldAirborne else SquawkRed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                if (policy.isOnline) R.string.owner_net_online
                                                else R.string.owner_net_offline
                                            ),
                                            style = TelemetryMonoSmall,
                                            color = if (policy.isOnline) EmeraldAirborne else SquawkRed
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.owner_preview_mode_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.owner_preview_mode_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = policy.previewMode == OwnerPreviewMode.OWNER_FULL,
                                        onClick = { onSetPreviewMode(OwnerPreviewMode.OWNER_FULL) },
                                        label = { Text(stringResource(R.string.owner_preview_chip_owner)) },
                                        modifier = Modifier.testTag("owner_preview_chip_owner")
                                    )
                                    FilterChip(
                                        selected = policy.previewMode == OwnerPreviewMode.FREE_USER,
                                        onClick = { onSetPreviewMode(OwnerPreviewMode.FREE_USER) },
                                        label = { Text(stringResource(R.string.owner_preview_chip_free)) },
                                        modifier = Modifier.testTag("owner_preview_chip_free")
                                    )
                                    FilterChip(
                                        selected = policy.previewMode == OwnerPreviewMode.PRO_USER,
                                        onClick = { onSetPreviewMode(OwnerPreviewMode.PRO_USER) },
                                        label = { Text(stringResource(R.string.owner_preview_chip_pro)) },
                                        modifier = Modifier.testTag("owner_preview_chip_pro")
                                    )
                                }
                            }
                        }
                    }
                }

                // User Feature Visibility Controls
                item(key = "user_visibility") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = SkyCyan
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.owner_visibility_section),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.owner_visibility_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_live_video),
                                checked = draft.showLiveVideoToUsers,
                                testTag = "toggle_user_live_video",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(showLiveVideoToUsers = checked) }
                                }
                            )
                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_radio_signals),
                                checked = draft.showRadioSignalsToUsers,
                                testTag = "toggle_user_radio",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(showRadioSignalsToUsers = checked) }
                                }
                            )
                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_restricted_hubs),
                                checked = draft.showRestrictedHubsToUsers,
                                testTag = "toggle_user_restricted_hubs",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(showRestrictedHubsToUsers = checked) }
                                }
                            )
                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_weather),
                                checked = draft.showWeatherToUsers,
                                testTag = "toggle_user_weather",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(showWeatherToUsers = checked) }
                                }
                            )
                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_analytics),
                                checked = draft.showAnalyticsToUsers,
                                testTag = "toggle_user_analytics",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(showAnalyticsToUsers = checked) }
                                }
                            )
                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_custom_urls),
                                checked = draft.allowUserCustomUrls,
                                testTag = "toggle_user_custom_urls",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(allowUserCustomUrls = checked) }
                                }
                            )
                        }
                    }
                }

                // Online Monetization Configuration
                item(key = "monetization_config") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MonetizationOn,
                                    contentDescription = null,
                                    tint = EmeraldAirborne
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.owner_monetization_section),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.owner_monetization_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OwnerConfigToggleRow(
                                label = stringResource(R.string.owner_toggle_monetization),
                                checked = draft.monetizationEnabled,
                                testTag = "toggle_monetization_enabled",
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(monetizationEnabled = checked) }
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft.sponsorBadge,
                                    onValueChange = { v ->
                                        onUpdateDraft {
                                            it.copy(sponsorBadge = v.take(AppConfigBounds.MAX_BADGE))
                                        }
                                    },
                                    label = { Text(stringResource(R.string.owner_field_badge)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = draft.sponsorCtaLabel,
                                    onValueChange = { v ->
                                        onUpdateDraft {
                                            it.copy(sponsorCtaLabel = v.take(AppConfigBounds.MAX_CTA))
                                        }
                                    },
                                    label = { Text(stringResource(R.string.owner_field_cta)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = draft.sponsorTitle,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(sponsorTitle = v.take(AppConfigBounds.MAX_TITLE))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_sponsor_title)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_input_sponsor_title")
                            )

                            OutlinedTextField(
                                value = draft.sponsorSubtitle,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(sponsorSubtitle = v.take(AppConfigBounds.MAX_SUBTITLE))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_sponsor_subtitle)) },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = draft.sponsorUrl,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(sponsorUrl = v.take(AppConfigBounds.MAX_URL))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_sponsor_url)) },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_input_sponsor_url")
                            )

                            OutlinedTextField(
                                value = draft.admobAppId,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(admobAppId = v.take(AppConfigBounds.MAX_ADMOB_ID))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_admob_app_id)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = draft.bannerAdUnitId,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(bannerAdUnitId = v.take(AppConfigBounds.MAX_ADMOB_ID))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_admob_banner)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = draft.interstitialAdUnitId,
                                onValueChange = { v ->
                                    onUpdateDraft {
                                        it.copy(interstitialAdUnitId = v.take(AppConfigBounds.MAX_ADMOB_ID))
                                    }
                                },
                                label = { Text(stringResource(R.string.owner_field_admob_interstitial)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Pro Plan Configuration Card
                item(key = "pro_plan_config") {
                    ProPlanConfigCard(
                        draft = draft,
                        onUpdateDraft = onUpdateDraft,
                        onOpenProPreview = onOpenProPreview
                    )
                }

                // Pro Members & UID Entitlements Card
                item(key = "pro_members_entitlements") {
                    ProMembersCard(
                        editorState = editorState,
                        proEntitlements = proEntitlements,
                        onGrantOrUpdateProMember = onGrantOrUpdateProMember,
                        onRevokeProMember = onRevokeProMember,
                        activeProOnly = activeProOnly,
                        hasMoreEntitlements = hasMoreEntitlements,
                        isLoadingMoreEntitlements = isLoadingMoreEntitlements,
                        onSetActiveProOnly = onSetActiveProOnly,
                        onLoadMoreEntitlements = onLoadMoreEntitlements
                    )
                }

                if (!editorState.errorMessage.isNullOrBlank()) {
                    item(key = "owner_error") {
                        Text(
                            text = editorState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SquawkRed
                        )
                    }
                }

                if (editorState.statusMessage == "published") {
                    item(key = "owner_saved") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = EmeraldAirborne
                            )
                            Text(
                                text = stringResource(R.string.owner_publish_success),
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldAirborne,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Publish / Reset Row
                item(key = "owner_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResetDraft,
                            enabled = !editorState.isSaving && editorState.isDirty,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                        ) {
                            Text(stringResource(R.string.radar_filter_reset))
                        }

                        Button(
                            onClick = onPublishConfig,
                            enabled = !editorState.isSaving,
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 50.dp)
                                .testTag("owner_publish_config_button")
                        ) {
                            if (editorState.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.owner_publish_action))
                        }
                    }
                }
            }
        }
    }
}
