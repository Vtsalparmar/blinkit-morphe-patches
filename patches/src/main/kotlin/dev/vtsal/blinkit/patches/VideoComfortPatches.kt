package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.document
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val VIDEO_CONFIG = "Lcom/blinkit/commons/compose/data/elements/VideoConfigData;"
private const val BOOLEAN = "Ljava/lang/Boolean;"
private val videoTarget = Compatibility(
    name = "Blinkit", packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM, appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.44.0",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = true))
)

private object Muted : Fingerprint(definingClass = VIDEO_CONFIG, name = "f", parameters = emptyList(), returnType = BOOLEAN)
private object ShowMute : Fingerprint(definingClass = VIDEO_CONFIG, name = "s", parameters = emptyList(), returnType = BOOLEAN)
private object ShowPause : Fingerprint(definingClass = VIDEO_CONFIG, name = "v", parameters = emptyList(), returnType = BOOLEAN)

private fun verifyGetter(fingerprint: Fingerprint, field: String) {
    val m = fingerprint.method
    check(m.accessFlags == 17 && m.implementation?.registerCount == 1)
    val code = checkNotNull(m.implementation).instructions.toList()
    check(code.size == 2 && code[0].opcode == Opcode.IGET_OBJECT && code[1].opcode == Opcode.RETURN_OBJECT)
    val ref = (code[0] as? ReferenceInstruction)?.reference as? FieldReference
    check(ref?.definingClass == VIDEO_CONFIG && ref.name == field && ref.type == BOOLEAN)
}

@Suppress("unused")
val muteShoppingVideos = patch(
    name = "Mute shopping videos by default",
    description = "Request initial mute for videos with a Blinkit Compose video configuration. Does not stop playback or modify animations. Manual controls remain available where supported.",
    default = false
) {
    compatibleWith(videoTarget)
    extendWith("extensions/extension.mpe")
    execute {
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "video_mute") }
        verifyGetter(Muted, "muted")
        Muted.method.addInstructions(1, """
            invoke-static {v0}, Ldev/vtsal/blinkit/extension/RuntimePreferences;->mute(Ljava/lang/Boolean;)Ljava/lang/Boolean;
            move-result-object v0
        """.trimIndent())
    }
}

@Suppress("unused")
val showShoppingVideoControls = patch(
    name = "Show shopping video controls",
    description = "Request mute and pause controls for configured Blinkit Compose videos. Renderer and audio availability may still limit controls. Original playback and animation logic unchanged.",
    default = false
) {
    compatibleWith(videoTarget)
    extendWith("extensions/extension.mpe")
    execute {
        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { markInstalled(it, "video_controls") }
        verifyGetter(ShowMute, "showMute")
        verifyGetter(ShowPause, "showPause")
        ShowMute.method.addInstructions(1, """
            invoke-static {v0}, Ldev/vtsal/blinkit/extension/RuntimePreferences;->controls(Ljava/lang/Boolean;)Ljava/lang/Boolean;
            move-result-object v0
        """.trimIndent())
        ShowPause.method.addInstructions(1, """
            invoke-static {v0}, Ldev/vtsal/blinkit/extension/RuntimePreferences;->controls(Ljava/lang/Boolean;)Ljava/lang/Boolean;
            move-result-object v0
        """.trimIndent())
    }
}
