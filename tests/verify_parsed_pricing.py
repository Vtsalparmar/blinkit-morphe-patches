"""Exercise parsed model traversal with the verified native class/field shapes.
Fixtures contain synthetic strings only; no actual customer data."""
import subprocess,tempfile
from pathlib import Path
root=Path("extensions/extension/src/main/java/dev/vtsal/blinkit/extension")
fixtures={
"com.blinkit.commonwidgetized.compose.models.page.response.CwPageResponseV2":"""
public class CwPageResponseV2 {
  public Boolean isSuccess=true;
  public Object response;
  public Object postbackParams;
}""",
"com.blinkit.commonwidgetized.compose.models.response.CwResponseV2":"""
public class CwResponseV2 {
  public java.util.List<Object> components=new java.util.ArrayList<>();
  public Object actions;
}""",
"com.blinkit.commonwidgetized.compose.models.component.CwComposeComponentModel":"""
public class CwComposeComponentModel {
  public Object data;
  public Object stateMap;
  public Object interactions;
}""",
"com.blinkit.commons.compose.data.elements.TextData":"""
public class TextData {
  public String text;
  public TextData(String s){text=s;}
}""",
"com.blinkit.quickdelivery.ui.components.horizontalcontainer.HorizontalContainerData":"""
public class HorizontalContainerData {
  public java.util.List<Object> items=new java.util.ArrayList<>();
}""",
"com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse":"""
public class CwPageResponse {
  public Boolean isSuccess=true;
  public Object response;
}""",
"com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel":"""
public class CwBaseSnippetModel {
  public Object data;
  public Object tracking;
}""",
"com.blinkit.commonwidgetized.ui.models.response.CwResponse":"""
public class CwResponse {
  public java.util.List<Object> snippets=new java.util.ArrayList<>();
}""",
"com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData":"""
public class BillDetailItemData {
  public Object leftHeader,leftHeaderV2,rightHeader;
}""",
"com.zomato.ui.atomiclib.data.text.TextData":"""
public class TextData {
  public String text;
  public TextData(String s){text=s;}
}"""
}
test="""
import dev.vtsal.blinkit.extension.ParsedPricingShape;
import dev.vtsal.blinkit.extension.PricingContract;
import dev.vtsal.blinkit.extension.NativeBillSnapshot;
import com.blinkit.commonwidgetized.compose.models.page.response.CwPageResponseV2;
import com.blinkit.commonwidgetized.compose.models.response.CwResponseV2;
import com.blinkit.commonwidgetized.compose.models.component.CwComposeComponentModel;
import com.blinkit.commons.compose.data.elements.TextData;
import com.blinkit.quickdelivery.ui.components.horizontalcontainer.HorizontalContainerData;
public class ParsedPricingTest {
  static void ok(boolean v){if(!v)throw new AssertionError();}
  public static void main(String[] args){
    CwPageResponseV2 page=new CwPageResponseV2();
    CwResponseV2 response=new CwResponseV2();page.response=response;
    CwComposeComponentModel node=new CwComposeComponentModel();
    response.components.add(node);
    HorizontalContainerData container=new HorizontalContainerData();node.data=container;
    for(String text:new String[]{"Grand total","₹129","Delivery charge","₹35","Handling charge","₹11","Small cart charge","₹20"}){
      CwComposeComponentModel child=new CwComposeComponentModel();child.data=new TextData(text);container.items.add(child);
    }
    node.interactions=new TextData("Surge charge");
    node.stateMap=new TextData("Surge charge");
    response.actions=new TextData("Surge charge");
    page.postbackParams=new TextData("Surge charge");
    container.items.add(node); // cycle must be bounded
    ParsedPricingShape s=ParsedPricingShape.inspect(page);
    ok(s.kind==2&&s.errors==0&&!s.truncated);
    ok(s.labels==(2|8|16|32)&&s.currencyTexts==4&&s.numeric==0&&s.fields==0);
    page.isSuccess=false;ok(ParsedPricingShape.inspect(page).labels==0);
    ok(ParsedPricingShape.inspect(new Object()).kind==0);
    com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse lp=new com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse();
    com.blinkit.commonwidgetized.ui.models.response.CwResponse lr=new com.blinkit.commonwidgetized.ui.models.response.CwResponse();lp.response=lr;
    com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData row=new com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData();
    row.leftHeader=new com.zomato.ui.atomiclib.data.text.TextData("Grand total");
    row.rightHeader=new com.zomato.ui.atomiclib.data.text.TextData("₹129");
    com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel wrapper=new com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel();
    wrapper.data=row;wrapper.tracking=new com.zomato.ui.atomiclib.data.text.TextData("Surge charge");
    lr.snippets.add(wrapper);
    s=ParsedPricingShape.inspect(lp);ok(s.kind==1&&s.labels==2&&s.currencyTexts==1&&s.errors==0&&s.wrappers==1&&s.billRows==1);
    NativeBillSnapshot bill=NativeBillSnapshot.extract(lp);
    ok(bill!=null&&bill.total.compareTo(new java.math.BigDecimal("129"))==0);
    com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData fee=new com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData();
    fee.leftHeader=new com.zomato.ui.atomiclib.data.text.TextData("Handling charge");
    fee.rightHeader=new com.zomato.ui.atomiclib.data.text.TextData("₹11");
    lr.snippets.add(fee);
    bill=NativeBillSnapshot.extract(lp);ok(bill!=null&&bill.rows.size()==1&&bill.rows.get(0).value.equals("₹11"));
    fee.rightHeader=new com.zomato.ui.atomiclib.data.text.TextData("₹35 ₹11");
    bill=NativeBillSnapshot.extract(lp);ok(bill!=null&&bill.rows.get(0).value.equals("Not available"));
    fee.leftHeader=new com.zomato.ui.atomiclib.data.text.TextData("Grand total");
    fee.rightHeader=new com.zomato.ui.atomiclib.data.text.TextData("₹999");
    ok(NativeBillSnapshot.extract(lp)==null);
    ok(NativeBillSnapshot.money("₹1,234.56").compareTo(new java.math.BigDecimal("1234.56"))==0);
    ok(NativeBillSnapshot.money("₹35 ₹0")==null);
    ok(PricingContract.currencyText("₹1,234.56"));
    ok(!PricingContract.currencyText("Add ₹86 more"));
    ok(!PricingContract.currencyText("1234567890"));
    System.out.println("Parsed Compose/legacy model, privacy exclusion, cycle and currency-shape tests passed.");
  }
}"""
with tempfile.TemporaryDirectory() as d:
    p=Path(d)
    sources=[]
    for name,body in fixtures.items():
        package,cls=name.rsplit(".",1)
        file=p/(name.replace(".","/")+".java")
        file.parent.mkdir(parents=True,exist_ok=True)
        file.write_text("package "+package+";\n"+body,encoding="utf-8")
        sources.append(str(file))
    file=p/"ParsedPricingTest.java";file.write_text(test,encoding="utf-8");sources.append(str(file))
    subprocess.run(["javac","-encoding","UTF-8","-d",d,str(root/"PricingContract.java"),str(root/"ParsedPricingShape.java"),str(root/"NativeBillSnapshot.java"),*sources],check=True)
    subprocess.run(["java","-cp",d,"ParsedPricingTest"],check=True)
