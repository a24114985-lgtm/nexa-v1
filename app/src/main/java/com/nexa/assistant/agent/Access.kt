package com.nexa.assistant.agent

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nexa.assistant.services.NexaAccessibilityService

/** Checks whether Android itself has granted what each capability needs. */
object Access {

    fun runtimePerms(cap: Capability): List<String> = when (cap) {
        Capability.CALLS -> listOf(Manifest.permission.CALL_PHONE)
        Capability.CONTACTS -> listOf(Manifest.permission.READ_CONTACTS)
        Capability.SMS -> listOf(Manifest.permission.SEND_SMS)
        else -> emptyList()
    }

    fun missing(ctx: Context, cap: Capability): List<String> =
        runtimePerms(cap).filter {
            ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
        }

    fun hasMic(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun accessibilityOn(ctx: Context): Boolean {
        if (NexaAccessibilityService.instance != null) return true
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val cn = ComponentName(ctx, NexaAccessibilityService::class.java)
        return enabled.split(':').any {
            it.equals(cn.flattenToString(), ignoreCase = true) ||
                it.equals(cn.flattenToShortString(), ignoreCase = true)
        }
    }

    fun notificationAccessOn(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    /** True when Android-level access for this capability is in place. */
    fun androidGranted(ctx: Context, cap: Capability): Boolean = when (cap) {
        Capability.SCREEN -> accessibilityOn(ctx)
        Capability.NOTIFICATIONS -> notificationAccessOn(ctx)
        else -> missing(ctx, cap).isEmpty()
    }
}
