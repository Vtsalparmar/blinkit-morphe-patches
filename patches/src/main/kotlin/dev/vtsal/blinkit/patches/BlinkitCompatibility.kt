package dev.vtsal.blinkit.patches

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi

/** Exact tested target shared by all selectable patches. Update only after APK audit. */
internal fun blinkitCompatibility() = Compatibility(
    name = "Blinkit",
    packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.44.0",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = false))
)
