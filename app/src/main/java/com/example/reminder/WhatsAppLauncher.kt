package com.example.reminder

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.prefs.WhatsAppVariant
import com.example.data.sync.PhoneNormalizer
import java.net.URLEncoder

object WhatsAppLauncher {

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun detectInstalledVariants(context: Context): List<WhatsAppVariant> {
        return WhatsAppVariant.entries.filter { isPackageInstalled(context, it.packageName) }
    }

    fun buildSendIntent(
        context: Context,
        rawPhone: String,
        message: String,
        defaultCountryCode: String,
        preferredVariant: WhatsAppVariant,
    ): Intent {
        val normalizedPhone = PhoneNormalizer.normalizeForWhatsApp(rawPhone, defaultCountryCode)
        val encodedText = URLEncoder.encode(message, Charsets.UTF_8.name())
        val uriString = if (normalizedPhone.isNotBlank()) {
            "https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encodedText"
        } else {
            "https://api.whatsapp.com/send?text=$encodedText"
        }
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val targetPackage = when {
            isPackageInstalled(context, preferredVariant.packageName) -> preferredVariant.packageName
            isPackageInstalled(context, WhatsAppVariant.STANDARD.packageName) -> WhatsAppVariant.STANDARD.packageName
            isPackageInstalled(context, WhatsAppVariant.BUSINESS.packageName) -> WhatsAppVariant.BUSINESS.packageName
            else -> null
        }

        if (targetPackage != null) {
            intent.setPackage(targetPackage)
        }
        return intent
    }

    fun launchWhatsApp(
        context: Context,
        rawPhone: String,
        message: String,
        defaultCountryCode: String,
        preferredVariant: WhatsAppVariant,
    ): Boolean {
        val intent = buildSendIntent(context, rawPhone, message, defaultCountryCode, preferredVariant)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            // Fallback to generic web link without explicit package
            val fallback = Intent(Intent.ACTION_VIEW, intent.data).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }
}
