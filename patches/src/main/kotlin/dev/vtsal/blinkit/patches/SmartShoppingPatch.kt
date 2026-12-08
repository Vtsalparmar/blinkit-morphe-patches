package dev.vtsal.blinkit.patches

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import org.w3c.dom.Element

private const val ACTIVITY = "dev.vtsal.blinkit.extension.SmartShoppingActivity"
@Suppress("unused")
val smartShoppingTools = patch(
    name = "Smart shopping tools",
    description = "Add a separate offline Smart Shopping launcher entry with unit price comparison, real discount, budget and price-change calculators. Manual input; does not modify product prices.",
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
        document("AndroidManifest.xml").use { manifest ->
            val ns = "http://schemas.android.com/apk/res/android"
            val apps = manifest.getElementsByTagName("application")
            check(apps.length == 1)
            check(manifest.documentElement.getAttribute("package") == "com.grofers.customerapp")
            val app = apps.item(0) as Element
            val activities = app.getElementsByTagName("activity")
            check((0 until activities.length).none { (activities.item(it) as Element).getAttributeNS(ns, "name") == ACTIVITY })
            val activity = manifest.createElement("activity")
            activity.setAttributeNS(ns, "android:name", ACTIVITY)
            activity.setAttributeNS(ns, "android:label", "Smart Shopping")
            activity.setAttributeNS(ns, "android:exported", "true")
            // The launcher can reuse an existing task for activities sharing the app's affinity.
            // This independent calculator must have its own task even when Blinkit is open.
            activity.setAttributeNS(ns, "android:taskAffinity", "com.grofers.customerapp.smartshopping")
            activity.setAttributeNS(ns, "android:launchMode", "singleTask")
            activity.setAttributeNS(ns, "android:allowTaskReparenting", "false")
            activity.setAttributeNS(ns, "android:theme", "@android:style/Theme.Material.Light.NoActionBar")
            val filter = manifest.createElement("intent-filter")
            val action = manifest.createElement("action")
            action.setAttributeNS(ns, "android:name", "android.intent.action.MAIN")
            val category = manifest.createElement("category")
            category.setAttributeNS(ns, "android:name", "android.intent.category.LAUNCHER")
            filter.appendChild(action)
            filter.appendChild(category)
            activity.appendChild(filter)
            app.appendChild(activity)
        }
    }
}
