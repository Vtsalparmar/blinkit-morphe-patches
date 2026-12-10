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
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val INSIGHTS_BAR = "Lcom/blinkit/consumerapp/ui/bottomnavbar/BottomNavBar;"
private const val INSIGHTS_CONFIG = "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData;"
private const val INSIGHTS_EXT = "Ldev/vtsal/blinkit/extension/InsightsNavigation;"

private object InsightsBind : Fingerprint(definingClass = INSIGHTS_BAR, name = "f", returnType = "V",
    parameters = listOf("Landroidx/fragment/app/FragmentActivity;", INSIGHTS_CONFIG,
        "Lcom/blinkit/consumerapp/ui/bottomnavbar/j;"))
private object InsightsNativeClick : Fingerprint(definingClass = INSIGHTS_BAR, name = "e", returnType = "V",
    parameters = listOf(INSIGHTS_BAR,"Landroid/content/Context;",
        "Lcom/blinkit/quickdelivery/config/models/PrimaryConfigData\$BottomNavBarData\$TabData;","Z","I"))
private object InsightsLegacyBack : Fingerprint(definingClass = "Landroidx/navigationevent/g;", name = "a",
    parameters = emptyList(), returnType = "V")
private object InsightsDraw : Fingerprint(definingClass = INSIGHTS_BAR, name = "onDraw",
    parameters = listOf("Landroid/graphics/Canvas;"), returnType = "V")
private object InsightsCollapse : Fingerprint(definingClass = INSIGHTS_BAR, name = "setCollapseProgress",
    parameters = listOf("F"), returnType = "V")
private object InsightsIntercept : Fingerprint(definingClass = INSIGHTS_BAR, name = "dispatchTouchEvent",
    parameters = listOf("Landroid/view/MotionEvent;"), returnType = "Z")

private const val REQUEST_TYPE = "Lcom/blinkit/commons/core/loadingoverlays/ApiRequestType;"
private const val HISTORY_VM = "Lcom/blinkit/commonwidgetized/compose/screens/viewmodel/ComposeCwViewModel;"
private const val LEGACY_VM = "Lcom/blinkit/commonwidgetized/ui/ui/viewmodel/CwViewModel;"
private object ComposeHistoryResponse : Fingerprint(definingClass = HISTORY_VM, name = "Fz",
    parameters = listOf("Ljava/lang/Object;", REQUEST_TYPE, "Lkotlin/coroutines/d;"), returnType = "Ljava/lang/Object;")
private object LegacyHistoryResponse : Fingerprint(definingClass = LEGACY_VM, name = "Fz",
    parameters = listOf("Ljava/lang/Object;", REQUEST_TYPE, "Lkotlin/coroutines/d;"), returnType = "Ljava/lang/Object;")

@Suppress("unused")
val spendingDashboard = patch(
    name = "Show spending dashboard",
    description = "Adds Insights and foreground automatic native history sync with encrypted local cache. Loaded order values are partial and refunds are not verified.",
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
        bind.addInstructions(end, "invoke-static {p0, p1}, $INSIGHTS_EXT->bind(Landroid/view/ViewGroup;Landroid/app/Activity;)V")
        bind.addInstructions(0, "invoke-static {p0}, $INSIGHTS_EXT->beforeBind(Landroid/view/ViewGroup;)V")
        // Verified native static click handler and AndroidX back dispatcher.
        val nativeClick = InsightsNativeClick.method
        check(nativeClick.accessFlags == 9 && nativeClick.implementation?.registerCount == 13)
        nativeClick.addInstructions(0, "invoke-static {p0}, $INSIGHTS_EXT->beforeNativeTab(Landroid/view/ViewGroup;)V")
        val back = InsightsLegacyBack.method
        check(back.accessFlags == 17 && back.implementation?.registerCount == 7)
        back.addInstructions(0, """
            invoke-static {}, $INSIGHTS_EXT->consumeBack()Z
            move-result v0
            if-eqz v0, :stock_back
            return-void
            :stock_back
            nop
        """.trimIndent())
        // Alpha 23 VerifyError: onDraw reuses p0/v11 as a float.
        // Never inject at its returns, or assume p0 remains a reference.
        // Replace ONLY the final indicator Canvas call, preserving
        // its exact register operands and argument types (receiver becomes
        // the first static argument). The original draw is done by Java.
        val draw = InsightsDraw.method
        check(draw.accessFlags == 17 && draw.implementation?.registerCount == 13)
        val drawImpl = checkNotNull(draw.implementation)
        val drawCode = drawImpl.instructions.toList()
        val roundRectCalls = drawCode.indices.filter { i ->
            val insn = drawCode[i]
            val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                ref?.definingClass == "Landroid/graphics/Canvas;" &&
                ref.name == "drawRoundRect" && ref.returnType == "V" &&
                ref.parameterTypes.map { it.toString() } ==
                    listOf("Landroid/graphics/RectF;", "F", "F", "Landroid/graphics/Paint;")
        }
        check(roundRectCalls.size == 3)
        val indicatorIndex = roundRectCalls.last()
        val call = drawCode[indicatorIndex] as FiveRegisterInstruction
        check(call.registerCount == 5 &&
            listOf(call.registerC, call.registerD, call.registerE, call.registerF, call.registerG) ==
                listOf(12, 5, 0, 2, 11))
        // Confirm the exact field-backed indicator branch, not another rect.
        val indicatorField = drawCode.take(indicatorIndex).any {
            val ref = (it as? ReferenceInstruction)?.reference as? com.android.tools.smali.dexlib2.iface.reference.FieldReference
            it.opcode == Opcode.IGET_OBJECT && ref?.definingClass == INSIGHTS_BAR &&
                ref.name == "U0" && ref.type == "Landroid/graphics/RectF;"
        }
        val paintLoad = drawCode[indicatorIndex - 1]
        val paintRef = (paintLoad as? ReferenceInstruction)?.reference as? com.android.tools.smali.dexlib2.iface.reference.FieldReference
        check(indicatorField && paintLoad.opcode == Opcode.IGET_OBJECT && paintRef?.definingClass == INSIGHTS_BAR && paintRef.name == "y" && paintRef.type == "Landroid/graphics/Paint;")
        drawImpl.replaceInstruction(indicatorIndex, BuilderInstruction35c(
            Opcode.INVOKE_STATIC, call.registerCount, call.registerC, call.registerD,
            call.registerE, call.registerF, call.registerG,
            ImmutableMethodReference(INSIGHTS_EXT, "drawIndicator",
                listOf("Landroid/graphics/Canvas;", "Landroid/graphics/RectF;", "F", "F", "Landroid/graphics/Paint;"), "V")
        ))
        // Same three-code-unit instruction, no register count changes and
        // no additional control flow or return-time receiver use.
        val collapse = InsightsCollapse.method
        check(collapse.accessFlags == 17 && collapse.implementation?.registerCount == 14)
        val collapseCode = checkNotNull(collapse.implementation).instructions.toList()
        val collapseEnd = collapseCode.indices.filter { collapseCode[it].opcode == Opcode.RETURN_VOID }.single()
        collapse.addInstructions(collapseEnd, "invoke-static {p0}, $INSIGHTS_EXT->collapse(Landroid/view/ViewGroup;)V")
        // Handle only the local child before the verified stock dispatch shape gate.
        // v0 is a local register, overwritten by the stock body.
        val touch = InsightsIntercept.method
        check(touch.accessFlags == 17 && touch.implementation?.registerCount == 5)
        val touchCode = checkNotNull(touch.implementation).instructions.toList()
        check(touchCode.first().opcode == Opcode.INVOKE_VIRTUAL)
        touch.addInstructions(0, """
            invoke-static {p0, p1}, $INSIGHTS_EXT->dispatchLocal(Landroid/view/ViewGroup;Landroid/view/MotionEvent;)Z
            move-result v0
            if-eqz v0, :stock_intercept
            const/4 v0, 0x1
            return v0
            :stock_intercept
            nop
        """.trimIndent())
        // Exact four-register bridges accept the native response in p1 and
        // request mode in p2 before casting and delegating to the stock VM.
        listOf(ComposeHistoryResponse.method to 0x11, LegacyHistoryResponse.method to 0x1041).forEach { (m, flags) ->
            check(m.accessFlags == flags && m.implementation?.registerCount == 4)
            val body = checkNotNull(m.implementation).instructions.toList()
            check(body.size == 5 && body[0].opcode == Opcode.CHECK_CAST &&
                body[1].opcode == Opcode.CHECK_CAST && body.last().opcode == Opcode.RETURN_OBJECT)
            m.addInstructions(0, """
                invoke-static {p0, p1, p2}, Ldev/vtsal/blinkit/extension/SpendingHistoryCapture;->receive(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
            """.trimIndent())
        }
        document("AndroidManifest.xml").use { manifest ->
            val apps = manifest.getElementsByTagName("application")
            check(apps.length == 1)
            markInstalled(manifest,"spending_dashboard")
        }
        installCallback("NativeHistorySync")
    }
}
