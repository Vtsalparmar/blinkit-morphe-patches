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

private val RESPONSE = listOf("Lcom/blinkit/commons/core/loadingoverlays/ApiRequestType;",
    "Lcom/blinkit/commons/core/models/ApiParams;", "Ljava/lang/Object;",
    "Lcom/blinkit/commons/core/viewmodel/b;")

/** Every server page except the Compose ones enters its view model here, before it is curated. */
private object PageResponse : Fingerprint(
    definingClass = "Lcom/blinkit/commons/ui/base/viewmodel/BaseRvDataHolderImpl;", name = "Yz",
    parameters = RESPONSE, returnType = "Ljava/lang/Object;")
private object ComposePageResponse : Fingerprint(
    definingClass = "Lcom/blinkit/commonwidgetized/compose/screens/viewmodel/ComposeCwViewModel;", name = "Yz",
    parameters = RESPONSE, returnType = "Ljava/lang/Object;")

@Suppress("unused")
val hideListingAds = patch(
    name = "Hide ads in search and categories (Lit)",
    description = "Hides products marked as ads and the banners between products. A brand you search for by name always stays.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        for ((page, flags) in listOf(PageResponse to 1, ComposePageResponse to 17)) {
            check(page.method.accessFlags == flags && page.method.implementation?.registerCount == 5)
            page.method.addInstructions(0,
                "invoke-static {p0, p2, p3}, Ldev/vtsal/blinkitlit/extension/RuntimePreferences;->filterListing(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V")
        }
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "listing_ads") }
    }
}

@Suppress("unused")
val cleanCart = patch(
    name = "Clean up cart (Lit)",
    description = "Hides product suggestions and picture banners in the cart. Items, bill, coupons, address and payment stay.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        check(PageResponse.method.accessFlags == 1 && PageResponse.method.implementation?.registerCount == 5)
        PageResponse.method.addInstructions(0,
            "invoke-static {p0, p3}, Ldev/vtsal/blinkitlit/extension/RuntimePreferences;->filterCart(Ljava/lang/Object;Ljava/lang/Object;)V")
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "cart_cleanup") }
    }
}
