package dev.vtsal.blinkitlit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val HELPER = "Ldev/vtsal/blinkitlit/extension/AmoledTheme;"
private const val COLOR = "Landroidx/compose/ui/graphics/u;"
private const val SPEC = "Lcom/blinkit/blink/config/core/color/spec/d;"
private object AmoledStartup : Fingerprint(
    definingClass = "Lcom/blinkit/BlinkitApplication;",
    name = "f", parameters = emptyList(), returnType = "V")
private object NativeThemeColor : Fingerprint(
    definingClass = "Lcom/zomato/ui/atomiclib/utils/u0;",
    name = "Q", parameters = listOf("Landroid/content/Context;", "I"), returnType = "I")
private object ComposeThemeColor : Fingerprint(
    definingClass = "Lcom/blinkit/blink/config/compose/theme/context/a;",
    name = "a", parameters = listOf(SPEC), returnType = COLOR)

@Suppress("unused")
val amoledDarkMode = patch(
    name = "AMOLED dark mode (Lit)",
    description = "Adds optional pure-black backgrounds when Dark mode is active. Enable in Patches Settings and reopen the app.",
    default = true
) {
    compatibleWith(Compatibility(name = "Blinkit Lit", packageName = "com.grofers.customerapp.lit",
        apkFileType = ApkFileType.APK, appIconColor = 0xF8CB46,
        targets = listOf(AppTarget(version = "18.45.1",
            versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180451), isExperimental = false))))
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        val native = NativeThemeColor.method
        val code = checkNotNull(native.implementation).instructions.toList()
        check(native.accessFlags == 25 && native.implementation?.registerCount == 2)
        check(code.map { it.opcode } == listOf(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT, Opcode.RETURN))
        val delegate = (code[1] as? ReferenceInstruction)?.reference as? MethodReference
        check(delegate?.parameterTypes?.map { it.toString() } == listOf("Landroid/content/Context;", "I") && delegate?.returnType == "I")
        check((code[2] as? OneRegisterInstruction)?.registerA == 0 && (code[3] as? OneRegisterInstruction)?.registerA == 0)
        // v1 still contains the semantic attribute, v0 the stock resolved color.
        native.addInstructions(3, """
            invoke-static {v1, v0}, $HELPER->nativeColor(II)I
            move-result v0
        """.trimIndent())

        val compose = ComposeThemeColor.method
        val initial = checkNotNull(compose.implementation).instructions.first()
        val first = (initial as? ReferenceInstruction)?.reference as? MethodReference
        check(compose.accessFlags == 17 && compose.implementation?.registerCount == 9)
        check(initial.opcode == Opcode.INVOKE_VIRTUAL && first?.definingClass == "Ljava/lang/Object;" && first.name == "getClass")
        // v0 is a free local at entry. Unknown, explicit-opacity, and non-dark
        // specs all continue into the original resolver.
        compose.addInstructions(0, """
            invoke-static {p0, p1}, $HELPER->composeColor(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object v0
            if-eqz v0, :stock_color
            check-cast v0, $COLOR
            return-object v0
            :stock_color
            nop
        """.trimIndent())
        document("AndroidManifest.xml").use { markInstalled(it, "amoled") }
        // Read the opt-in before the app builds any cached theme palettes.
        // Separate startup method, so existing onCreate callback fingerprints remain unchanged.
        val startup = AmoledStartup.method
        check(startup.accessFlags == 17 && startup.implementation?.registerCount == 20)
        check(checkNotNull(startup.implementation).instructions.first().opcode == Opcode.MOVE_OBJECT_FROM16)
        startup.addInstructions(0, "invoke-static/range {p0 .. p0}, $HELPER->install(Landroid/app/Application;)V")
    }
}
