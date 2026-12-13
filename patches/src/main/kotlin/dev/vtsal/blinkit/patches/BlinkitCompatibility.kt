package dev.vtsal.blinkit.patches

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

/** Exact audited target shared by all selectable patches. Device approval is tracked separately. */
internal fun blinkitCompatibility() = Compatibility(
    name = "Blinkit",
    packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.45.1",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180451), isExperimental = false))
)
