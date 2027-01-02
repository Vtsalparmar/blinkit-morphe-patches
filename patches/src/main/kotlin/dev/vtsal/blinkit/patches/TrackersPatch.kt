package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Document
import org.w3c.dom.Element

private val target = Compatibility(
    name = "Blinkit",
    packageName = "com.grofers.customerapp",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0xF8CB46,
    targets = listOf(AppTarget(version = "18.49.1",
        versionCodes = mapOf(SupportedAbi.ARM64_V8A to 280180491),
        isExperimental = false))
)

private const val SETTINGS = "Ldev/vtsal/blinkit/extension/RuntimePreferences;"
private const val PAYLOAD = "Lcom/blinkit/analytics/consumer/client/models/ClientEventPayload;"
private const val TRACKED = "Lcom/blinkit/analytics/consumer/models/common/ParentChildTrackingData;"
private const val MAP = "Lkotlin/collections/builders/MapBuilder;"

/** AppsFlyer uses the base client. The subclass serves Blinkit's own log (h = 0) and Firebase (h = 1). */
private const val APPSFLYER = "Lcom/blinkit/analytics/consumer/client/a;"
private object AppsFlyerEvent : Fingerprint(definingClass = APPSFLYER, name = "c", parameters = listOf(PAYLOAD), returnType = "V")
private object AppsFlyerEventWithData : Fingerprint(definingClass = APPSFLYER, name = "d", parameters = listOf(PAYLOAD), returnType = "V")
private object AppsFlyerStart : Fingerprint(
    definingClass = "Lcom/blinkit/consumerapp/libraries/appsflyer/a;", name = "c", parameters = emptyList(), returnType = "V")

private const val CLIENT = "Lcom/blinkit/commons/core/analytics/client/a;"
private object FirebaseSetup : Fingerprint(definingClass = CLIENT, name = "b", parameters = listOf("Landroid/content/Context;"), returnType = "V")
private object FirebaseEvent : Fingerprint(definingClass = CLIENT, name = "c", parameters = listOf(PAYLOAD), returnType = "V")
private object FirebaseEventWithData : Fingerprint(definingClass = CLIENT, name = "d", parameters = listOf(PAYLOAD), returnType = "V")

/** "This product was seen" events: one for every card that scrolls past. */
private const val EVENTS = "Lcom/blinkit/analytics/consumer/core/f;"
private object ViewSeen : Fingerprint(definingClass = EVENTS, name = "i",
    parameters = listOf("Lcom/zomato/ui/atomiclib/uitracking/c;", MAP), returnType = "V")
private object WidgetSeen : Fingerprint(definingClass = EVENTS, name = "j", parameters = listOf(EVENTS, TRACKED), returnType = "V")
private object SeenEvent : Fingerprint(definingClass = "Lcom/blinkit/analytics/consumer/core/helper/a;", name = "a",
    parameters = listOf(MAP), returnType = "V")
private object DelayedSeenEvent : Fingerprint(definingClass = "Lcom/blinkit/analytics/consumer/core/helper/a;", name = "d",
    parameters = listOf(TRACKED), returnType = "V")

private object LogEntry : Fingerprint(definingClass = "Lcom/library/zomato/jumbo2/e;", name = "g",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "Lorg/json/JSONObject;"), returnType = "V")
private object LogHeader : Fingerprint(definingClass = "Lcom/library/zomato/jumbo2/f;", name = "b",
    parameters = listOf("Lcom/google/firebase/platforminfo/c;"), returnType = "Lorg/json/JSONObject;")

private const val ANDROID = "http://schemas.android.com/apk/res/android"
private val AD_PERMISSIONS = setOf("com.google.android.gms.permission.AD_ID",
    "android.permission.ACCESS_ADSERVICES_AD_ID", "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
    "android.permission.ACCESS_ADSERVICES_TOPICS")
/** Switches documented by Firebase. Messaging, Remote Config and user properties are not touched. */
private val FLAGS = mapOf(
    "google_analytics_adid_collection_enabled" to "false",
    "google_analytics_default_allow_ad_storage" to "false",
    "google_analytics_default_allow_ad_user_data" to "false",
    "google_analytics_default_allow_ad_personalization_signals" to "false",
    "firebase_performance_collection_deactivated" to "true",
    "firebase_crashlytics_collection_enabled" to "false",
    "firebase_sessions_enabled" to "false"
)
private fun Document.all(tag: String) = getElementsByTagName(tag).let { list -> (0 until list.length).map { list.item(it) as Element } }

@Suppress("unused")
val blockTrackers = patch(
    name = "Block trackers",
    description = "Stops AppsFlyer and Firebase analytics events, the advertising ID, product view tracking and live location in Blinkit's event log. Login, payments and notifications are not touched.",
    default = true
) {
    compatibleWith(target)
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        val stop = """
            invoke-static {}, $SETTINGS->blockTrackers()Z
            move-result v0
            if-eqz v0, :keep_event
            return-void
            :keep_event
            nop
        """.trimIndent()
        for ((event, flags, registers) in listOf(Triple(AppsFlyerEvent, 1, 5), Triple(AppsFlyerEventWithData, 1, 5),
            Triple(ViewSeen, 17, 9), Triple(WidgetSeen, 9, 6), Triple(SeenEvent, 17, 9), Triple(DelayedSeenEvent, 17, 5))) {
            check(event.method.accessFlags == flags && event.method.implementation?.registerCount == registers)
            event.method.addInstructions(0, stop)
        }
        for ((event, registers) in listOf(FirebaseSetup to 8, FirebaseEvent to 5, FirebaseEventWithData to 11)) {
            check(event.method.accessFlags == 17 && event.method.implementation?.registerCount == registers)
            event.method.addInstructions(0, """
                iget-byte v0, p0, $CLIENT->h:B
                if-eqz v0, :keep_event
                $stop
            """.trimIndent())
        }

        val start = AppsFlyerStart.method
        check(start.accessFlags == 9 && start.implementation?.registerCount == 3)
        // AppsFlyer itself stays on because it opens shared Blinkit links. It only stops sending device identity.
        start.addInstructions(0, """
            sget-object v1, Lcom/blinkit/consumerapp/libraries/appsflyer/a;->c:Lcom/appsflyer/AppsFlyerLib;
            if-eqz v1, :no_library
            invoke-static {}, $SETTINGS->blockTrackers()Z
            move-result v0
            invoke-virtual {v1, v0}, Lcom/appsflyer/AppsFlyerLib;->anonymizeUser(Z)V
            :no_library
            nop
        """.trimIndent())

        check(LogEntry.method.accessFlags == 9 && LogEntry.method.implementation?.registerCount == 10)
        LogEntry.method.addInstructions(0, """
            invoke-static {p0}, $SETTINGS->dropEvent(Ljava/lang/String;)Z
            move-result v0
            if-eqz v0, :keep_entry
            return-void
            :keep_entry
            nop
        """.trimIndent())

        val header = LogHeader.method
        val code = checkNotNull(header.implementation).instructions.toList()
        val key = code.withIndex().single { (_, i) -> ((i as? ReferenceInstruction)?.reference as? StringReference)?.string == "location_info" }.index
        val put = code[key + 1]
        val call = (put as? ReferenceInstruction)?.reference as? MethodReference
        check(call?.definingClass == "Lorg/json/JSONObject;" && call.name == "put" && put is FiveRegisterInstruction)
        header.addInstructions(key + 2, "invoke-static {v${(put as FiveRegisterInstruction).registerC}}, $SETTINGS->trimHeader(Lorg/json/JSONObject;)V")

        installCallback("RuntimePreferences")
        document("AndroidManifest.xml").use { manifest ->
            markInstalled(manifest, "trackers")
            val permissions = manifest.all("uses-permission").filter { it.getAttributeNS(ANDROID, "name") in AD_PERMISSIONS }
            check(permissions.any { it.getAttributeNS(ANDROID, "name") == "com.google.android.gms.permission.AD_ID" })
            permissions.forEach { it.parentNode.removeChild(it) }
            val app = manifest.all("application").single()
            for ((name, value) in FLAGS) {
                val entry = manifest.all("meta-data").firstOrNull { it.parentNode == app && it.getAttributeNS(ANDROID, "name") == name }
                    ?: manifest.createElement("meta-data").also { it.setAttributeNS(ANDROID, "android:name", name); app.appendChild(it) }
                entry.setAttributeNS(ANDROID, "android:value", value)
            }
        }
    }
}
