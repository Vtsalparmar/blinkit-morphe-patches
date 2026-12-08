package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.patch

private val blinkit = Compatibility(
    name = "Blinkit",
    packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.44.0",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440),
        isExperimental = true))
)
private const val SDK = "Lcom/appsflyer/internal/AFb1tSDK;"
private object OptOut : Fingerprint(definingClass = SDK, name = "setDisableAdvertisingIdentifiers",
    parameters = listOf("Z"), returnType = "V")
private object Initialize : Fingerprint(definingClass = SDK, name = "init",
    parameters = listOf("Ljava/lang/String;", "Lcom/appsflyer/AppsFlyerConversionListener;", "Landroid/content/Context;"),
    returnType = "Lcom/appsflyer/AppsFlyerLib;")
private object LogEvent : Fingerprint(definingClass = SDK, name = "logEvent",
    parameters = listOf("Landroid/content/Context;", "Ljava/lang/String;", "Ljava/util/Map;"), returnType = "V")

@Suppress("unused")
val advertisingPrivacyPatch = patch(
    name = "AppsFlyer advertising identifier opt-out",
    description = "Request AppsFlyer's advertising identifier opt-out on initialization. Experimental; does not block all tracking.",
    default = false
) {
    compatibleWith(blinkit)
    execute {
        val setter = OptOut.method
        val init = Initialize.method
        // Exact supplied APK has 4 and 13 registers, respectively.
        check(setter.parameterTypes.map { it.toString() } == listOf("Z") && setter.implementation?.registerCount == 4)
        check(init.parameterTypes.map { it.toString() } == listOf("Ljava/lang/String;", "Lcom/appsflyer/AppsFlyerConversionListener;", "Landroid/content/Context;") && init.implementation?.registerCount == 13)
        setter.addInstructions(0, "const/4 p1, 0x1")
        init.addInstructions(0, """
            const/4 v0, 0x1
            invoke-virtual {p0, v0}, ${SDK}->setDisableAdvertisingIdentifiers(Z)V
        """.trimIndent())
    }
}

@Suppress("unused")
val attributionEventPrivacyPatch = patch(
    name = "Reduce AppsFlyer event reporting",
    description = "Skip the three-argument AppsFlyer logEvent API. Does not block all events; may affect attribution or referrals. Experimental.",
    default = false
) {
    compatibleWith(blinkit)
    execute {
        val event = LogEvent.method
        check(event.parameterTypes.map { it.toString() } == listOf("Landroid/content/Context;", "Ljava/lang/String;", "Ljava/util/Map;") && event.implementation?.registerCount == 6)
        // Leave the overload with an explicit completion callback untouched.
        event.addInstructions(0, "return-void")
    }
}
