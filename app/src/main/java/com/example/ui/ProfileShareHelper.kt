package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import com.example.data.model.AppConfig
import java.util.Locale

object ProfileShareHelper {

    const val OFFICIAL_SITE_URL =
        "https://ais-pre-rg2rii2ar7xgabkrlg646a-160813591152.europe-west2.run.app"

    enum class ShareLaunchOutcome {
        LAUNCHED_EXTERNAL,
        COPIED_FALLBACK,
        FAILED
    }

    data class PublicProfileShareInfo(
        val displayName: String,
        val username: String,
        val callsign: String,
        val roleLabel: String,
        val homeAirport: String,
        val preferredSectorLabel: String,
        val siteUrl: String = OFFICIAL_SITE_URL
    )

    fun resolveOfficialSiteUrl(candidateUrl: String? = null): String {
        val validated = AppConfig.validateOptionalHttpsUrl(candidateUrl.orEmpty())
            ?.takeIf { it.isNotBlank() }
        return validated ?: OFFICIAL_SITE_URL
    }

    private tailrec fun resolveLaunchContext(context: Context): Context = when (context) {
        is Activity -> context
        is ContextWrapper -> resolveLaunchContext(context.baseContext)
        else -> context
    }

    fun buildProfileShareSubject(
        info: PublicProfileShareInfo,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): String {
        val cleanCallsign = info.callsign.trim()
        val cleanName = info.displayName.trim().ifBlank { "Aviator" }
        return if (isFrench) {
            if (cleanCallsign.isNotBlank()) {
                "Profil Global Flight • $cleanCallsign ($cleanName)"
            } else {
                "Profil Global Flight • $cleanName"
            }
        } else {
            if (cleanCallsign.isNotBlank()) {
                "Global Flight Profile • $cleanCallsign ($cleanName)"
            } else {
                "Global Flight Profile • $cleanName"
            }
        }
    }

    fun buildProfileShareText(
        info: PublicProfileShareInfo,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): String {
        val safeUrl = resolveOfficialSiteUrl(info.siteUrl)
        val cleanName = info.displayName.trim().ifBlank { "Aviator" }
        val cleanUsername = info.username.trim().removePrefix("@")
        val cleanCallsign = info.callsign.trim().uppercase()
        val cleanRole = info.roleLabel.trim()
        val cleanAirport = info.homeAirport.trim().uppercase()
        val cleanSector = info.preferredSectorLabel.trim()

        val lines = mutableListOf<String>()
        if (isFrench) {
            lines += "Suivez mon profil aviateur sur Global Flight Tracking"
            val identityLine = if (cleanUsername.isNotBlank()) {
                "$cleanName (@$cleanUsername)"
            } else {
                cleanName
            }
            lines += "Pilote / Spotter : $identityLine"
            if (cleanCallsign.isNotBlank()) {
                lines += "Indicatif : $cleanCallsign"
            }
            if (cleanRole.isNotBlank()) {
                lines += "Rôle : $cleanRole"
            }
            if (cleanAirport.isNotBlank()) {
                lines += "Aéroport d’attache : $cleanAirport"
            }
            if (cleanSector.isNotBlank()) {
                lines += "Secteur radar favori : $cleanSector"
            }
            lines += "Site officiel & publications : $safeUrl"
        } else {
            lines += "Check out my aviator profile on Global Flight Tracking"
            val identityLine = if (cleanUsername.isNotBlank()) {
                "$cleanName (@$cleanUsername)"
            } else {
                cleanName
            }
            lines += "Aviator: $identityLine"
            if (cleanCallsign.isNotBlank()) {
                lines += "Callsign: $cleanCallsign"
            }
            if (cleanRole.isNotBlank()) {
                lines += "Role: $cleanRole"
            }
            if (cleanAirport.isNotBlank()) {
                lines += "Home Airport: $cleanAirport"
            }
            if (cleanSector.isNotBlank()) {
                lines += "Preferred Radar Sector: $cleanSector"
            }
            lines += "Official Site & Publications: $safeUrl"
        }
        return lines.joinToString(separator = "\n")
    }

    fun buildSiteShareSubject(
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): String = if (isFrench) {
        "Global Flight Tracking — Site Officiel"
    } else {
        "Global Flight Tracking — Official Site"
    }

    fun buildSiteShareText(
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true),
        siteUrl: String = OFFICIAL_SITE_URL
    ): String {
        val safeUrl = resolveOfficialSiteUrl(siteUrl)
        return if (isFrench) {
            "Découvrez Global Flight Tracking en direct (radar ADS-B, vols & publications) : $safeUrl"
        } else {
            "Explore Global Flight Tracking live (ADS-B radar, flights & publications): $safeUrl"
        }
    }

    fun createShareSendIntent(
        subject: String,
        shareText: String
    ): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TITLE, subject)
        putExtra(Intent.EXTRA_TEXT, shareText)
        clipData = ClipData.newPlainText(subject, shareText)
    }

    fun createShareChooserIntent(
        context: Context,
        subject: String,
        shareText: String,
        chooserTitle: String
    ): Intent {
        val launchContext = resolveLaunchContext(context)
        val sendIntent = createShareSendIntent(subject, shareText)
        return Intent.createChooser(sendIntent, chooserTitle).apply {
            if (launchContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun createOpenSiteIntent(
        context: Context,
        siteUrl: String = OFFICIAL_SITE_URL
    ): Intent {
        val launchContext = resolveLaunchContext(context)
        val safeUrl = resolveOfficialSiteUrl(siteUrl)
        return Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (launchContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    private fun queryExternalHandlers(context: Context, intent: Intent): List<ResolveInfo> {
        val pm = context.packageManager
        val matches = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrDefault(emptyList())
        return matches.filter { it.activityInfo?.packageName != context.packageName }
    }

    fun hasExternalHandlers(context: Context, intent: Intent): Boolean =
        queryExternalHandlers(context, intent).isNotEmpty()

    fun launchSystemShare(
        context: Context,
        subject: String,
        shareText: String,
        chooserTitle: String
    ): ShareLaunchOutcome {
        val launchContext = resolveLaunchContext(context)
        val sendIntent = createShareSendIntent(subject, shareText)
        if (!hasExternalHandlers(launchContext, sendIntent)) {
            return if (copyText(launchContext, subject, shareText)) {
                ShareLaunchOutcome.COPIED_FALLBACK
            } else {
                ShareLaunchOutcome.FAILED
            }
        }
        val chooser = createShareChooserIntent(launchContext, subject, shareText, chooserTitle)
        return runCatching {
            launchContext.startActivity(chooser)
            ShareLaunchOutcome.LAUNCHED_EXTERNAL
        }.getOrElse {
            if (copyText(launchContext, subject, shareText)) {
                ShareLaunchOutcome.COPIED_FALLBACK
            } else {
                ShareLaunchOutcome.FAILED
            }
        }
    }

    fun shareProfileWithOutcome(
        context: Context,
        info: PublicProfileShareInfo,
        chooserTitle: String,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): ShareLaunchOutcome {
        val subject = buildProfileShareSubject(info, isFrench)
        val body = buildProfileShareText(info, isFrench)
        return launchSystemShare(context, subject, body, chooserTitle)
    }

    fun shareSiteWithOutcome(
        context: Context,
        chooserTitle: String,
        siteUrl: String = OFFICIAL_SITE_URL,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): ShareLaunchOutcome {
        val subject = buildSiteShareSubject(isFrench)
        val body = buildSiteShareText(isFrench, siteUrl)
        return launchSystemShare(context, subject, body, chooserTitle)
    }

    fun shareProfile(
        context: Context,
        info: PublicProfileShareInfo,
        chooserTitle: String,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): Boolean = shareProfileWithOutcome(context, info, chooserTitle, isFrench) != ShareLaunchOutcome.FAILED

    fun shareSite(
        context: Context,
        chooserTitle: String,
        siteUrl: String = OFFICIAL_SITE_URL,
        isFrench: Boolean = Locale.getDefault().language.equals("fr", ignoreCase = true)
    ): Boolean = shareSiteWithOutcome(context, chooserTitle, siteUrl, isFrench) != ShareLaunchOutcome.FAILED

    fun openOfficialSiteWithOutcome(
        context: Context,
        siteUrl: String = OFFICIAL_SITE_URL
    ): ShareLaunchOutcome {
        val launchContext = resolveLaunchContext(context)
        val safeUrl = resolveOfficialSiteUrl(siteUrl)
        val intent = createOpenSiteIntent(launchContext, safeUrl)
        if (!hasExternalHandlers(launchContext, intent)) {
            return if (copyOfficialSiteLink(launchContext, safeUrl)) {
                ShareLaunchOutcome.COPIED_FALLBACK
            } else {
                ShareLaunchOutcome.FAILED
            }
        }
        return runCatching {
            launchContext.startActivity(intent)
            ShareLaunchOutcome.LAUNCHED_EXTERNAL
        }.getOrElse {
            if (copyOfficialSiteLink(launchContext, safeUrl)) {
                ShareLaunchOutcome.COPIED_FALLBACK
            } else {
                ShareLaunchOutcome.FAILED
            }
        }
    }

    fun openOfficialSite(
        context: Context,
        siteUrl: String = OFFICIAL_SITE_URL
    ): Boolean = openOfficialSiteWithOutcome(context, siteUrl) != ShareLaunchOutcome.FAILED

    fun copyText(
        context: Context,
        label: String,
        text: String
    ): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        return runCatching {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }

    fun copyOfficialSiteLink(
        context: Context,
        siteUrl: String = OFFICIAL_SITE_URL
    ): Boolean {
        val safeUrl = resolveOfficialSiteUrl(siteUrl)
        return copyText(context, "Global Flight Official Site", safeUrl)
    }
}
