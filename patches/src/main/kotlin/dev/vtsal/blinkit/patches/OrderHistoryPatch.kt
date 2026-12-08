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
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val CONTROLLER = "Lcom/blinkit/consumerapp/ui/bottomnavbar/i;"
private const val TAB = "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData\$TabData;"
private const val STATE = "Lcom/blinkit/quickdelivery/config/constants/FetchConfigState;"
private object LegacyHistoryView : Fingerprint(
    definingClass = "Lcom/blinkit/commons/ui/base/ui/fragment/ViewBindingFragment;",
    name = "m3", parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"), returnType = "V"
)
private object ComposeHistoryView : Fingerprint(
    definingClass = "Lcom/blinkit/commons/compose/screens/fragments/ComposeFragment;",
    name = "m3", parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"), returnType = "V"
)
private object NativeTabFragment : Fingerprint(
    definingClass = CONTROLLER, name = "u",
    parameters = listOf(TAB, STATE), returnType = "V"
)
@Suppress("unused")
val orderAgainHistory = patch(
    name = "Order history inside Order Again",
    description = "Use the original authenticated order history fragment inside Blinkit's existing bottom-tab container, without launching an activity. Preserve tab selection, navigation and native order actions.",
    default = false
) {
    compatibleWith(Compatibility(name = "Blinkit", packageName = "com.grofers.customerapp",
        apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.44.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = true))))
    extendWith("extensions/extension.mpe")
    execute {
        val m = NativeTabFragment.method
        check(m.accessFlags == 17 && m.implementation?.registerCount == 23)
        val code = checkNotNull(m.implementation).instructions.toList()
        fun call(i: Int, owner: String, name: String, args: List<String>, result: String): Boolean {
            val ref = (code.getOrNull(i) as? ReferenceInstruction)?.reference as? MethodReference ?: return false
            return ref.definingClass == owner && ref.name == name &&
                ref.parameterTypes.map { it.toString() } == args && ref.returnType == result
        }
        val sites = code.indices.filter { i ->
            val put = code[i] as? FiveRegisterInstruction
            val next = code.getOrNull(i+1)
            val field = (next as? ReferenceInstruction)?.reference as? FieldReference
            code[i].opcode == Opcode.INVOKE_INTERFACE &&
                call(i, "Ljava/util/Map;", "put", listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), "Ljava/lang/Object;") &&
                put?.registerCount == 3 && put.registerC == 5 && put.registerD == 2 && put.registerE == 8 &&
                next?.opcode == Opcode.IGET_OBJECT && field?.definingClass == CONTROLLER &&
                field.name == "b" && field.type == "Landroid/widget/FrameLayout;" &&
                (next as? TwoRegisterInstruction)?.registerA == 0 && next.registerB == 1 &&
                call(i+2, "Landroid/view/View;", "getId", emptyList(), "I") &&
                code.getOrNull(i+3)?.opcode == Opcode.MOVE_RESULT &&
                call(i+4, "Landroidx/fragment/app/a;", "j",
                    listOf("I", "Landroidx/fragment/app/Fragment;", "Ljava/lang/String;", "I"), "V")
        }
        check(sites.size == 1) { "Expected exactly one newly-created bottom-tab fragment insertion" }
        // At this point the stock fragment has been cached but is not attached.
        // v1=controller, v2=tab ID, v5=fragment map, v8=stock fragment.
        // v0 is immediately overwritten by the original container IGET.
        // All stock branches converge here after their Map.put; cached/attached
        // fragments keep the original show/hide and lifecycle behavior.
        m.addInstructions(sites.single()+1, """
            move-object/from16 v0, p1
            invoke-static {v1, v0, v8}, Ldev/vtsal/blinkit/extension/OrderHistoryNavigation;->embedded(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v0
            if-eq v0, v8, :stock_fragment
            move-object v8, v0
            check-cast v8, Landroidx/fragment/app/Fragment;
            invoke-interface {v5, v2, v8}, Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            :stock_fragment
            nop
        """.trimIndent())
        // Both exact APK lifecycle methods receive the root View in p1.
        // Scope the helper at runtime to fragments marked by embedded(), never
        // to ordinary pages or the standalone Profile Order History.
        val legacy = LegacyHistoryView.method
        val compose = ComposeHistoryView.method
        check(legacy.accessFlags == 1 && legacy.implementation?.registerCount == 4)
        check(compose.accessFlags == 17 && compose.implementation?.registerCount == 3)
        listOf(legacy, compose).forEach { method ->
            val instructions = checkNotNull(method.implementation).instructions.toList()
            val first = instructions.first()
            val ref = (first as? ReferenceInstruction)?.reference as? MethodReference
            check(first.opcode == Opcode.INVOKE_VIRTUAL &&
                ref?.definingClass == "Ljava/lang/Object;" && ref.name == "getClass")
            method.addInstructions(0, """
                invoke-static {p0, p1}, Ldev/vtsal/blinkit/extension/EmbeddedHistoryInsets;->attach(Ljava/lang/Object;Landroid/view/View;)V
            """.trimIndent())
        }
        document("AndroidManifest.xml").use { markInstalled(it, "order_history") }
    }
}
