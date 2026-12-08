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
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val NAV = "Lcom/blinkit/consumerapp/ui/bottomnavbar/BottomNavBar;"
private const val TAB = "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData\$TabData;"
private object BottomTabClick : Fingerprint(
    definingClass = "Lcom/blinkit/commons/ui/ui/customviews/customStripView/g;",
    name = "onClick", parameters = listOf("Landroid/view/View;"), returnType = "V"
)
@Suppress("unused")
val orderAgainHistory = patch(
    name = "Order Again opens order history",
    description = "Open the original authenticated Your orders page when the Order Again bottom tab is tapped. All other tabs and native order actions remain untouched.",
    default = false
) {
    compatibleWith(Compatibility(name = "Blinkit", packageName = "com.grofers.customerapp",
        apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.44.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = true))))
    extendWith("extensions/extension.mpe")
    execute {
        val m = BottomTabClick.method
        check(m.accessFlags == 17 && m.implementation?.registerCount == 22)
        val code = checkNotNull(m.implementation).instructions.toList()
        fun cast(index: Int, type: String, reg: Int): Boolean {
            val i = code.getOrNull(index) ?: return false
            return i.opcode == Opcode.CHECK_CAST && (i as? OneRegisterInstruction)?.registerA == reg &&
                ((i as? ReferenceInstruction)?.reference as? TypeReference)?.type == type
        }
        val sites = code.indices.filter { i ->
            cast(i, NAV, 0) && cast(i+1, "Landroid/content/Context;", 11) && cast(i+2, TAB, 10)
        }
        check(sites.size == 1) { "Expected exactly one bottom-tab click branch" }
        val i = sites.single()+3
        val next = code[i]
        val field = (next as? ReferenceInstruction)?.reference as? FieldReference
        check(next.opcode == Opcode.IGET && field?.definingClass == NAV && field.name == "V0" && field.type == "F" &&
            (next as? TwoRegisterInstruction)?.registerA == 1 && next.registerB == 0)
        // Only a real user tap enters this branch. v1 is overwritten immediately
        // by the original IGET on fallback, preserving other click paths.
        m.addInstructions(i, """
            invoke-static {v11, v10}, Ldev/vtsal/blinkit/extension/OrderHistoryNavigation;->open(Landroid/content/Context;Ljava/lang/Object;)Z
            move-result v1
            if-eqz v1, :stock_tab
            return-void
            :stock_tab
            nop
        """.trimIndent())
        document("AndroidManifest.xml").use { markInstalled(it, "order_history") }
    }
}
