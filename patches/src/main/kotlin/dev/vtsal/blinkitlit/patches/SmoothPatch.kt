package dev.vtsal.blinkitlit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private val target = Compatibility(
    name = "Blinkit Lit",
    packageName = "com.grofers.customerapp.lit",
    apkFileType = ApkFileType.APK,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.49.1",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180491),
        isExperimental = false))
)

private const val SETTINGS = "Ldev/vtsal/blinkitlit/extension/RuntimePreferences;"
private const val SPACING = "Ldev/vtsal/blinkitlit/extension/SpacingCache;"
private const val TEXT = "Ljava/lang/String;"

/** Wakes the main thread every four seconds to see whether it still answers. */
private object FreezeWatcher : Fingerprint(definingClass = "Lcom/blinkit/monitoring/anr/watcher/a;", name = "run", parameters = emptyList(), returnType = "V")
/** Starts the frame time and memory recorders of every page. */
private object PageRecorders : Fingerprint(definingClass = "Lcom/blinkit/monitoring/base/metrics/page/a;", name = "v",
    parameters = listOf("Landroid/app/Application;"), returnType = "V")
/** Times each list row that is created or filled, and starts a background job to report it. */
private const val ROWS = "Lcom/blinkit/monitoring/rendering/viewmetric/recyclerview/a;"
private const val ROW = "Landroidx/recyclerview/widget/u1;"
private const val CREATE = "Landroidx/camera/video/m;"
private const val BIND = "Landroidx/camera/video/internal/muxer/a;"
private object RowCreated : Fingerprint(definingClass = ROWS, name = "e", parameters = listOf(CREATE), returnType = ROW)
private object RowFilled : Fingerprint(definingClass = ROWS, name = "j", parameters = listOf(ROW, BIND), returnType = "V")
private const val TRACING = "Lcom/blinkit/commons/core/customtracing/b;"
private const val TRACE = "Lcom/blinkit/commons/core/customtracing/DevTracingEvent;"
private object TraceEnd : Fingerprint(definingClass = TRACING, name = "a",
    parameters = listOf("Lkotlinx/coroutines/CoroutineScope;", TRACE, TEXT), returnType = "V")
private object TraceStart : Fingerprint(definingClass = TRACING, name = "b", parameters = listOf(TRACE, TEXT), returnType = "V")

/** Turns each logged error and debug line into text on the thread that logs it. Only Blinkit's crash reports read the result. */
private object LogLine : Fingerprint(definingClass = "Ltimber/log/c;", name = "h",
    parameters = listOf("I", "Ljava/lang/Throwable;", TEXT, "[Ljava/lang/Object;"), returnType = "V")
/** These save one setting and wait for the disk, for example right after Home is drawn. */
private const val STORE = "Lcom/blinkit/preferences/sharedpreferences/b;"
private const val EDITOR = "Landroid/content/SharedPreferences\$Editor;"
private object SaveFlag : Fingerprint(definingClass = STORE, name = "g", parameters = listOf(TEXT, "Z"), returnType = "V")
private object SaveCount : Fingerprint(definingClass = STORE, name = "h", parameters = listOf("I", TEXT), returnType = "V")
private object SaveTime : Fingerprint(definingClass = STORE, name = "j", parameters = listOf("J", TEXT), returnType = "V")
private object SaveText : Fingerprint(definingClass = STORE, name = "n", parameters = listOf(TEXT, TEXT), returnType = "V")
private object RemoveEntry : Fingerprint(definingClass = STORE, name = "q", parameters = listOf(TEXT), returnType = "V")

/** Answers every on or off switch that Blinkit can change from its server. */
private const val SWITCH = "Lcom/blinkit/features/enabledlist/a;"
private object ServerSwitch : Fingerprint(definingClass = SWITCH, name = "n",
    parameters = listOf("Ljava/lang/Object;", "Lkotlin/reflect/h;"), returnType = "Ljava/lang/Object;")
/** Splits a "left,top,right,bottom" text again for every card. */
private object Spacing : Fingerprint(definingClass = "Lcom/blinkit/commons/ui/utils/o;", name = "D", parameters = listOf(TEXT), returnType = "Lkotlin/Triple;")

/** Resolved colours are kept for each screen, but all are thrown away as soon as there are more than 50. */
private const val COLORS = "Landroidx/camera/video/internal/encoder/a0;"
private const val CONTEXT = "Landroid/content/Context;"
private const val NUMBER = "Ljava/lang/Integer;"
private object ColorResource : Fingerprint(definingClass = COLORS, name = "m0", parameters = listOf(COLORS, CONTEXT, "I"), returnType = NUMBER)
private object ColorAttribute : Fingerprint(definingClass = COLORS, name = "o0", parameters = listOf(COLORS, CONTEXT, "I"), returnType = NUMBER)
private object ColorFromServer : Fingerprint(definingClass = COLORS, name = "n0",
    parameters = listOf(CONTEXT, "Lcom/zomato/ui/atomiclib/data/ColorData;", NUMBER), returnType = NUMBER)

private fun ifSmooth(register: String, body: String) = """
    invoke-static {}, $SETTINGS->smooth()Z
    move-result $register
    if-eqz $register, :stock
    $body
    :stock
    nop
""".trimIndent()

@Suppress("unused")
val smootherApp = patch(
    name = "Smoother app (Lit)",
    description = "Stops Blinkit's background self-checks and error logging, turns on its own faster drawing options, saves settings in the background and reuses repeated layout work.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        fun Fingerprint.expect(flags: Int, registers: Int) =
            check(method.accessFlags == flags && method.implementation?.registerCount == registers) { "Unexpected ${method.name} in ${method.definingClass}" }

        FreezeWatcher.expect(17, 13)
        FreezeWatcher.method.addInstructions(0, ifSmooth("v0", "return-void"))
        PageRecorders.expect(17, 2)
        PageRecorders.method.addInstructions(0, ifSmooth("p1", "return-void"))
        TraceEnd.expect(9, 11)
        TraceEnd.method.addInstructions(0, ifSmooth("v0", "return-void"))
        TraceStart.expect(9, 4)
        TraceStart.method.addInstructions(0, ifSmooth("v0", "return-void"))

        LogLine.expect(145, 9)
        LogLine.method.addInstructions(0, ifSmooth("v0", "return-void"))
        for ((save, registers) in listOf(SaveFlag to 4, SaveCount to 4, SaveTime to 5, SaveText to 4, RemoveEntry to 3)) {
            save.expect(131089, registers)
            val commit = checkNotNull(save.method.implementation).instructions.withIndex().single { (_, instruction) ->
                ((instruction as? ReferenceInstruction)?.reference as? MethodReference)?.let { it.definingClass == EDITOR && it.name == "commit" } == true
            }
            val editor = (commit.value as FiveRegisterInstruction).registerC
            save.method.replaceInstruction(commit.index, "invoke-static {v$editor}, $SETTINGS->save($EDITOR)V")
        }

        RowCreated.expect(17, 12)
        RowCreated.method.addInstructions(0, ifSmooth("v0", """
            invoke-virtual {p1}, $CREATE->invoke()Ljava/lang/Object;
            move-result-object v0
            check-cast v0, $ROW
            return-object v0
        """.trimIndent()))
        RowFilled.expect(17, 15)
        RowFilled.method.addInstructions(0, ifSmooth("v0", """
            invoke-virtual {p2}, $BIND->invoke()Ljava/lang/Object;
            return-void
        """.trimIndent()))

        ServerSwitch.expect(17, 5)
        val key = checkNotNull(ServerSwitch.method.implementation).instructions
            .mapNotNull { (it as? ReferenceInstruction)?.reference as? FieldReference }
            .single { it.definingClass == SWITCH && it.type == TEXT }
        ServerSwitch.method.addInstructions(0, """
            iget-object v0, p0, $SWITCH->${key.name}:$TEXT
            invoke-static {v0}, $SETTINGS->smoothFlag($TEXT)Ljava/lang/Boolean;
            move-result-object v0
            if-eqz v0, :stock
            return-object v0
            :stock
            nop
        """.trimIndent())

        Spacing.expect(9, 5)
        Spacing.method.addInstructions(0, """
            invoke-static {p0}, $SPACING->get($TEXT)Ljava/lang/Object;
            move-result-object v0
            if-eqz v0, :read
            check-cast v0, Lkotlin/Triple;
            return-object v0
            :read
            invoke-static {p0}, $SPACING->sides($TEXT)[$NUMBER
            move-result-object v1
            if-eqz v1, :stock
            const/4 v2, 0x0
            aget-object v2, v1, v2
            const/4 v3, 0x1
            aget-object v3, v1, v3
            const/4 v0, 0x3
            aget-object v1, v1, v0
            new-instance v0, Lkotlin/Triple;
            invoke-direct {v0, v2, v3, v1}, Lkotlin/Triple;-><init>(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
            invoke-static {p0, v0}, $SPACING->put(${TEXT}Ljava/lang/Object;)V
            return-object v0
            :stock
            nop
        """.trimIndent())

        for (color in listOf(ColorResource, ColorAttribute, ColorFromServer)) {
            val limit = checkNotNull(color.method.implementation).instructions.withIndex().single { (_, instruction) ->
                instruction.opcode == Opcode.CONST_16 && (instruction as NarrowLiteralInstruction).narrowLiteral == 50
            }
            color.method.replaceInstruction(limit.index, "const/16 v${(limit.value as OneRegisterInstruction).registerA}, 0x200")
        }

        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "smooth") }
    }
}
