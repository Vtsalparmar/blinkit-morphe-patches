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

private const val APP = "Lcom/blinkit/BlinkitApplication;"
private const val ICON = "Lcom/blinkit/consumerapp/appicon/a;"
private const val EXT = "Ldev/vtsal/blinkit/extension/"
private const val NS = "http://schemas.android.com/apk/res/android"
private const val PKG = "com.grofers.customerapp"
private val target = Compatibility(
    name = "Blinkit", packageName = PKG, apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46, targets = listOf(AppTarget(version = "18.44.0",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180440), isExperimental = true))
)
private object ApplicationCreate : Fingerprint(definingClass = APP, name = "onCreate", parameters = emptyList(), returnType = "V")
private object ReconcileIcons : Fingerprint(definingClass = ICON, name = "c", parameters = listOf("Landroid/content/Context;"), returnType = "V")
private object SwitchIcons : Fingerprint(definingClass = ICON, name = "e", parameters = listOf("Landroid/content/Context;"), returnType = "V")

private fun installCallback(className: String) {
    val m = ApplicationCreate.method
    check(m.accessFlags == 17 && m.implementation?.registerCount == 1)
    val first = checkNotNull(m.implementation).instructions.first()
    val call = (first as? ReferenceInstruction)?.reference as? MethodReference
    check(first.opcode == Opcode.INVOKE_VIRTUAL && call?.definingClass == APP && call.name == "f" && call.parameterTypes.isEmpty() && call.returnType == "V")
    // Application initialization remains first, independent callbacks may share this insertion point.
    m.addInstructions(1, "invoke-static {p0}, $EXT$className;->install(Landroid/app/Application;)V")
}

@Suppress("unused")
val prefer120Hz = patch(
    name = "Prefer 120 Hz refresh rate",
    description = "Request a supported 120 Hz display mode at current resolution on activity resume, or the highest supported mode below 120 Hz. System policies may override it. No animation changes.",
    default = false
) {
    compatibleWith(target)
    extendWith("extensions/extension.mpe")
    execute { installCallback("RefreshPreference") }
}

@Suppress("unused")
val inAppIconPicker = patch(
    name = "In-app icon picker",
    description = "Add a Change app icon option on the profile screen. Switch between the patch-selected icon and two bundled seasonal icons on Android 13+. Custom HEX colors still require repatching.",
    default = false
) {
    compatibleWith(target)
    extendWith("extensions/extension.mpe")
    execute {
        val reconcile = ReconcileIcons.method
        val switch = SwitchIcons.method
        check(reconcile.accessFlags == 9 && reconcile.implementation?.registerCount == 13)
        check(switch.accessFlags == 9 && switch.implementation?.registerCount == 8)
        document("AndroidManifest.xml").use { manifest ->
            val apps = manifest.getElementsByTagName("application")
            check(apps.length == 1 && manifest.documentElement.getAttribute("package") == PKG)
            val app = apps.item(0) as Element
            val aliases = app.getElementsByTagName("activity-alias")
            val originals = (0 until aliases.length).map { aliases.item(it) as Element }
            val stock = setOf("$PKG.DEFAULT", "$PKG.HFS", "$PKG.DIWALI")
            check(originals.count { it.getAttributeNS(NS, "name") in stock } == 3)
            val home = "com.blinkit.home.HomeActivity"
            check(originals.filter { it.getAttributeNS(NS, "name") in stock }.all { it.getAttributeNS(NS, "targetActivity") == home })
            // New disabled aliases are deliberately distinct from the stock aliases recolored by Custom app icon.
            listOf("PATCH_HFS" to "_hfs", "PATCH_DIWALI" to "_diwali").forEach { (id, suffix) ->
                check(originals.none { it.getAttributeNS(NS, "name") == "$PKG.$id" })
                val alias = manifest.createElement("activity-alias")
                alias.setAttributeNS(NS, "android:name", "$PKG.$id")
                alias.setAttributeNS(NS, "android:targetActivity", home)
                alias.setAttributeNS(NS, "android:enabled", "false")
                alias.setAttributeNS(NS, "android:exported", "true")
                // No explicit label: inherit the app label, including Custom app name.
                alias.setAttributeNS(NS, "android:icon", "@mipmap/ic_launcher$suffix")
                alias.setAttributeNS(NS, "android:roundIcon", "@mipmap/ic_launcher${suffix}_round")
                val filter = manifest.createElement("intent-filter")
                val action = manifest.createElement("action")
                action.setAttributeNS(NS, "android:name", "android.intent.action.MAIN")
                val category = manifest.createElement("category")
                category.setAttributeNS(NS, "android:name", "android.intent.category.LAUNCHER")
                filter.appendChild(action)
                filter.appendChild(category)
                alias.appendChild(filter)
                app.appendChild(alias)
            }
        }
        // Prevent the two verified stock icon-management routines from undoing an explicit user choice.
        // When no manual choice is stored, preserve original behavior.
        val guard = """
            invoke-static {p0}, ${EXT}ProfileIconPicker;->hasManualChoice(Landroid/content/Context;)Z
            move-result v0
            if-eqz v0, :stock_icon
            return-void
            :stock_icon
            nop
        """.trimIndent()
        reconcile.addInstructions(0, guard)
        switch.addInstructions(0, guard)
        installCallback("ProfileIconPicker")
    }
}
