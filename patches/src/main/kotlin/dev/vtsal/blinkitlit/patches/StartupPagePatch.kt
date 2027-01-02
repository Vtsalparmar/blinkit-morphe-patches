package dev.vtsal.blinkitlit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch

private val target = Compatibility(
    name = "Blinkit Lit",
    packageName = "com.grofers.customerapp.lit",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.49.1",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180491),
        isExperimental = false))
)

private object StartupBar : Fingerprint(
    definingClass = "Lcom/blinkit/consumerapp/ui/bottomnavbar/BottomNavBar;",
    name = "f", returnType = "V", parameters = listOf("Landroidx/fragment/app/FragmentActivity;",
        "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData;",
        "Lcom/blinkit/consumerapp/ui/bottomnavbar/j;"))

@Suppress("unused")
val chooseStartupPage = patch(
    name = "Choose startup page (Lit)",
    description = "Adds a Patches Settings option to open Order Again or Categories when Blinkit starts. Home stays the default.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        val bind = StartupBar.method
        check(bind.accessFlags == 17 && bind.implementation?.registerCount == 5)
        // Entry only, so the other navigation patches can still verify the stock binder.
        bind.addInstructions(0,
            "invoke-static {p0, p1}, Ldev/vtsal/blinkitlit/extension/StartupPage;->bind(Landroid/view/View;Landroid/app/Activity;)V")
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "startup_page") }
    }
}
