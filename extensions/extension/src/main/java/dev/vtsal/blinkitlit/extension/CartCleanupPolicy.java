package dev.vtsal.blinkitlit.extension;

import static dev.vtsal.blinkitlit.extension.HomePromotionPolicy.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Removes product suggestions and picture banners from the cart.
 * Cart items, bill, coupons, offers, tip, address, delivery and payment rows
 * are never matched, and every unknown row stays as supplied.
 */
public final class CartCleanupPolicy {
    private CartCleanupPolicy(){}

    static void filterPage(Object vm,Object page){
        if(vm==null||!cart(vm.getClass().getSimpleName()))return;
        Object response=get(page,"response"),rows=get(response,"snippets");
        if(!(rows instanceof List))return;
        List<?> kept=filter((List<?>)rows);
        if(kept!=rows)set(response,"snippets",kept);
    }
    static boolean cart(String model){return model.equals("CartViewModel")||model.equals("CwCartViewModel");}

    /** Rows built inside the app carry no type, only the class of their content. */
    private static String model(Object row){
        Object data=get(row,"data");
        return (data==null?row:data).getClass().getSimpleName();
    }
    /** Children of a rail are either rows or the bare content. */
    private static List<?> children(Object row){
        List<?> list=items(row);
        if(list!=null)return list;
        Object bare=get(row,"items");
        return bare instanceof List?(List<?>)bare:null;
    }
    private static boolean gap(Object row){
        String m=model(row);
        return space(type(row))||m.equals("SeparatorV2Data")||m.equals("SnippetConfigSeparator")||m.equals("SnippetConfigSeparatorType");
    }
    private static boolean heading(Object row){
        String m=model(row);
        return header(type(row))||m.equals("ImageTextDataTypeHeader")||m.equals("ImageTextSnippetDataTypeHeaderLite")||
            m.equals("BImageTextSnippetHeaderType")||m.equals("HeaderType4Data");
    }
    private static boolean rail(Object row){
        String t=type(row),m=model(row);
        return horizontal(t)||carousel(t)||grid(t)||m.equals("BHorizontalContainerData")||m.equals("BlinkitHorizontalData")||
            m.equals("GridContainerData")||m.equals("ChipContainerData")||m.equals("BCarouselData");
    }
    private static boolean item(Object row){
        String t=type(row),m=model(row);
        return t.contains("cart_item")||t.equals("cart_order_item_snippet")||t.equals("cart_shipment_data")||
            m.contains("CartItem")||m.contains("ProductCardCart")||m.contains("CartOrderItem")||m.equals("CartShipmentData");
    }
    private static boolean suggested(Object row){
        String t=type(row),m=model(row);
        if(item(row)||t.startsWith("receiver_")||m.startsWith("Receiver")||free(row))return false;
        return t.startsWith("product_card_")||t.startsWith("food_product_card_")||m.equals("Product")||
            m.equals("RecommendationPill")||m.startsWith("ProductCard")||m.startsWith("FoodProductCard");
    }
    /** A card priced at zero is a gift the shopper can still pick. */
    private static boolean free(Object row){
        Object facts=get(get(row,"tracking"),"commonAttributes");
        Object price=facts instanceof java.util.Map?((java.util.Map<?,?>)facts).get("price"):null;
        if(price==null)price=get(row,"price");
        return price instanceof Number&&((Number)price).doubleValue()<=0;
    }
    private static String text(Object row){
        Object data=get(row,"data");
        if(data==null)data=row;
        StringBuilder all=new StringBuilder();
        for(String f:new String[]{"titleData","title","subtitleData","subtitle1Data","subtitle"}){
            Object value=get(data,f),text=value instanceof String?value:get(value,"text");
            if(text instanceof String)all.append(text).append(' ');
        }
        return all.toString();
    }
    /** Headings of gifts, replacements and order problems are not suggestions. */
    static boolean needed(String heading){
        String s=heading.toLowerCase(Locale.ROOT);
        for(String word:new String[]{"free gift","free sample","free item","freebie","your free","claim","unlock","reward",
            "replac","alternative","similar","substitut","instead","unavailable","out of stock","sold out","saved for later","required","prescription"})
            if(s.contains(word))return true;
        return DeliveryPromotionPolicy.essential(s);
    }
    /** A rail or group that holds nothing but suggested products and its own headings. */
    private static boolean suggestions(Object row,int depth){
        if(suggested(row))return true;
        List<?> children=rail(row)&&depth<4?children(row):null;
        if(children==null)return false;
        boolean product=false;
        for(Object child:children){
            if(child==null||gap(child))continue;
            if(heading(child)){if(needed(text(child)))return false;continue;}
            if(!suggestions(child,depth+1))return false;
            product=true;
        }
        return product;
    }
    /** A picture without any words. Titled cards can be services or order options. */
    private static boolean picture(Object row){
        String t=type(row);
        return (media(t)||model(row).equals("ImageTextSnippetDataType13"))&&text(row).trim().isEmpty();
    }
    private static boolean banner(Object row){
        String t=type(row);
        if(t.equals("video_banner_snippet")||t.equals("story")||t.startsWith("story_snippet_type_")||t.equals("stories_container"))return true;
        if(media(t))return picture(row)&&full(row)&&clickable(row);
        List<?> children=rail(row)?children(row):null;
        if(children==null)return false;
        boolean found=false;
        for(Object child:children){
            if(child==null||gap(child))continue;
            if(!picture(child)&&!banner(child))return false;
            found=true;
        }
        return found&&(carousel(t)||!grid(t)&&!model(row).equals("GridContainerData"));
    }

    static List<?> filter(List<?> rows){
        if(rows==null||rows.isEmpty())return rows;
        boolean filled=false;
        for(Object row:rows)filled|=row!=null&&holdsItem(row,0);
        // Suggestions on an empty cart are its only content.
        return filled?clean(rows,0,0):rows;
    }
    /** The empty product list or the "see all" line that belongs to removed suggestions. */
    private static boolean leftover(Object row){
        List<?> children=rail(row)?children(row):null;
        return children!=null&&children.isEmpty()||type(row).startsWith("image_text_vr_type_footer")||type(row).equals("footer");
    }
    private static boolean holdsItem(Object row,int depth){
        if(item(row))return true;
        List<?> children=depth<3&&rail(row)?children(row):null;
        if(children!=null)for(Object child:children)if(child!=null&&holdsItem(child,depth+1))return true;
        return false;
    }
    private static List<?> clean(List<?> rows,int first,int depth){
        int n=rows.size(),heading=-1;
        boolean[] drop=new boolean[n];
        // direct: nothing but suggestions followed the last heading.
        boolean changed=false,direct=false;
        for(int i=0;i<n;i++){
            Object row=rows.get(i);
            if(row==null||gap(row))continue;
            if(heading(row)){heading=i;direct=true;continue;}
            boolean keep=i<first||heading>=0&&needed(text(rows.get(heading))),banner=!keep&&banner(row);
            // A single card needs a heading to be a suggestion. A rail does not.
            boolean gone=!keep&&(banner||(suggested(row)?direct:suggestions(row,0)||direct&&drop[heading]&&leftover(row)));
            if(gone){
                changed=drop[i]=true;
                // The heading goes with the suggestions it introduced.
                if(direct&&!banner&&heading>=first)drop[heading]=true;
                continue;
            }
            direct=false;
            List<?> children=depth<2&&grid(type(row))?items(row):null;
            if(children==null)continue;
            List<?> kept=clean(children,movable(row),depth+1);
            if(kept!=children&&!kept.isEmpty())set(get(row,"data"),"items",kept);
        }
        if(!changed)return rows;
        ArrayList<Object> kept=new ArrayList<>(n);
        boolean removed=false;
        for(int i=0;i<n;i++){
            Object row=rows.get(i);
            if(drop[i]){removed=true;continue;}
            if(removed&&row!=null&&gap(row)&&(kept.isEmpty()||gap(kept.get(kept.size()-1))))continue;
            removed=false;
            kept.add(row);
        }
        return kept;
    }
}
