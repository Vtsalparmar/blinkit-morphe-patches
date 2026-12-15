package dev.vtsal.blinkit.extension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;

/** Bounded, read-only inspection of rendered model branches, not actions,
 * inactive states, tracking, arbitrary maps or credentials. Only counts/flags
 * escape this method. A currency-shaped text is not a confirmed total. */
public final class ParsedPricingShape {
    private static final Set<String> CHILDREN=new HashSet<>(Arrays.asList(
        "response","components","snippets","snippet","data","objects","items","children",
        "component","stickyComponents","pageConfig","pageLevelComponents",
        "sticky","stickyFooterSnippets","stickyHeaderSnippets","footer","header",
        "toolbarConfig","title","subtitle","leftHeader","leftHeaderV2","rightHeader",
        "text","textData","billComponents","label","value","valueText",
        "primaryText","secondaryText","leftText","rightText","content","body",
        "button","buttonData","rightButton","container","top","bottom"));
    public int kind,visited,labels,fields,numeric,currencyTexts,errors,wrappers,billRows;
    private final java.util.List<CartBillPolicy.Row> rows=new java.util.ArrayList<>();
    private java.math.BigDecimal total;
    private boolean ambiguous;
    public CartBillPolicy.Bill bill(long captured){
        return kind==1&&errors==0&&!truncated&&!ambiguous&&total!=null?
            new CartBillPolicy.Bill(total,captured,rows):null;
    }
    private static Object read(Object o,String name)throws ReflectiveOperationException{
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private static String header(Object value)throws ReflectiveOperationException{
        if(value==null)return null;
        if(value.getClass().getName().equals("com.blinkit.commons.core.models.MarkdownTextData"))
            value=read(value,"textData");
        if(value==null||!value.getClass().getName().equals("com.zomato.ui.atomiclib.data.text.TextData"))return null;
        Object raw=read(value,"text");
        if(!(raw instanceof String))return null;
        String s=((String)raw).trim();
        if(s.isEmpty()||s.length()>160)return null;
        for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return null;
        return s;
    }
    private void billRow(Object row){
        try{
            String left=header(read(row,"leftHeader")),right=header(read(row,"rightHeader"));
            if(left==null)left=header(read(row,"leftHeaderV2"));
            if(left==null||right==null)return;
            if(CartBillPolicy.totalLabel(left)){
                java.math.BigDecimal amount=CartBillPolicy.payable(right);
                if(amount==null||(total!=null&&total.compareTo(amount)!=0))ambiguous=true;
                else total=amount;
            }
            // Keep native fee labels and display text verbatim rather than
            // calculating the amount from a subset of fees. Exclude other
            // text, arbitrary markup rendering, and unknown payloads.
            if(right.contains("₹")||right.equalsIgnoreCase("free")||right.equalsIgnoreCase("waived")){
                if(rows.size()>=64){truncated=true;return;}
                for(CartBillPolicy.Row prior:rows)if(prior.title.equals(left)&&prior.value.equals(right))return;
                rows.add(new CartBillPolicy.Row(left,right));
            }
        }catch(ReflectiveOperationException|RuntimeException ignored){errors++;}
    }
    public boolean truncated;
    private static final class Node {
        final Object value;final int depth;
        Node(Object v,int d){value=v;depth=d;}
    }
    private static boolean uiType(String name){
        return name.equals("com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel")||
            name.startsWith("com.blinkit.commonwidgetized.compose.models.component.")||
            name.startsWith("com.blinkit.commonwidgetized.compose.models.response.")||
            name.startsWith("com.blinkit.commonwidgetized.ui.models.response.")||
            name.startsWith("com.blinkit.commonwidgetized.core.models.page.response.pagelevel.")||
            name.startsWith("com.blinkit.commons.compose.data.")||
            name.startsWith("com.blinkit.commons.ui.ui.snippets.")||
            name.startsWith("com.blinkit.quickdelivery.ui.components.")||
            name.startsWith("com.blinkit.quickdelivery.compose.components.")||
            name.startsWith("com.blinkit.quickdelivery.ui.widgets.common.models.")||
            name.equals("com.blinkit.commons.core.models.MarkdownTextData")||
            name.startsWith("com.zomato.ui.atomiclib.data.text.")||
            name.startsWith("com.zomato.ui.lib.compose.snippets.");
    }
    private static void push(ArrayDeque<Node> q,Object obj,int depth,ParsedPricingShape result){
        if(obj==null)return;
        if(q.size()>=4096||depth>24){result.truncated=true;return;}
        q.addLast(new Node(obj,depth));
    }
    public static ParsedPricingShape inspect(Object page){
        ParsedPricingShape s=new ParsedPricingShape();
        if(page==null)return s;
        String root=page.getClass().getName();
        if(root.equals("com.blinkit.commonwidgetized.compose.models.page.response.CwPageResponseV2"))s.kind=2;
        else if(root.equals("com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse"))s.kind=1;
        else return s;
        try{
            Field success=page.getClass().getDeclaredField("isSuccess");success.setAccessible(true);
            if(Boolean.FALSE.equals(success.get(page)))return s;
        }catch(ReflectiveOperationException|RuntimeException e){s.errors++;return s;}
        ArrayDeque<Node> q=new ArrayDeque<>();
        IdentityHashMap<Object,Boolean> seen=new IdentityHashMap<>();
        push(q,page,0,s);
        while(!q.isEmpty()&&s.visited<4096){
            Node n=q.removeFirst();Object obj=n.value;
            if(seen.put(obj,Boolean.TRUE)!=null)continue;
            s.visited++;
            if(obj instanceof List<?>){
                int count=0;
                for(Object item:(List<?>)obj){
                    if(++count>256){s.truncated=true;break;}
                    push(q,item,n.depth+1,s);
                }
                continue;
            }
            String name=obj.getClass().getName();
            if(name.equals("com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel"))s.wrappers++;
            if(name.equals("com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData")){s.billRows++;s.billRow(obj);}
            if(obj!=page&&!uiType(name))continue;
            for(Class<?> c=obj.getClass();c!=null&&c!=Object.class;c=c.getSuperclass()){
                if(c!=page.getClass()&&!uiType(c.getName()))break;
                for(Field f:c.getDeclaredFields()){
                    if(Modifier.isStatic(f.getModifiers())||f.isSynthetic())continue;
                    String key=f.getName();int flag=PricingContract.field(key);
                    if(flag==0&&!CHILDREN.contains(key))continue;
                    try{
                        f.setAccessible(true);Object value=f.get(obj);
                        if(value==null)continue;
                        s.fields|=flag;
                        if((flag&3)!=0&&value instanceof Number&&Double.isFinite(((Number)value).doubleValue()))s.numeric|=flag;
                        if(value instanceof String){
                            String text=(String)value;
                            s.labels|=PricingContract.label(text);
                            if(PricingContract.currencyText(text))s.currencyTexts++;
                        }else if(CHILDREN.contains(key)&&!(value instanceof Number)&&!(value instanceof Boolean)){
                            push(q,value,n.depth+1,s);
                        }
                    }catch(ReflectiveOperationException|RuntimeException ignored){s.errors++;}
                }
            }
        }
        if(!q.isEmpty())s.truncated=true;
        return s;
    }
}
