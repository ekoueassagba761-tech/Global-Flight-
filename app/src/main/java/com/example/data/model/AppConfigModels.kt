package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val OWNER_ADMIN_EMAIL = "eronixteko761@gmail.com"

fun isVerifiedOwner(user: FirebaseUser?): Boolean =
    user != null &&
        user.isEmailVerified &&
        user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)

enum class ProBillingCycle(val rawValue: String) {
    MONTHLY("MONTHLY"),
    ANNUAL("ANNUAL"),
    LIFETIME("LIFETIME");

    companion object {
        fun fromRaw(raw: String?): ProBillingCycle =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class OwnerPreviewMode {
    OWNER_FULL,
    FREE_USER,
    PRO_USER
}

object AppConfigBounds {
    const val MAX_BADGE = 24
    const val MAX_TITLE = 80
    const val MAX_SUBTITLE = 140
    const val MAX_CTA = 32
    const val MAX_URL = 300
    const val MAX_ADMOB_ID = 64
    const val MAX_PRO_NAME = 40
    const val MAX_PRO_PRICE = 24
    const val MAX_PRO_SKU = 64
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val showLiveVideoToUsers: Boolean = false,
    val showRadioSignalsToUsers: Boolean = false,
    val showRestrictedHubsToUsers: Boolean = false,
    val showAnalyticsToUsers: Boolean = true,
    val showWeatherToUsers: Boolean = true,
    val allowUserCustomUrls: Boolean = false,
    val monetizationEnabled: Boolean = true,
    val sponsorBadge: String = "PARTENAIRE",
    val sponsorTitle: String = "Global Flight Online Partner",
    val sponsorSubtitle: String = "Offres voyage & services aéronautiques lorsque vous êtes connecté.",
    val sponsorCtaLabel: String = "Découvrir",
    val sponsorUrl: String = "",
    val admobAppId: String = "ca-app-pub-3940256099942544~3347511713",
    val bannerAdUnitId: String = "ca-app-pub-3940256099942544/6300978111",
    val interstitialAdUnitId: String = "ca-app-pub-3940256099942544/1033173712",
    val proPlanEnabled: Boolean = true,
    val proPlanName: String = "Global Flight Pro",
    val proPlanSubtitle: String = "Live airport cameras, ATC pilot radio, weather radar & ad-free tracking.",
    val proMonthlyPriceLabel: String = "$9.99 / mo",
    val proAnnualPriceLabel: String = "$79.99 / yr",
    val proAnnualBadge: String = "SAVE 33%",
    val proMonthlyProductId: String = "gf_pro_monthly",
    val proYearlyProductId: String = "gf_pro_yearly",
    val proCheckoutUrl: String = "",
    val proIncludesLiveVideo: Boolean = true,
    val proIncludesRadioSignals: Boolean = true,
    val proIncludesRestrictedHubs: Boolean = true,
    val proIncludesAnalytics: Boolean = true,
    val proIncludesWeatherOverlay: Boolean = true,
    val proIncludesCustomUrls: Boolean = true,
    val proRemovesAds: Boolean = true,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Exclude
    fun normalized(): AppConfig = copy(
        sponsorBadge = sponsorBadge.trim().take(AppConfigBounds.MAX_BADGE),
        sponsorTitle = sponsorTitle.trim().take(AppConfigBounds.MAX_TITLE),
        sponsorSubtitle = sponsorSubtitle.trim().take(AppConfigBounds.MAX_SUBTITLE),
        sponsorCtaLabel = sponsorCtaLabel.trim().take(AppConfigBounds.MAX_CTA),
        sponsorUrl = sponsorUrl.trim().take(AppConfigBounds.MAX_URL),
        admobAppId = admobAppId.trim().take(AppConfigBounds.MAX_ADMOB_ID),
        bannerAdUnitId = bannerAdUnitId.trim().take(AppConfigBounds.MAX_ADMOB_ID),
        interstitialAdUnitId = interstitialAdUnitId.trim().take(AppConfigBounds.MAX_ADMOB_ID),
        proPlanName = proPlanName.trim().take(AppConfigBounds.MAX_PRO_NAME),
        proPlanSubtitle = proPlanSubtitle.trim().take(AppConfigBounds.MAX_SUBTITLE),
        proMonthlyPriceLabel = proMonthlyPriceLabel.trim().take(AppConfigBounds.MAX_PRO_PRICE),
        proAnnualPriceLabel = proAnnualPriceLabel.trim().take(AppConfigBounds.MAX_PRO_PRICE),
        proAnnualBadge = proAnnualBadge.trim().take(AppConfigBounds.MAX_BADGE),
        proMonthlyProductId = proMonthlyProductId.trim().take(AppConfigBounds.MAX_PRO_SKU),
        proYearlyProductId = proYearlyProductId.trim().take(AppConfigBounds.MAX_PRO_SKU),
        proCheckoutUrl = proCheckoutUrl.trim().take(AppConfigBounds.MAX_URL)
    )

    @Exclude
    fun toWriteMap(ownerUid: String): Map<String, Any> {
        val clean = normalized()
        return mapOf(
            "showLiveVideoToUsers" to clean.showLiveVideoToUsers,
            "showRadioSignalsToUsers" to clean.showRadioSignalsToUsers,
            "showRestrictedHubsToUsers" to clean.showRestrictedHubsToUsers,
            "showAnalyticsToUsers" to clean.showAnalyticsToUsers,
            "showWeatherToUsers" to clean.showWeatherToUsers,
            "allowUserCustomUrls" to clean.allowUserCustomUrls,
            "monetizationEnabled" to clean.monetizationEnabled,
            "sponsorBadge" to clean.sponsorBadge,
            "sponsorTitle" to clean.sponsorTitle,
            "sponsorSubtitle" to clean.sponsorSubtitle,
            "sponsorCtaLabel" to clean.sponsorCtaLabel,
            "sponsorUrl" to clean.sponsorUrl,
            "admobAppId" to clean.admobAppId,
            "bannerAdUnitId" to clean.bannerAdUnitId,
            "interstitialAdUnitId" to clean.interstitialAdUnitId,
            "proPlanEnabled" to clean.proPlanEnabled,
            "proPlanName" to clean.proPlanName,
            "proPlanSubtitle" to clean.proPlanSubtitle,
            "proMonthlyPriceLabel" to clean.proMonthlyPriceLabel,
            "proAnnualPriceLabel" to clean.proAnnualPriceLabel,
            "proAnnualBadge" to clean.proAnnualBadge,
            "proMonthlyProductId" to clean.proMonthlyProductId,
            "proYearlyProductId" to clean.proYearlyProductId,
            "proCheckoutUrl" to clean.proCheckoutUrl,
            "proIncludesLiveVideo" to clean.proIncludesLiveVideo,
            "proIncludesRadioSignals" to clean.proIncludesRadioSignals,
            "proIncludesRestrictedHubs" to clean.proIncludesRestrictedHubs,
            "proIncludesAnalytics" to clean.proIncludesAnalytics,
            "proIncludesWeatherOverlay" to clean.proIncludesWeatherOverlay,
            "proIncludesCustomUrls" to clean.proIncludesCustomUrls,
            "proRemovesAds" to clean.proRemovesAds,
            "updatedByUid" to ownerUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        fun validateOptionalHttpsUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            if (trimmed.length > AppConfigBounds.MAX_URL) return null
            if (!trimmed.startsWith("https://", ignoreCase = false)) return null
            if (trimmed.contains(" ") || trimmed.contains("@")) return null
            return trimmed
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ProEntitlement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planCycle: String = ProBillingCycle.MONTHLY.name,
    val entitlementActive: Boolean = false,
    val grantedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val parsedCycle: ProBillingCycle
        get() = ProBillingCycle.fromRaw(planCycle)

    companion object {
        private val VALID_UID_REGEX = Regex("^[a-zA-Z0-9_.-]{1,128}$")

        fun isValidTargetUid(uid: String): Boolean = VALID_UID_REGEX.matches(uid.trim())

        fun toWriteMap(
            targetUserId: String,
            cycle: ProBillingCycle,
            active: Boolean,
            ownerUid: String
        ): Map<String, Any> = mapOf(
            "userId" to targetUserId.trim(),
            "planCycle" to cycle.name,
            "entitlementActive" to active,
            "grantedByUid" to ownerUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

data class ProEntitlementPage(
    val entries: List<ProEntitlement> = emptyList(),
    val lastVisibleSnapshot: com.google.firebase.firestore.DocumentSnapshot? = null,
    val hasMore: Boolean = false
)

data class EffectiveAccessPolicy(
    val isOwner: Boolean = false,
    val previewAsUser: Boolean = false,
    val previewAsPro: Boolean = false,
    val isProUser: Boolean = false,
    val isOnline: Boolean = false,
    val config: AppConfig = AppConfig(),
    val userEntitlement: ProEntitlement? = null
) {
    val previewMode: OwnerPreviewMode
        get() = when {
            isOwner && previewAsPro -> OwnerPreviewMode.PRO_USER
            isOwner && previewAsUser -> OwnerPreviewMode.FREE_USER
            else -> OwnerPreviewMode.OWNER_FULL
        }

    val hasFullOwnerAccess: Boolean
        get() = isOwner && !previewAsUser && !previewAsPro

    val hasProAccess: Boolean
        get() = !hasFullOwnerAccess &&
            config.proPlanEnabled &&
            ((isOwner && previewAsPro) || (!isOwner && isProUser))

    val showLiveVideo: Boolean
        get() = hasFullOwnerAccess ||
            config.showLiveVideoToUsers ||
            (hasProAccess && config.proIncludesLiveVideo)

    val showRadioSignals: Boolean
        get() = hasFullOwnerAccess ||
            config.showRadioSignalsToUsers ||
            (hasProAccess && config.proIncludesRadioSignals)

    val showRestrictedHubs: Boolean
        get() = hasFullOwnerAccess ||
            config.showRestrictedHubsToUsers ||
            (hasProAccess && config.proIncludesRestrictedHubs)

    val showAnalytics: Boolean
        get() = hasFullOwnerAccess ||
            config.showAnalyticsToUsers ||
            (hasProAccess && config.proIncludesAnalytics)

    val showWeatherOverlay: Boolean
        get() = hasFullOwnerAccess ||
            config.showWeatherToUsers ||
            (hasProAccess && config.proIncludesWeatherOverlay)

    val allowCustomUrls: Boolean
        get() = hasFullOwnerAccess ||
            config.allowUserCustomUrls ||
            (hasProAccess && config.proIncludesCustomUrls)

    val showOwnerConsole: Boolean
        get() = isOwner

    val showProPlanEntry: Boolean
        get() = !hasFullOwnerAccess && config.proPlanEnabled

    val canOpenProPlanScreen: Boolean
        get() = showProPlanEntry || isOwner

    val showMonetizationBanner: Boolean
        get() = !hasFullOwnerAccess &&
            !(hasProAccess && config.proRemovesAds) &&
            config.monetizationEnabled &&
            isOnline &&
            config.sponsorTitle.isNotBlank()
}
