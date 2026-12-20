package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.AppConfigBounds
import com.example.data.model.ProBillingCycle
import com.example.data.model.ProEntitlement
import com.example.ui.OwnerEditorUiState
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoSmall

@Composable
internal fun ProPlanConfigCard(
    draft: AppConfig,
    onUpdateDraft: ((AppConfig) -> AppConfig) -> Unit,
    onOpenProPreview: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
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
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = AmberAltitude
                )
                Column {
                    Text(
                        text = stringResource(R.string.owner_pro_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.owner_pro_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_toggle_pro_enabled),
                checked = draft.proPlanEnabled,
                testTag = "toggle_pro_plan_enabled",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proPlanEnabled = checked) }
                }
            )

            OutlinedTextField(
                value = draft.proPlanName,
                onValueChange = { v ->
                    onUpdateDraft { it.copy(proPlanName = v.take(AppConfigBounds.MAX_PRO_NAME)) }
                },
                label = { Text(stringResource(R.string.owner_field_pro_name)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_input_pro_name")
            )

            OutlinedTextField(
                value = draft.proPlanSubtitle,
                onValueChange = { v ->
                    onUpdateDraft { it.copy(proPlanSubtitle = v.take(AppConfigBounds.MAX_SUBTITLE)) }
                },
                label = { Text(stringResource(R.string.owner_field_pro_subtitle)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.proMonthlyPriceLabel,
                    onValueChange = { v ->
                        onUpdateDraft { it.copy(proMonthlyPriceLabel = v.take(AppConfigBounds.MAX_PRO_PRICE)) }
                    },
                    label = { Text(stringResource(R.string.owner_field_pro_monthly_price)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_input_pro_monthly_price")
                )
                OutlinedTextField(
                    value = draft.proAnnualPriceLabel,
                    onValueChange = { v ->
                        onUpdateDraft { it.copy(proAnnualPriceLabel = v.take(AppConfigBounds.MAX_PRO_PRICE)) }
                    },
                    label = { Text(stringResource(R.string.owner_field_pro_annual_price)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_input_pro_annual_price")
                )
            }

            OutlinedTextField(
                value = draft.proAnnualBadge,
                onValueChange = { v ->
                    onUpdateDraft { it.copy(proAnnualBadge = v.take(AppConfigBounds.MAX_BADGE)) }
                },
                label = { Text(stringResource(R.string.owner_field_pro_annual_badge)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.proMonthlyProductId,
                    onValueChange = { v ->
                        onUpdateDraft { it.copy(proMonthlyProductId = v.take(AppConfigBounds.MAX_PRO_SKU)) }
                    },
                    label = { Text(stringResource(R.string.owner_field_pro_monthly_sku)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = draft.proYearlyProductId,
                    onValueChange = { v ->
                        onUpdateDraft { it.copy(proYearlyProductId = v.take(AppConfigBounds.MAX_PRO_SKU)) }
                    },
                    label = { Text(stringResource(R.string.owner_field_pro_yearly_sku)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = draft.proCheckoutUrl,
                onValueChange = { v ->
                    onUpdateDraft { it.copy(proCheckoutUrl = v.take(AppConfigBounds.MAX_URL)) }
                },
                label = { Text(stringResource(R.string.owner_field_pro_checkout_url)) },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_input_pro_checkout_url")
            )

            Text(
                text = stringResource(R.string.owner_pro_features_label),
                style = MaterialTheme.typography.labelLarge,
                color = SkyCyan
            )

            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_live),
                checked = draft.proIncludesLiveVideo,
                testTag = "toggle_pro_inc_live",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesLiveVideo = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_radio),
                checked = draft.proIncludesRadioSignals,
                testTag = "toggle_pro_inc_radio",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesRadioSignals = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_restricted),
                checked = draft.proIncludesRestrictedHubs,
                testTag = "toggle_pro_inc_restricted",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesRestrictedHubs = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_weather),
                checked = draft.proIncludesWeatherOverlay,
                testTag = "toggle_pro_inc_weather",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesWeatherOverlay = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_analytics),
                checked = draft.proIncludesAnalytics,
                testTag = "toggle_pro_inc_analytics",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesAnalytics = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_inc_custom_urls),
                checked = draft.proIncludesCustomUrls,
                testTag = "toggle_pro_inc_custom_urls",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proIncludesCustomUrls = checked) }
                }
            )
            OwnerConfigToggleRow(
                label = stringResource(R.string.owner_pro_removes_ads),
                checked = draft.proRemovesAds,
                testTag = "toggle_pro_removes_ads",
                onCheckedChange = { checked ->
                    onUpdateDraft { it.copy(proRemovesAds = checked) }
                }
            )

            OutlinedButton(
                onClick = onOpenProPreview,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("owner_preview_pro_screen_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.owner_preview_pro_screen))
            }
        }
    }
}

@Composable
internal fun ProMembersCard(
    editorState: OwnerEditorUiState,
    proEntitlements: List<ProEntitlement>,
    onGrantOrUpdateProMember: (String, ProBillingCycle, Boolean) -> Unit,
    onRevokeProMember: (String) -> Unit,
    activeProOnly: Boolean = false,
    hasMoreEntitlements: Boolean = false,
    isLoadingMoreEntitlements: Boolean = false,
    onSetActiveProOnly: (Boolean) -> Unit = {},
    onLoadMoreEntitlements: () -> Unit = {}
) {
    var targetUidInput by remember { mutableStateOf("") }
    var selectedCycle by remember { mutableStateOf(ProBillingCycle.ANNUAL) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, EmeraldAirborne.copy(alpha = 0.45f))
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
                    imageVector = Icons.Default.GroupAdd,
                    contentDescription = null,
                    tint = EmeraldAirborne
                )
                Column {
                    Text(
                        text = stringResource(R.string.owner_pro_members_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.owner_pro_members_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = targetUidInput,
                onValueChange = { targetUidInput = it.take(128) },
                label = { Text(stringResource(R.string.owner_field_member_uid)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_input_member_uid")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProBillingCycle.entries.forEach { cycle ->
                    val labelRes = when (cycle) {
                        ProBillingCycle.MONTHLY -> R.string.pro_cycle_monthly
                        ProBillingCycle.ANNUAL -> R.string.pro_cycle_annual
                        ProBillingCycle.LIFETIME -> R.string.pro_cycle_lifetime
                    }
                    FilterChip(
                        selected = selectedCycle == cycle,
                        onClick = { selectedCycle = cycle },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("owner_member_cycle_${cycle.name.lowercase()}")
                    )
                }
            }

            Button(
                onClick = {
                    onGrantOrUpdateProMember(targetUidInput, selectedCycle, true)
                    if (ProEntitlement.isValidTargetUid(targetUidInput)) {
                        targetUidInput = ""
                    }
                },
                enabled = !editorState.isUpdatingMember,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("owner_grant_pro_button")
            ) {
                if (editorState.isUpdatingMember) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.owner_grant_pro_action))
            }

            if (!editorState.memberErrorMessage.isNullOrBlank()) {
                Text(
                    text = editorState.memberErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = SquawkRed
                )
            }
            if (!editorState.memberStatusMessage.isNullOrBlank()) {
                Text(
                    text = editorState.memberStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldAirborne
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !activeProOnly,
                    onClick = { onSetActiveProOnly(false) },
                    label = { Text(stringResource(R.string.owner_pro_filter_all)) },
                    modifier = Modifier.testTag("owner_pro_filter_all")
                )
                FilterChip(
                    selected = activeProOnly,
                    onClick = { onSetActiveProOnly(true) },
                    label = { Text(stringResource(R.string.owner_pro_filter_active)) },
                    modifier = Modifier.testTag("owner_pro_filter_active")
                )
            }

            if (proEntitlements.isEmpty()) {
                Text(
                    text = stringResource(R.string.owner_pro_members_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    proEntitlements.forEach { member ->
                        val uid = member.userId.ifBlank { member.id }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uid,
                                        style = TelemetryMonoSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = member.parsedCycle.name,
                                            style = TelemetryMonoSmall,
                                            color = SkyCyan
                                        )
                                        Text(
                                            text = stringResource(
                                                if (member.entitlementActive) R.string.owner_pro_member_active
                                                else R.string.owner_pro_member_paused
                                            ),
                                            style = TelemetryMonoSmall,
                                            color = if (member.entitlementActive) EmeraldAirborne else AmberAltitude,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        onGrantOrUpdateProMember(
                                            uid,
                                            member.parsedCycle,
                                            !member.entitlementActive
                                        )
                                    },
                                    enabled = !editorState.isUpdatingMember,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (member.entitlementActive) R.string.owner_pro_member_pause
                                            else R.string.owner_pro_member_activate
                                        )
                                    )
                                }

                                IconButton(
                                    onClick = { onRevokeProMember(uid) },
                                    enabled = !editorState.isUpdatingMember,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("revoke_pro_$uid")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.owner_pro_member_revoke),
                                        tint = SquawkRed
                                    )
                                }
                            }
                        }
                    }

                    if (hasMoreEntitlements) {
                        OutlinedButton(
                            onClick = onLoadMoreEntitlements,
                            enabled = !isLoadingMoreEntitlements,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("owner_load_more_pro_button")
                        ) {
                            if (isLoadingMoreEntitlements) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.owner_pro_load_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OwnerConfigToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
