package dev.vtsal.blinkit.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.document
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val HEALTH_VM = "Lcom/blinkit/quickdelivery/ui/screens/pdp/PDPViewModel;"
private const val HEALTH_FRAGMENT = "Lcom/blinkit/quickdelivery/ui/screens/pdp/PdpFragment;"
private const val HEALTH_CW = "Lcom/blinkit/commonwidgetized/ui/ui/viewmodel/CwViewModel;"
private const val HEALTH_MODE = "Lcom/blinkit/commons/core/loadingoverlays/ApiRequestType;"
private const val HEALTH_PAGE = "Lcom/blinkit/commonwidgetized/ui/models/page/response/CwPageResponse;"
private const val HEALTH_EXT = "Ldev/vtsal/blinkit/extension/ProductHealthScore;"
private object HealthRawPdp : Fingerprint(definingClass="Lcom/blinkit/quickdelivery/ui/pagetransformer/transformers/pdp/a;",name="a",
    parameters=listOf("Lcom/google/gson/n;","Lkotlin/coroutines/e;"),returnType=HEALTH_PAGE)
private object HealthNutritionAttach : Fingerprint(definingClass="Lcom/blinkit/quickdelivery/ui/screens/nutritionalInfo/NutritionalInfoSheetPageFragment;",name="A4",
    parameters=listOf("Landroid/os/Bundle;"),returnType="V")
private object HealthDelivery : Fingerprint(definingClass=HEALTH_CW,name="rA",
    parameters=listOf("Lcom/blinkit/commons/core/services/api/interfaces/d;",HEALTH_MODE,HEALTH_PAGE),returnType="V")
private object HealthPdpDelivery : Fingerprint(definingClass=HEALTH_VM,name="rA",
    parameters=listOf("Lcom/blinkit/commons/core/services/api/interfaces/d;",HEALTH_MODE,HEALTH_PAGE),returnType="V")
private object HealthRendered : Fingerprint(definingClass="Lcom/blinkit/commonwidgetized/ui/ui/view/fragment/CwFragment;",name="u4",
    parameters=listOf(HEALTH_MODE,"Lcom/blinkit/commonwidgetized/ui/models/response/CwResponse;"),returnType="V")
private object HealthSheetAction : Fingerprint(definingClass="Lcom/blinkit/quickdelivery/base/action/h;",name="k",
    parameters=listOf("Landroid/content/Context;","Lcom/blinkit/commonwidgetized/ui/models/actions/bottomsheet/OpenCwBottomSheetDataV2;"),returnType="V")
private object HealthRequest : Fingerprint(definingClass=HEALTH_VM,name="xz",
    parameters=listOf(HEALTH_MODE,"Z","Ljava/lang/String;"),returnType="V")
private object HealthAttach : Fingerprint(definingClass=HEALTH_FRAGMENT,name="A4",
    parameters=listOf("Landroid/os/Bundle;"),returnType="V")
private const val HEALTH_CONTAINER = "Lcom/blinkit/commons/ui/ui/snippets/containers/base/BaseContainerView;"
private object HealthContainerBind : Fingerprint(definingClass=HEALTH_CONTAINER,name="setCurrentData",
    parameters=listOf("Lcom/zomato/ui/atomiclib/utils/rv/data/UniversalRvData;"),returnType="V")
private const val HEALTH_RV = "Landroidx/recyclerview/widget/RecyclerView;"
private object HealthInsets : Fingerprint(definingClass=HEALTH_RV,name="V",
    parameters=listOf("Landroid/view/View;"),returnType="Landroid/graphics/Rect;")
private object HealthDraw : Fingerprint(definingClass=HEALTH_RV,name="draw",
    parameters=listOf("Landroid/graphics/Canvas;"),returnType="V")
private object HealthDetach : Fingerprint(definingClass=HEALTH_FRAGMENT,name="b3",
    parameters=emptyList(),returnType="V")

@Suppress("unused")
val productHealthScore = patch(
    name="Show product health score",
    description="Shows a nutrition score and short reasons when enough product information is available.",
    default=true
){
    compatibleWith(blinkitCompatibility())
    dependsOn(inAppIconPicker)
    extendWith("extensions/extension.mpe")
    execute {
        // Raw PDP transformer: p1 contains Gson JsonElement before decoding,
        // then holds the typed response after CHECK_CAST. The alternate
        // transformed response uses v1, preserving the original in v2.
        val raw=HealthRawPdp.method
        check(raw.accessFlags==17 && raw.implementation?.registerCount==4)
        val ri=checkNotNull(raw.implementation).instructions.toList()
        check(ri.size==13 && ri[5].opcode==Opcode.CHECK_CAST &&
            ri[10].opcode==Opcode.MOVE_RESULT_OBJECT && ri[11].opcode==Opcode.RETURN_OBJECT && ri[12].opcode==Opcode.RETURN_OBJECT)
        raw.addInstructions(11,"invoke-static {v2, v1}, $HEALTH_EXT->carryRaw(Ljava/lang/Object;Ljava/lang/Object;)V")
        raw.addInstructions(6,"invoke-static {p1}, $HEALTH_EXT->bindRaw(Ljava/lang/Object;)V")
        raw.addInstructions(0,"invoke-static {p1}, $HEALTH_EXT->captureRaw(Ljava/lang/Object;)V")
        val nutritionAttach=HealthNutritionAttach.method
        check(nutritionAttach.accessFlags==17 && nutritionAttach.implementation?.registerCount==2)
        val na=checkNotNull(nutritionAttach.implementation).instructions.toList()
        val ns=na.indices.single{
            val ref=(na[it] as? ReferenceInstruction)?.reference as? MethodReference
            na[it].opcode==Opcode.INVOKE_SUPER && ref?.definingClass=="Lcom/blinkit/commonwidgetized/ui/ui/view/dialog/fragment/CwFragmentForDialog;" && ref.name=="A4"
        }
        nutritionAttach.addInstructions(ns+1,"invoke-static {p0}, $HEALTH_EXT->attachNutritionSheet(Ljava/lang/Object;)V")
        val delivery=HealthDelivery.method
        check(delivery.accessFlags==1 && delivery.implementation?.registerCount==10)
        val body=checkNotNull(delivery.implementation).instructions.toList()
        check(body.take(3).all{
            val ref=(it as? ReferenceInstruction)?.reference as? MethodReference
            it.opcode==Opcode.INVOKE_VIRTUAL && ref?.definingClass=="Ljava/lang/Object;" && ref.name=="getClass"
        })
        // Both direct and deferred carousel responses invoke this stock base method.
        // Extension checks exact PDPViewModel and full request mode before doing work.
        delivery.addInstructions(3,"invoke-static {p0, p2, p3}, $HEALTH_EXT->receive(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V")
        // PDP override can defer its super call until the carousel becomes
        // visible. Capture the actual page before the deferral branch.
        val pdpDelivery=HealthPdpDelivery.method
        check(pdpDelivery.accessFlags==17 && pdpDelivery.implementation?.registerCount==10)
        val pd=checkNotNull(pdpDelivery.implementation).instructions.toList()
        check(pd[35].opcode==Opcode.IPUT_OBJECT && pd[36].opcode==Opcode.RETURN_VOID && pd[37].opcode==Opcode.INVOKE_SUPER)
        pdpDelivery.addInstructions(3,"invoke-static {p0, p2, p3}, $HEALTH_EXT->receive(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V")
        val rendered=HealthRendered.method
        check(rendered.accessFlags==1 && rendered.implementation?.registerCount==31)
        val rc=checkNotNull(rendered.implementation).instructions.toList()
        val rs=(rc[2] as? ReferenceInstruction)?.reference as? MethodReference
        check(rc[2].opcode==Opcode.INVOKE_SUPER_RANGE && rs?.definingClass=="Lcom/blinkit/commonwidgetized/ui/ui/view/fragment/base/BaseCwFragment;" && rs.name=="u4")
        rendered.addInstructions(0,"invoke-static/range {p0 .. p2}, $HEALTH_EXT->receiveRendered(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V")
        // Stock typed bottom-sheet handler: parameters are contiguous p0/p1,
        // so range form is required for its 30-register method.
        val sheet=HealthSheetAction.method
        check(sheet.accessFlags==9 && sheet.implementation?.registerCount==30)
        val sc=checkNotNull(sheet.implementation).instructions.toList()
        check(sc.any{
            val ref=(it as? ReferenceInstruction)?.reference as? MethodReference
            ref?.definingClass=="Lcom/blinkit/quickdelivery/base/action/h;" && ref.name=="l"
        })
        sheet.addInstructions(0,"invoke-static/range {p0 .. p1}, $HEALTH_EXT->observeNativeSheet(Ljava/lang/Object;Ljava/lang/Object;)V")
        val req=HealthRequest.method
        check(req.accessFlags==17 && req.implementation?.registerCount==6)
        val reqCode=checkNotNull(req.implementation).instructions.toList()
        val starts=reqCode.indices.filter{
            val ref=(reqCode[it] as? ReferenceInstruction)?.reference as? MethodReference
            reqCode[it].opcode==Opcode.INVOKE_SUPER &&
                ref?.definingClass=="Lcom/blinkit/commons/core/viewmodel/BaseApiVMImpl;" && ref.name=="xz" &&
                ref.parameterTypes.map{p->p.toString()}==listOf(HEALTH_MODE,"Z","Ljava/lang/String;")
        }
        check(starts.size==2)
        starts.asReversed().forEach{req.addInstructions(it,"invoke-static {p0, p1}, $HEALTH_EXT->clear(Ljava/lang/Object;Ljava/lang/Object;)V")}
        val attach=HealthAttach.method
        check(attach.accessFlags==17 && attach.implementation?.registerCount==16)
        val attachCode=checkNotNull(attach.implementation).instructions.toList()
        val superCall=attachCode.indices.single{
            val ref=(attachCode[it] as? ReferenceInstruction)?.reference as? MethodReference
            attachCode[it].opcode==Opcode.INVOKE_SUPER && ref?.definingClass=="Lcom/blinkit/commonwidgetized/ui/ui/view/fragment/CwFragment;" && ref.name=="A4"
        }
        attach.addInstructions(superCall+1,"invoke-static {p0}, $HEALTH_EXT->attach(Ljava/lang/Object;)V")
        val detach=HealthDetach.method
        check(detach.accessFlags==17 && detach.implementation?.registerCount==2)
        check(checkNotNull(detach.implementation).instructions.any{
            val ref=(it as? ReferenceInstruction)?.reference as? MethodReference
            it.opcode==Opcode.INVOKE_SUPER && ref?.definingClass=="Lcom/blinkit/commonwidgetized/ui/ui/view/fragment/CwFragment;" && ref.name=="b3"
        })
        detach.addInstructions(0,"invoke-static {p0}, $HEALTH_EXT->detach(Ljava/lang/Object;)V")
        // Exact native container data setter is a two-register iput-object/return.
        // Remove a local card before the view is reused by any other product.
        val container=HealthContainerBind.method
        check(container.accessFlags==17 && container.implementation?.registerCount==2)
        val cc=checkNotNull(container.implementation).instructions.toList()
        check(cc.size==2 && cc[0].opcode==Opcode.IPUT_OBJECT && cc[1].opcode==Opcode.RETURN_VOID)
        container.addInstructions(0,"invoke-static {p0}, $HEALTH_EXT->beforeContainerBind(Ljava/lang/Object;)V")
        // Add only on the fresh decor-inset calculation path. The loop
        // branches to the original cache-clean instruction; hook after that
        // instruction so both loop exits execute it. Cached returns stay intact.
        val inset=HealthInsets.method
        check(inset.accessFlags==17 && inset.implementation?.registerCount==12)
        val ic=checkNotNull(inset.implementation).instructions.toList()
        val last=ic.last()
        check(last.opcode==Opcode.RETURN_OBJECT && (last as OneRegisterInstruction).registerA==2)
        val dirty=(ic[ic.lastIndex-1] as? ReferenceInstruction)?.reference as? FieldReference
        check(ic[ic.lastIndex-1].opcode==Opcode.IPUT_BOOLEAN &&
            dirty?.definingClass=="Landroidx/recyclerview/widget/d1;" && dirty.name=="c")
        inset.addInstructions(ic.lastIndex,"invoke-static {p0, p1, v2}, $HEALTH_EXT->reserve(Landroid/view/ViewGroup;Landroid/view/View;Landroid/graphics/Rect;)V")
        // View.draw has already rendered children after its first super call.
        // Hook there, not at the final return (a stock branch jumps to that return).
        val draw=HealthDraw.method
        check(draw.accessFlags==1 && draw.implementation?.registerCount==10)
        val dc=checkNotNull(draw.implementation).instructions.toList()
        check(dc.count{it.opcode==Opcode.RETURN_VOID}==1 && dc.last().opcode==Opcode.RETURN_VOID)
        val superDraw=(dc.first() as? ReferenceInstruction)?.reference as? MethodReference
        check(dc.first().opcode==Opcode.INVOKE_SUPER && superDraw?.definingClass=="Landroid/view/View;" && superDraw.name=="draw")
        draw.addInstructions(1,"invoke-static {p0, p1}, $HEALTH_EXT->drawRating(Landroid/view/ViewGroup;Landroid/graphics/Canvas;)V")
        document("AndroidManifest.xml").use{markInstalled(it,"health_score")}
        installCallback("RuntimePreferences")
    }
}
