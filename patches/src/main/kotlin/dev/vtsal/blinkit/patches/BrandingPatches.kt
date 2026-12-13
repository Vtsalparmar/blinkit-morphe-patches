package dev.vtsal.blinkit.patches

import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import org.w3c.dom.Element

private const val NS = "http://schemas.android.com/apk/res/android"
private val target = blinkitCompatibility()
// All icon choices are made in the in-app gallery. Never recolor or replace
// official launcher resources at patch time.
@Suppress("unused")
val customAppIcon = patch(
    name = "Custom app icon",
    description = "Choose a launcher icon in Patches Settings. Keeps the original icon by default.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    execute {
        document("AndroidManifest.xml").use { markInstalled(it, "icon") }
    }
}

@Suppress("unused")
val themedAppIcon = patch(
    name = "Complete themed app icon support",
    description = "Adds support for themed launcher icons.",
    default = true
) {
    compatibleWith(target)
    execute {
        document("AndroidManifest.xml").use { markInstalled(it, "themed_icon") }
        listOf("ic_launcher_hfs", "ic_launcher_hfs_round", "ic_launcher_christmas", "ic_launcher_christmas_round").forEach { name ->
            document("res/mipmap-anydpi-v26/$name.xml").use { doc ->
                val icon = doc.documentElement
                check(icon.tagName == "adaptive-icon")
                if (icon.getElementsByTagName("monochrome").length == 0) {
                    val mono = doc.createElement("monochrome")
                    mono.setAttributeNS(NS, "android:drawable", "@drawable/ic_launcher_monochrome")
                    icon.appendChild(mono)
                }
            }
        }
    }
    finalize {
        // All execute blocks have run, so selection is known independently of order.
        // Do not pull Custom app icon or Settings in as a dependency.
        val custom = document("AndroidManifest.xml").use { doc ->
            val metadata = doc.getElementsByTagName("meta-data")
            (0 until metadata.length).any {
                val node = metadata.item(it) as Element
                node.getAttributeNS(NS, "name") == "dev.vtsal.blinkit.patch.icon" &&
                    node.getAttributeNS(NS, "value") == "true"
            }
        }
        if (custom) {
            // Approved custom artwork is fully opaque and is not a usable alpha mask.
            // Use the stock Blinkit monochrome glyph only on themed launchers.
            // Normal-color foreground/background and all original previews remain unchanged.
            listOf("midnight", "grocery", "rose", "festive").forEach { name ->
                val file = resourceFile("res/drawable-anydpi-v26/community_icon_$name.xml", copy = false)
                check(file.isFile) { "Missing gallery icon resource: $name" }
                val xml = file.readText(Charsets.UTF_8)
                if (!xml.contains("<monochrome")) {
                    check(xml.split("</adaptive-icon>").size == 2)
                    file.writeText(xml.replace("</adaptive-icon>",
                        "    <monochrome android:drawable=\"@drawable/ic_launcher_monochrome\" />\n</adaptive-icon>"), Charsets.UTF_8)
                }
            }
        }
    }

}
