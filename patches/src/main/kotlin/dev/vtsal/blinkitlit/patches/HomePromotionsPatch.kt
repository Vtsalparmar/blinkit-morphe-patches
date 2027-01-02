package dev.vtsal.blinkitlit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod

private val target = Compatibility(
    name = "Blinkit Lit",
    packageName = "com.grofers.customerapp.lit",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.49.1",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180491),
        isExperimental = false))
)

private const val VM = "Lcom/blinkit/commonwidgetized/ui/ui/viewmodel/CwViewModel;"
private const val COMPOSE_VM = "Lcom/blinkit/commonwidgetized/compose/screens/viewmodel/ComposeCwViewModel;"
private const val PAGE = "Lcom/blinkit/commonwidgetized/ui/models/page/response/CwPageResponse;"
private const val REQUEST = "Lcom/blinkit/commons/core/loadingoverlays/ApiRequestType;"
private const val API_PARAMS = "Lcom/blinkit/commons/core/models/ApiParams;"

private object HomeResponse : Fingerprint(definingClass = VM, name = "GA",
    parameters = listOf(REQUEST, API_PARAMS, PAGE, "Lkotlin/coroutines/d;"),
    returnType = "Ljava/lang/Object;")
private object HomeCachedResponse : Fingerprint(definingClass = VM, name = "NA",
    parameters = listOf("Lcom/blinkit/commons/core/services/api/interfaces/d;", REQUEST, PAGE),
    returnType = "V")
private object HomeViewResponse : Fingerprint(definingClass = VM, name = "RA",
    parameters = listOf(PAGE, REQUEST, "Lcom/blinkit/commons/core/viewmodel/b;"),
    returnType = "Lkotlin/Unit;")
// Blinkit can switch Home to its Compose feed from the server.
private object ComposeHomeResponse : Fingerprint(definingClass = COMPOSE_VM, name = "Yz",
    parameters = listOf(REQUEST, API_PARAMS, "Ljava/lang/Object;", "Lcom/blinkit/commons/core/viewmodel/b;"),
    returnType = "Ljava/lang/Object;")
// The bridge above this method belongs to the spending dashboard patch.
private object ComposeHomeViewResponse : Fingerprint(definingClass = COMPOSE_VM, name = "zA",
    parameters = listOf(REQUEST, "Lcom/blinkit/commonwidgetized/compose/models/page/response/CwPageResponseV2;",
        COMPOSE_VM, "Lkotlin/coroutines/jvm/internal/ContinuationImpl;"),
    returnType = "Ljava/lang/Object;")

@Suppress("unused")
val hideHomePromotions = patch(
    name = "Hide Home banners and offers (Lit)",
    description = "Hides banners, offer carousels and featured strips on Home. Search, categories and products stay.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        fun filter(method: MutableMethod, flags: Int, registers: Int, page: Int, vm: Int = 0) {
            check(method.accessFlags == flags && method.implementation?.registerCount == registers)
            // Entry only, before the stock page is read.
            method.addInstructions(0,
                "invoke-static {p$vm, p$page}, Ldev/vtsal/blinkitlit/extension/RuntimePreferences;->filterHome(Ljava/lang/Object;Ljava/lang/Object;)V")
        }
        filter(HomeResponse.method, 1, 5, 3)
        filter(HomeCachedResponse.method, 1, 10, 3)
        filter(HomeViewResponse.method, 1, 4, 1)
        filter(ComposeHomeResponse.method, 17, 5, 3)
        filter(ComposeHomeViewResponse.method, 9, 8, page = 1, vm = 2)
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "home_promotions") }
    }
}
