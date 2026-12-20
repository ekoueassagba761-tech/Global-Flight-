package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.ProBillingCycle
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TelemetryMonoLarge
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProPlanScreen(
    policy: EffectiveAccessPolicy,
    currentUser: FirebaseUser?,
    onOpenProfile: () -> Unit,
    onOpenOwnerConfig: () -> Unit,
    onNavigateBack: () -> Unit,
    isSigningIn: Boolean = false,
    authErrorMessage: String? = null,
    onGoogleSignInClick: (Context) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val config = policy.config
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedCycle by remember { mutableStateOf(ProBillingCycle.ANNUAL) }
    var copiedUid by remember { mutableStateOf(false) }

    val safeCheckoutUrl = remember(config.proCheckoutUrl) {
        AppConfig.validateOptionalHttpsUrl(config.proCheckoutUrl)?.takeIf { it.isNotBlank() }
    }

    val tierLabelRes: Int
    val tierTint: Color
    when {
        policy.hasFullOwnerAccess -> {
            tierLabelRes = R.string.pro_tier_owner
            tierTint = AmberAltitude
        }
        policy.hasProAccess -> {
            tierLabelRes = R.string.pro_tier_pro
            tierTint = EmeraldAirborne
        }
        policy.userEntitlement != null && !policy.userEntitlement.entitlementActive -> {
            tierLabelRes = R.string.pro_tier_paused
            tierTint = AmberAltitude
        }
        else -> {
            tierLabelRes = R.string.pro_tier_free
            tierTint = SkyCyan
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = stringResource(R.string.pro_plan_kicker),
                        style = TelemetryMonoSmall,
                        color = AmberAltitude
                    )
                    Text(
                        text = config.proPlanName.ifBlank { stringResource(R.string.pro_plan_title) },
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
                        .testTag("pro_plan_back_button")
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
                if (policy.hasFullOwnerAccess) {
                    item(key = "owner_no_premium_notice") {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = AmberAltitude.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("pro_owner_no_premium_banner")
                        ) {
                            Text(
                                text = stringResource(R.string.pro_owner_no_premium_notice),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmberAltitude,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    }
                }

                if (!config.proPlanEnabled && policy.isOwner) {
                    item(key = "pro_disabled_notice") {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = AmberAltitude.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberAltitude.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = stringResource(R.string.pro_disabled_notice),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmberAltitude,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    }
                }

                // Hero Plan Status Card
                item(key = "pro_hero") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f)
                        ),
                        border = BorderStroke(1.2.dp, tierTint.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = tierTint,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = config.proPlanName.ifBlank {
                                            stringResource(R.string.pro_plan_title)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = tierTint.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, tierTint.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = stringResource(tierLabelRes),
                                        style = TelemetryMonoSmall,
                                        color = tierTint,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (config.proPlanSubtitle.isNotBlank()) {
                                Text(
                                    text = config.proPlanSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            policy.userEntitlement?.takeIf { it.entitlementActive }?.let { entitlement ->
                                val cycleLabel = when (entitlement.parsedCycle) {
                                    ProBillingCycle.MONTHLY -> stringResource(R.string.pro_cycle_monthly)
                                    ProBillingCycle.ANNUAL -> stringResource(R.string.pro_cycle_annual)
                                    ProBillingCycle.LIFETIME -> stringResource(R.string.pro_cycle_lifetime)
                                }
                                Text(
                                    text = stringResource(R.string.pro_entry_card_subtitle_active, cycleLabel),
                                    style = TelemetryMonoSmall,
                                    color = EmeraldAirborne
                                )
                            }
                        }
                    }
                }

                // Billing Cycle Picker Cards
                item(key = "billing_cycles") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BillingPlanOptionCard(
                            title = stringResource(R.string.pro_cycle_monthly),
                            priceLabel = config.proMonthlyPriceLabel.ifBlank { "—" },
                            badgeLabel = null,
                            sku = config.proMonthlyProductId,
                            selected = selectedCycle == ProBillingCycle.MONTHLY,
                            onClick = { selectedCycle = ProBillingCycle.MONTHLY },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pro_cycle_monthly")
                        )
                        BillingPlanOptionCard(
                            title = stringResource(R.string.pro_cycle_annual),
                            priceLabel = config.proAnnualPriceLabel.ifBlank { "—" },
                            badgeLabel = config.proAnnualBadge.takeIf { it.isNotBlank() },
                            sku = config.proYearlyProductId,
                            selected = selectedCycle == ProBillingCycle.ANNUAL,
                            onClick = { selectedCycle = ProBillingCycle.ANNUAL },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pro_cycle_annual")
                        )
                    }
                }

                // Feature Matrix Card
                item(key = "feature_matrix") {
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
                            Text(
                                text = stringResource(R.string.pro_included_features),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            ProFeatureMatrixRow(
                                icon = Icons.Default.LiveTv,
                                label = stringResource(R.string.pro_feature_live_video),
                                freeIncluded = config.showLiveVideoToUsers,
                                proIncluded = config.proIncludesLiveVideo
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Radio,
                                label = stringResource(R.string.pro_feature_radio_signals),
                                freeIncluded = config.showRadioSignalsToUsers,
                                proIncluded = config.proIncludesRadioSignals
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Security,
                                label = stringResource(R.string.pro_feature_restricted_hubs),
                                freeIncluded = config.showRestrictedHubsToUsers,
                                proIncluded = config.proIncludesRestrictedHubs
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Cloud,
                                label = stringResource(R.string.pro_feature_weather),
                                freeIncluded = config.showWeatherToUsers,
                                proIncluded = config.proIncludesWeatherOverlay
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Analytics,
                                label = stringResource(R.string.pro_feature_analytics),
                                freeIncluded = config.showAnalyticsToUsers,
                                proIncluded = config.proIncludesAnalytics
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Link,
                                label = stringResource(R.string.pro_feature_custom_urls),
                                freeIncluded = config.allowUserCustomUrls,
                                proIncluded = config.proIncludesCustomUrls
                            )
                            ProFeatureMatrixRow(
                                icon = Icons.Default.Block,
                                label = stringResource(R.string.pro_feature_ad_free),
                                freeIncluded = !config.monetizationEnabled,
                                proIncluded = config.proRemovesAds
                            )
                        }
                    }
                }

                // Checkout CTA (only shown to non-owner users when Owner configures a validated HTTPS URL)
                if (!policy.hasFullOwnerAccess && safeCheckoutUrl != null) {
                    item(key = "checkout_cta") {
                        val activeSku = if (selectedCycle == ProBillingCycle.ANNUAL) {
                            config.proYearlyProductId
                        } else {
                            config.proMonthlyProductId
                        }
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeCheckoutUrl))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("pro_checkout_cta_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = buildString {
                                    append(stringResource(R.string.pro_checkout_cta))
                                    if (activeSku.isNotBlank()) {
                                        append(" • ")
                                        append(
                                            if (selectedCycle == ProBillingCycle.ANNUAL) {
                                                config.proAnnualPriceLabel
                                            } else {
                                                config.proMonthlyPriceLabel
                                            }
                                        )
                                    }
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Account Activation ID / Sign-In Link Card (only for regular users, never Owner)
                if (!policy.hasFullOwnerAccess) {
                    item(key = "uid_activation") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        ),
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.pro_uid_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (currentUser != null) {
                                Text(
                                    text = stringResource(R.string.pro_uid_card_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = currentUser.uid,
                                            style = TelemetryMonoSmall,
                                            color = SkyCyan,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FilledTonalButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(currentUser.uid))
                                                copiedUid = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("pro_copy_uid_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(
                                                    if (copiedUid) R.string.pro_uid_copied
                                                    else R.string.pro_uid_copy
                                                )
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.pro_sign_in_required),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!authErrorMessage.isNullOrBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Text(
                                            text = authErrorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                GoogleSignInButton(
                                    onClick = { onGoogleSignInClick(context) },
                                    isLoading = isSigningIn,
                                    testTag = "pro_google_sign_in_button"
                                )
                                OutlinedButton(
                                    onClick = onOpenProfile,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("pro_open_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.pro_open_profile_action))
                                }
                            }
                        }
                    }
                }
                }

                if (policy.isOwner) {
                    item(key = "owner_shortcut") {
                        OutlinedButton(
                            onClick = onOpenOwnerConfig,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(bottom = 12.dp)
                                .testTag("pro_open_owner_config_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = AmberAltitude,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.pro_open_owner_config))
                        }
                    }
                } else {
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun BillingPlanOptionCard(
    title: String,
    priceLabel: String,
    badgeLabel: String?,
    sku: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 112.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                SkyCyan.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SkyCyan else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) SkyCyan else MaterialTheme.colorScheme.onSurface
                )
                if (!badgeLabel.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = EmeraldAirborne.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = TelemetryMonoSmall,
                            color = EmeraldAirborne,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = priceLabel,
                style = TelemetryMonoLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            if (sku.isNotBlank()) {
                Text(
                    text = stringResource(R.string.pro_play_sku_label, sku),
                    style = TelemetryMonoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProFeatureMatrixRow(
    icon: ImageVector,
    label: String,
    freeIncluded: Boolean,
    proIncluded: Boolean
) {
    val badgeRes: Int
    val badgeColor: Color
    val statusIcon: ImageVector
    when {
        freeIncluded -> {
            badgeRes = R.string.pro_status_free_for_all
            badgeColor = SkyCyan
            statusIcon = Icons.Default.CheckCircle
        }
        proIncluded -> {
            badgeRes = R.string.pro_status_included
            badgeColor = EmeraldAirborne
            statusIcon = Icons.Default.CheckCircle
        }
        else -> {
            badgeRes = R.string.pro_status_owner_only
            badgeColor = MaterialTheme.colorScheme.onSurfaceVariant
            statusIcon = Icons.Default.Lock
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = badgeColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = MaterialTheme.shapes.small,
            color = badgeColor.copy(alpha = 0.14f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(badgeRes),
                    style = TelemetryMonoSmall,
                    color = badgeColor
                )
            }
        }
    }
}

@Composable
fun ProPlanSummaryEntryCard(
    policy: EffectiveAccessPolicy,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val tierTint: Color
    val tierLabelRes: Int
    when {
        policy.hasFullOwnerAccess -> {
            tierTint = AmberAltitude
            tierLabelRes = R.string.pro_tier_owner
        }
        policy.hasProAccess -> {
            tierTint = EmeraldAirborne
            tierLabelRes = R.string.pro_tier_pro
        }
        policy.userEntitlement != null && !policy.userEntitlement.entitlementActive -> {
            tierTint = AmberAltitude
            tierLabelRes = R.string.pro_tier_paused
        }
        else -> {
            tierTint = SkyCyan
            tierLabelRes = R.string.pro_tier_free
        }
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = tierTint.copy(alpha = 0.12f)
        ),
        border = BorderStroke(1.dp, tierTint.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = tierTint,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = policy.config.proPlanName.ifBlank {
                            stringResource(R.string.pro_plan_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tierTint.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = stringResource(tierLabelRes),
                            style = TelemetryMonoSmall,
                            color = tierTint,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (policy.hasProAccess) {
                        policy.config.proPlanSubtitle.ifBlank {
                            stringResource(R.string.pro_entry_card_subtitle_upgrade)
                        }
                    } else {
                        stringResource(R.string.pro_entry_card_subtitle_upgrade)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tierTint
            )
        }
    }
}
