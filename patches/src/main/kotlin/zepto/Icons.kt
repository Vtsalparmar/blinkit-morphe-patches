package zepto

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import org.w3c.dom.Element

private const val NS = "http://schemas.android.com/apk/res/android"
private val target = Compatibility(
    name = "Zepto", packageName = "com.zeptoconsumerapp",
    apkFileType = ApkFileType.APKM, appIconColor = 0x7214CB,
    targets = listOf(AppTarget(version = "26.12.5",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 796), isExperimental = true))
)

private const val pkg = "com.zeptoconsumerapp"
private fun Element.attr(key:String, value:String) = setAttributeNS(NS,"android:$key",value)
private fun Element.child(tag:String) = (appendChild(ownerDocument.createElement(tag)) as Element)
private fun Element.all(tag:String) = getElementsByTagName(tag).let { nodes ->
    (0 until nodes.length).map { nodes.item(it) as Element }
}
private fun Element.nameOf() = getAttributeNS(NS,"name")
private fun Element.launcher() = all("intent-filter").single { f ->
    f.all("category").any { it.nameOf()=="android.intent.category.LAUNCHER" }
}
private fun writeXml(path:String, xml:String) {
    val file=resourceFile("res/$path.xml",copy=false)
    file.parentFile?.mkdirs()
    file.writeText(xml)
}
@Suppress("unused")
val zeptoIcons = patch(name="Zepto customizations",description="AMOLED, Insights, cart and delivery glow and launcher icons. Manage each in Patch settings.",default=true) {
    compatibleWith(target)
    extendWith("extensions/extension.mpe")
    execute {
        val styles=listOf(
            Triple("#181129","#C6FF54","M40,37 H71 L50,62 H68 L65,71 H34 L55,46 H37 Z"),
            Triple("#FF5348","#FFF4DD","M54,33 L72,45 V65 L54,75 L36,65 V45 Z M43,45 V50 H56 L43,61 V65 H65 V60 H52 L65,49 V45 Z"),
            Triple("#5522D8","#FFFFFF","M41,37 H69 V44 L50,63 H69 V71 H38 V64 L57,45 H41 Z M33,50 H46 L41,55 H33 Z M68,52 H76 V57 H63 Z"),
            Triple("#BDF9E6","#102F39","M57,32 L36,56 H51 L46,76 L73,48 H57 L63,32 Z")
        )
        styles.forEachIndexed { i,(bg,fg,path) ->
            writeXml("drawable/zp_bg$i","""<shape xmlns:android="$NS" android:shape="rectangle"><solid android:color="$bg"/></shape>""")
            writeXml("drawable/zp_fg$i","""<vector xmlns:android="$NS" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"><path android:fillType="evenOdd" android:fillColor="$fg" android:pathData="$path"/></vector>""")
            writeXml("drawable/zp_icon$i","""<adaptive-icon xmlns:android="$NS"><background android:drawable="@drawable/zp_bg$i"/><foreground android:drawable="@drawable/zp_fg$i"/></adaptive-icon>""")
        }
        document("AndroidManifest.xml").use { doc ->
            val app=doc.documentElement.all("application").single()
            val main=app.all("activity").single { it.nameOf().removePrefix(pkg)==".MainActivity" }
            val filter=main.launcher()
            main.removeChild(filter)
            app.all("activity-alias").filter { it.nameOf().contains("APP_ICON_CAMPAIGN_") }.forEach { it.removeChild(it.launcher()) }
            for (i in 0..4) {
                val alias=app.child("activity-alias")
                alias.attr("name","$pkg.PatchIcon$i")
                alias.attr("targetActivity","$pkg.MainActivity")
                alias.attr("enabled",(i==0).toString())
                alias.attr("exported","true")
                if(i>0) for(key in listOf("icon","roundIcon")) alias.attr(key,"@drawable/zp_icon${i-1}")
                alias.appendChild(filter.cloneNode(true))
            }
            val provider=app.child("provider")
            provider.attr("name","dev.vtsal.zepto.IconSettings")
            provider.attr("authorities","$pkg.patchicons")
            provider.attr("exported","false")
        }
    }
}
