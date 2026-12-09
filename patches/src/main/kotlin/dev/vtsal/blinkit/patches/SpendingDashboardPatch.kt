package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

private const val INSIGHTS_BAR = "Lcom/blinkit/consumerapp/ui/bottomnavbar/BottomNavBar;"
private const val INSIGHTS_CONFIG = "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData;"
private const val INSIGHTS_EXT = "Ldev/vtsal/blinkit/extension/InsightsNavigation;"

private object InsightsBind : Fingerprint(definingClass = INSIGHTS_BAR, name = "f", returnType = "V",
    parameters = listOf("Landroidx/fragment/app/FragmentActivity;", INSIGHTS_CONFIG,
        "Lcom/blinkit/consumerapp/ui/bottomnavbar/j;"))
private object InsightsCollapse : Fingerprint(definingClass = INSIGHTS_BAR, name = "setCollapseProgress",
    parameters = listOf("F"), returnType = "V")
private object InsightsIntercept : Fingerprint(definingClass = INSIGHTS_BAR, name = "onInterceptTouchEvent",
    parameters = listOf("Landroid/view/MotionEvent;"), returnType = "Z")

@Suppress("unused")
val spendingDashboard = patch(
    name = "Show spending dashboard",
    description = "Alpha preview: adds the optional Insights entry and Compact Fusion dashboard. Order-history data connection is not yet verified; unavailable metrics remain blank.",
    default = false
) {
    compatibleWith(Compatibility(name = "Blinkit", packageName = "com.grofers.customerapp",
        apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.44.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = false))))
    dependsOn(hideDistrictShortcut)
    extendWith("extensions/extension.mpe")
    execute {
        // Verified against base.apk classes2.dex. The existing district patch
        // prevents the sticker renderer from adding a child when Insights is on.
        // Add a local child after native binding. Never add fake IDs to the
        // controller's native fragment map or native BottomNavTabView array.
        val bind = InsightsBind.method
        check(bind.accessFlags == 17 && bind.implementation?.registerCount == 5)
        val code = checkNotNull(bind.implementation).instructions.toList()
        val end = code.indices.filter { code[it].opcode == Opcode.RETURN_VOID }.single()
        val prev = (code[end-1] as? ReferenceInstruction)?.reference as? MethodReference
        check(prev?.definingClass == INSIGHTS_BAR && prev.name == "setStickerUI")
        bind.addInstructions(end, "invoke-static {p0}, $INSIGHTS_EXT->bind(Landroid/view/ViewGroup;)V")
        val collapse = InsightsCollapse.method
        check(collapse.accessFlags == 17 && collapse.implementation?.registerCount == 14)
        val collapseCode = checkNotNull(collapse.implementation).instructions.toList()
        val collapseEnd = collapseCode.indices.filter { collapseCode[it].opcode == Opcode.RETURN_VOID }.single()
        collapse.addInstructions(collapseEnd, "invoke-static {p0}, $INSIGHTS_EXT->collapse(Landroid/view/ViewGroup;)V")
        // Exclude only the local child's touch sequence from native long-press
        // tab preview. v0 is a local register, overwritten by the stock body.
        val touch = InsightsIntercept.method
        check(touch.accessFlags == 17 && touch.implementation?.registerCount == 10)
        val touchCode = checkNotNull(touch.implementation).instructions.toList()
        check(touchCode.first().opcode == Opcode.INVOKE_VIRTUAL)
        touch.addInstructions(0, """
            invoke-static {p0, p1}, $INSIGHTS_EXT->localTouch(Landroid/view/ViewGroup;Landroid/view/MotionEvent;)Z
            move-result v0
            if-eqz v0, :stock_intercept
            const/4 v0, 0x0
            return v0
            :stock_intercept
            nop
        """.trimIndent())
        document("AndroidManifest.xml").use { manifest ->
            val ns = "http://schemas.android.com/apk/res/android"
            val apps = manifest.getElementsByTagName("application")
            check(apps.length == 1)
            val activity = manifest.createElement("activity")
            activity.setAttributeNS(ns,"android:name","dev.vtsal.blinkit.extension.SpendingDashboardActivity")
            activity.setAttributeNS(ns,"android:exported","false")
            activity.setAttributeNS(ns,"android:label","Spending insights")
            activity.setAttributeNS(ns,"android:theme","@android:style/Theme.Material.NoActionBar")
            (apps.item(0) as Element).appendChild(activity)
            markInstalled(manifest,"spending_dashboard")
        }
        installCallback("RuntimePreferences")
    }
}
