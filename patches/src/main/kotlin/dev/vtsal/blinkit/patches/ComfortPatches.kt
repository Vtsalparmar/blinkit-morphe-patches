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
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import org.w3c.dom.Element

private val target = Compatibility(
    name = "Blinkit",
    packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.44.0",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440),
        isExperimental = true))
)

private object Haptic : Fingerprint(
    definingClass = "Lcom/blinkit/base/core/utils/haptic/a;",
    name = "a", parameters = listOf("Landroid/content/Context;"), returnType = "V"
)

private object LottieRepeat : Fingerprint(
    definingClass = "Lcom/airbnb/lottie/LottieAnimationView;",
    name = "setRepeatCount", parameters = listOf("I"), returnType = "V"
)

private const val RATING_CLASS = "Lcom/blinkit/commons/ui/ui/popup/BlinkitAppRatingDialogFragment;"
private object DialogDispatcher : Fingerprint(
    definingClass = "Lcom/blinkit/quickdelivery/base/action/i;",
    name = "h",
    parameters = listOf("Landroid/content/Context;", "Ljava/lang/String;",
        "Lcom/blinkit/commons/ui/ui/popup/BlinkitGenericDialogData;",
        "Landroidx/fragment/app/w0;", "Ljava/lang/Integer;"),
    returnType = "V"
)

@Suppress("unused")
val reduceHapticFeedback = patch(
    name = "Reduce app haptic feedback",
    description = "Skip one verified Blinkit vibration helper. Other vibration paths and system notifications are unchanged.",
    default = false
) {
    compatibleWith(target)
    execute {
        val m = Haptic.method
        check(m.parameterTypes.map { it.toString() } == listOf("Landroid/content/Context;"))
        check(m.accessFlags == 9 && m.implementation?.registerCount == 5)
        m.addInstructions(0, "return-void")
    }
}

@Suppress("unused")
val reduceLottieLoops = patch(
    name = "Reduce repeating Lottie animations",
    description = "Allow animations to play once when a Lottie view requests repeat playback through its setter. Does not affect all animation paths; experimental.",
    default = false
) {
    compatibleWith(target)
    execute {
        val m = LottieRepeat.method
        check(m.parameterTypes.map { it.toString() } == listOf("I"))
        check(m.accessFlags == 1 && m.implementation?.registerCount == 4)
        // Zero repeats means one initial play. Do not stop animation completion callbacks.
        m.addInstructions(0, "const/4 p1, 0x0")
    }
}

@Suppress("unused")
val hideRatingDialog = patch(
    name = "Hide app-rating dialog",
    description = "Skip the verified app-rating dialog branch in the quick-delivery dialog dispatcher. Other alerts are unchanged.",
    default = false
) {
    compatibleWith(target)
    execute {
        val m = DialogDispatcher.method
        check(m.parameterTypes.map { it.toString() } == listOf(
            "Landroid/content/Context;", "Ljava/lang/String;",
            "Lcom/blinkit/commons/ui/ui/popup/BlinkitGenericDialogData;",
            "Landroidx/fragment/app/w0;", "Ljava/lang/Integer;"))
        check(m.accessFlags == 9 && m.implementation?.registerCount == 37)
        val instructions = checkNotNull(m.implementation).instructions
        val matches = instructions.withIndex().filter { (_, ins) ->
            ins.opcode == Opcode.NEW_INSTANCE &&
                ((ins as? ReferenceInstruction)?.reference as? TypeReference)?.type == RATING_CLASS
        }
        check(matches.size == 1) { "Expected one app-rating dialog construction; found ${matches.size}" }
        // Only this branch constructs the rating fragment. Its original path ends in return-void.
        m.addInstructions(matches.single().index, "return-void")
    }
}

@Suppress("unused")
val renameLauncher = patch(
    name = "Rename app to Blinkit Patched",
    description = "Change the app and its three launcher aliases to Blinkit Patched. Package name and icon remain unchanged.",
    default = false
) {
    compatibleWith(target)
    execute {
        document("AndroidManifest.xml").use { manifest ->
            val ns = "http://schemas.android.com/apk/res/android"
            val apps = manifest.getElementsByTagName("application")
            check(apps.length == 1)
            val app = apps.item(0) as Element
            val aliases = app.getElementsByTagName("activity-alias")
            val expected = setOf("com.grofers.customerapp.DEFAULT", "com.grofers.customerapp.HFS", "com.grofers.customerapp.DIWALI")
            val launchers = (0 until aliases.length).map { aliases.item(it) as Element }
                .filter { it.getAttributeNS(ns, "name") in expected }
            check(launchers.map { it.getAttributeNS(ns, "name") }.toSet() == expected)
            (listOf(app) + launchers).forEach {
                it.setAttributeNS(ns, "android:label", "Blinkit Patched")
            }
        }
    }
}
