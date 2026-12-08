package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val BASE = "Lcom/blinkit/quickdelivery/compose/components/productcard/"
private const val TEXT = "Lcom/blinkit/commons/compose/data/elements/TextData;"
private const val UNIT = "Lcom/blinkit/quickdelivery/ui/components/productcardunbounded/UnitOfMeasureData;"
private const val CONVERTER = "Lcom/blinkit/commons/compose/converters/k;"
private const val EXT = "Ldev/vtsal/blinkit/extension/ProductCardLabels;"
private val args = listOf(
    "Lcom/blinkit/commonwidgetized/compose/models/component/UniversalComposeData;",
    "Lcom/blinkit/commons/core/actions/base/CwComposeInteractions;",
    "Lcom/blinkit/commonwidgetized/compose/models/response/CwComponentLayoutConfig;",
    "Lcom/blinkit/commonwidgetized/compose/models/response/CwComposeIdentity;",
    "Lcom/blinkit/analytics/consumer/models/common/TrackingData;",
    "Lcom/blinkit/commonwidgetized/compose/repository/j;"
)
private val mappers = listOf(
    Triple("horizontal/ProductCardHorizontalData;",25,3),
    Triple("small/ProductCardSmallData;",45,4),
    Triple("unbounded/ProductCardUnboundedData;",47,3),
    Triple("verticalaspirationv3/ProductCardVerticalAspirationData;",46,4)
)

@Suppress("unused")
val automaticShoppingLabels = patch(
    name = "Automatic unit price and discount",
    description = "Show calculated unit price and discount alongside supported product-card quantities. No manual input. Unknown or ambiguous labels stay unchanged.",
    default = false
) {
    compatibleWith(Compatibility(
        name = "Blinkit", packageName = "com.grofers.customerapp",
        apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.44.0",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = true))
    ))
    extendWith("extensions/extension.mpe")
    execute {
        val targets = mappers.map { (suffix, regs, labelReg) ->
            val m = Fingerprint(definingClass = BASE + suffix, name = "a", parameters = args,
                returnType = "Lcom/blinkit/blink/components/compose/base/prop/models/a;").method
            check(m.implementation?.registerCount == regs && m.accessFlags == 17)
            val code = checkNotNull(m.implementation).instructions.toList()
            fun ref(i: Int) = (code.getOrNull(i) as? ReferenceInstruction)?.reference as? MethodReference
            val hits = code.indices.filter { i ->
                val r = ref(i)
                val next = code.getOrNull(i+1)
                val convert = ref(i+2)
                r?.definingClass == UNIT && r.name == "f" && r.parameterTypes.isEmpty() && r.returnType == TEXT &&
                    next?.opcode == Opcode.MOVE_RESULT_OBJECT && (next as? OneRegisterInstruction)?.registerA == labelReg &&
                    convert?.definingClass == CONVERTER && convert.name == "a" &&
                    convert.parameterTypes.map { it.toString() } == listOf(TEXT) &&
                    (code[i+2] as? FiveRegisterInstruction)?.registerC == labelReg
            }
            check(hits.size == 1) { "Expected one quantity converter in $suffix; found ${hits.size}" }
            val at = hits.single()
            // In all four verified mappers the preceding unit lookup uses v0 as card receiver.
            val unitLookup = (0 until at).lastOrNull { i ->
                val r = ref(i)
                r?.definingClass == BASE + "ProductCardBaseData;" && r.name == "T" && r.returnType == UNIT &&
                    (code[i] as? FiveRegisterInstruction)?.registerC == 0
            }
            check(unitLookup != null && at - unitLookup < 12)
            Triple(m, at + 2, labelReg)
        }
        // Resolve and validate all targets before changing any method.
        targets.forEach { (m, index, reg) ->
            m.addInstructions(index, """
                invoke-static {v0, v$reg}, $EXT->annotate(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v$reg
                check-cast v$reg, $TEXT
            """.trimIndent())
        }
    }
}
