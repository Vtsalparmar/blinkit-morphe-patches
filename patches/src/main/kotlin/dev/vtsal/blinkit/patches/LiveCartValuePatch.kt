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
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val LEGACY = "Lcom/blinkit/commons/ui/ui/snippets/cartStrip/"
private const val COMPOSE = "Lcom/blinkit/blink/components/compose/components/cartstrip/"
private const val PROP = COMPOSE + "models/ui/CartStripUIProp;"
private const val TEXT = "Lcom/blinkit/blink/elements/compose/elements/text/models/e;"
private const val HELPER = "Ldev/vtsal/blinkit/extension/LiveCartValue;"
private const val ZTEXT = "Lcom/zomato/ui/atomiclib/data/text/ZTextData;"
private const val ZVIEW = "Lcom/zomato/ui/atomiclib/atom/ZTextView;"
private const val BVIEW = "Lcom/blinkit/blink/elements/ui/atoms/text/BlinkitTextView;"

private object V2Title : Fingerprint(definingClass = LEGACY + "cartStripV2/CartStripV2;",
    name = "setData", parameters = listOf(LEGACY + "cartStripV2/CartStripSnippetV2Data;"), returnType = "V")
private object V3Title : Fingerprint(definingClass = LEGACY + "cartStripV3/CartStripV3;",
    name = "w", parameters = emptyList(), returnType = "V")
private object V3Restore : Fingerprint(definingClass = LEGACY + "cartStripV3/CartStripV3;",
    name = "e", parameters = emptyList(), returnType = "V")
private object ThreeDTitle : Fingerprint(definingClass = LEGACY + "cartStrip3D/CartStrip3D;",
    name = "w", parameters = emptyList(), returnType = "V")
private object ComposeTitle : Fingerprint(definingClass = COMPOSE + "composable/a;",
    name = "G", parameters = listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), returnType = "Ljava/lang/Object;")
private object ComposeModel : Fingerprint(definingClass = PROP, name = "<init>", returnType = "V",
    parameters = listOf("Lcom/blinkit/blink/elements/compose/background/models/a;",
        TEXT, TEXT, TEXT, TEXT, "Lcom/blinkit/blink/elements/compose/elements/icon/models/a;",
        "Lkotlinx/collections/immutable/b;", "Lcom/blinkit/blink/elements/compose/background/models/a;",
        "Lcom/blinkit/blink/elements/compose/elements/lottie/models/a;", COMPOSE + "models/ui/e;",
        COMPOSE + "models/ui/h;", "Lcom/blinkit/blink/components/compose/common/composables/mediawithbackground/prop/a;",
        "Lkotlinx/collections/immutable/b;", COMPOSE + "models/ui/j;", COMPOSE + "models/ui/g;", "Ljava/lang/Integer;"))
private object CartChange : Fingerprint(
    definingClass = "Lcom/blinkit/quickdelivery/service/store/cart/modifiers/CartStateModifier;",
    name = "c", parameters = listOf("Ljava/util/LinkedHashMap;", "Lcom/blinkit/droidflux/interfaces/a;"),
    returnType = "Ljava/lang/Object;")

@Suppress("unused")
val liveCartValue = patch(
    name = "Show live cart value",
    description = "Shows the product subtotal in the floating cart bar. Enable it in Patches Settings; checkout charges are excluded.",
    default = false
) {
    compatibleWith(Compatibility(name = "Blinkit", packageName = "com.grofers.customerapp",
        apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.44.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = false))))
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        // Exact verified title binds, not a global text or layout hook.
        listOf(Triple(V2Title.method, 39, 10), Triple(ThreeDTitle.method, 12, 6),
            Triple(V3Title.method, 42, 14), Triple(V3Restore.method, 33, 5)).forEach { (m, regs, viewReg) ->
            check(m.implementation?.registerCount == regs)
            val code = checkNotNull(m.implementation).instructions.toList()
            val legacy = regs == 39 || regs == 12
            val sites = code.withIndex().filter { (_, ins) ->
                val ref = (ins as? ReferenceInstruction)?.reference as? MethodReference
                ref != null && ref.returnType == "V" &&
                    ref.definingClass == (if (legacy) "Lcom/zomato/ui/atomiclib/utils/v0;" else
                        "Lcom/blinkit/blink/elements/ui/atoms/text/b;")
            }.filter { (_, ins) ->
                val ref = (ins as ReferenceInstruction).reference as MethodReference
                ref.name == (if (legacy) "C2" else "j") &&
                    ref.parameterTypes.firstOrNull()?.toString() == (if (legacy) ZVIEW else BVIEW) &&
                    ref.parameterTypes.getOrNull(1)?.toString() == ZTEXT
            }
            check(sites.size == (if (regs == 39 || regs == 42) 2 else 1))
            val (i, ins) = sites.first()
            if (legacy) {
                val call = ins as FiveRegisterInstruction
                check(ins.opcode == Opcode.INVOKE_STATIC && call.registerCount == 2 && call.registerC == viewReg)
            } else {
                val call = ins as RegisterRangeInstruction
                check(ins.opcode == Opcode.INVOKE_STATIC_RANGE && call.registerCount == 9 && call.startRegister == viewReg)
            }
            m.addInstructions(i + 1, "invoke-static/range {v$viewReg .. v$viewReg}, $HELPER->bind(Landroid/view/View;)V")
        }
        val model = ComposeModel.method
        check(model.accessFlags == 0x10001 && model.implementation?.registerCount == 17)
        val fields = checkNotNull(model.implementation).instructions.toList()
        val write = fields.withIndex().filter { (_, ins) ->
            val ref = (ins as? ReferenceInstruction)?.reference as? FieldReference
            ins.opcode == Opcode.IPUT_OBJECT && ref?.definingClass == PROP && ref.name == "b" && ref.type == TEXT
        }.single()
        val target = write.value as TwoRegisterInstruction
        check(target.registerA == 2 && target.registerB == 0)
        // Fresh native model copies force the title to participate in normal Compose equality checks.
        model.addInstructions(write.index, """
            invoke-static {p2}, $HELPER->composeTitle(Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object p2
            check-cast p2, $TEXT
        """.trimIndent())
        val render = ComposeTitle.method
        check(render.accessFlags == 17 && render.implementation?.registerCount == 39)
        val read = checkNotNull(render.implementation).instructions.toList().withIndex().filter { (_, ins) ->
            val ref = (ins as? ReferenceInstruction)?.reference as? FieldReference
            ins.opcode == Opcode.IGET_OBJECT && ref?.definingClass == PROP && ref.name == "b" && ref.type == TEXT
        }.single()
        val reg = read.value as TwoRegisterInstruction
        check(reg.registerA == 4 && reg.registerB == 13)
        render.addInstructions(read.index + 1, """
            invoke-static {v4}, $HELPER->composeTitle(Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v4
            check-cast v4, $TEXT
        """.trimIndent())
        val change = CartChange.method
        check(change.accessFlags == 17 && change.implementation?.registerCount == 9)
        val returns = checkNotNull(change.implementation).instructions.toList().indices.filter {
            checkNotNull(change.implementation).instructions.toList()[it].opcode == Opcode.RETURN_OBJECT
        }
        check(returns.size == 10)
        returns.asReversed().forEach { i ->
            change.addInstructions(i, "invoke-static {}, $HELPER->changed()V")
        }
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "cart_value") }
    }
}
