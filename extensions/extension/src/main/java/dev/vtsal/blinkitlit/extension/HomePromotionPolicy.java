package dev.vtsal.blinkitlit.extension;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Removes banners, offer carousels and featured strips from the Home feed.
 * Only recognised promotions are removed. Every unknown row stays as supplied.
 */
public final class HomePromotionPolicy {
    private static final Pattern MARKUP=Pattern.compile("<[^>]*>|[*_]");
    private HomePromotionPolicy(){}
    /** KEEP: real content. SPACE: separator. STRIP: banner only when beside a promotion. */
    private enum Kind {KEEP,SPACE,STRIP,PROMO}

    static void filterPage(Object vm,Object page){
        Object response=get(page,"response");
        if(response==null||!(homeTracking(response)||homeRequest(vm)))return;
        filterField(response,"snippets");
        filterField(response,"components");
    }

    private static boolean homeTracking(Object response){
        Object tracking=get(response,"pageTrackingData");
        if(tracking==null)tracking=get(response,"tracking");
        return "Homepage Visit".equals(get(tracking,"eventName"))||"feed".equals(get(get(tracking,"leMeta"),"name"));
    }
    static boolean homeUrl(String url){
        int at=url.indexOf("/layout/feed");
        if(at<0)return false;
        int end=at+"/layout/feed".length();
        return end==url.length()||url.charAt(end)=='?'||url.charAt(end)=='/';
    }
    // Request fields have different obfuscated names in each app, so match by type.
    private static boolean homeRequest(Object vm){
        for(Class<?> c=vm==null?null:vm.getClass();c!=null&&c!=Object.class;c=c.getSuperclass())
            for(Field f:c.getDeclaredFields()){
                if(!f.getType().getSimpleName().equals("ApiParams"))continue;
                try{
                    f.setAccessible(true);
                    Object url=get(f.get(vm),"url");
                    if(url instanceof String&&homeUrl((String)url))return true;
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
        return false;
    }

    static Object get(Object o,String name){
        if(o==null)return null;
        try{Field f=MemberCache.inherited(o.getClass(),name);return f==null?null:f.get(o);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }
    static boolean set(Object o,String name,Object value){
        try{Field f=MemberCache.inherited(o.getClass(),name);if(f==null)return false;f.set(o,value);return true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }
    static String type(Object row){
        Object t=get(row,"type");
        return t instanceof String?(String)t:"";
    }
    static List<?> items(Object row){
        Object list=get(get(row,"data"),"items");
        return list instanceof List?(List<?>)list:null;
    }
    static String title(Object row){
        Object data=get(row,"data"),t=get(data,"titleData");
        if(t==null)t=get(data,"title");
        Object text=t instanceof String?t:get(t,"text");
        return text instanceof String?MARKUP.matcher((String)text).replaceAll(" ").trim():"";
    }
    private static boolean featured(Object row){
        String t=title(row).toLowerCase(Locale.ROOT);
        return header(type(row))&&(t.startsWith("featured")||t.startsWith("sponsored")||t.startsWith("in the spotlight"));
    }
    static boolean header(String t){
        return t.startsWith("image_text_vr_type_header")||t.startsWith("header_type_")||t.equals("header")||
            t.equals("media_header")||t.equals("flipper_header")||t.equals("appearance_header");
    }
    static boolean space(String t){
        return t.equals("snippet_separator_vr")||t.equals("separator")||t.equals("separator_v2_data")||
            t.equals("shadow_snippet")||t.startsWith("placeholder");
    }
    static boolean carousel(String t){
        return t.equals("b_carousel_snippet")||t.equals("carousal_list_vr")||t.equals("carousel");
    }
    static boolean horizontal(String t){return t.equals("horizontal_list")||t.equals("horizontal_container");}
    static boolean grid(String t){return t.equals("grid_container_vr")||t.equals("grid_container");}
    private static boolean offer(String t){
        return t.startsWith("story_snippet_type_")||t.equals("story")||t.equals("stories_container")||
            t.equals("video_banner_snippet")||t.equals("video_banner")||t.equals("b_promo_carousel_snippet")||
            t.startsWith("promo_card_")||t.equals("promo_voucher")||t.startsWith("multiple_offer_")||
            t.equals("multi_offer_carousel")||t.equals("spin_wheel")||t.startsWith("scratch_card_offer_");
    }
    static boolean media(String t){
        return t.equals("v2_image_text_snippet_type_19")||t.equals("image_text_snippet_type_19")||
            t.equals("v2_image_text_snippet_type_68")||t.equals("v2_image_text_snippet_type_30")||
            t.equals("z_v3_image_text_snippet_type_30")||t.equals("media_snippet")||t.equals("media_snippet_type_1")||
            t.equals("b_media_snippet_type_1")||t.startsWith("image_flipper_snippet_type_1")||
            t.equals("interactive_lottie_snippet_type_1")||t.equals("banner");
    }
    /** Other card models that only ever count as a banner beside a real promotion. */
    private static boolean strip(String t){
        return t.startsWith("v2_image_text_snippet_type_")||t.startsWith("image_text_snippet_type_")||
            t.startsWith("b_image_text_snippet_type_")||t.equals("info_strip_snippet")||
            t.equals("information_strip_snippet_data");
    }
    private static boolean structure(String t){
        return t.startsWith("search_bar")||t.startsWith("tab_")||t.contains("promise_time");
    }
    static boolean full(Object row){
        Object data=get(row,"data"),count=get(data,"sectionCount"),cards=get(data,"visibleCards"),
            weight=get(get(row,"layoutConfig"),"weight");
        return !(count instanceof Number&&((Number)count).intValue()>1)&&
            !(cards instanceof Number&&((Number)cards).floatValue()>=2f)&&
            !(weight instanceof Number&&((Number)weight).floatValue()<12f);
    }
    static boolean clickable(Object row){
        Object data=get(row,"data"),more=get(data,"secondaryClickActions");
        return get(data,"clickAction")!=null||(more instanceof Collection&&!((Collection<?>)more).isEmpty())||
            get(row,"interactions")!=null||get(get(get(data,"mediaContent"),"mediaData"),"clickAction")!=null;
    }
    private static boolean campaign(Object row){
        Object meta=get(get(row,"tracking"),"widgetMeta");
        if(!(meta instanceof Map))return false;
        for(String key:new String[]{"widget_title","widget_name"}){
            Object value=((Map<?,?>)meta).get(key);
            if(!(value instanceof String))continue;
            String s=((String)value).toLowerCase(Locale.ROOT);
            if(s.contains("masthead")||s.contains("banner")||s.contains("sponsor")||s.contains("lottie_header"))return true;
        }
        return false;
    }

    private static Kind kind(Object row,String parent,int depth){
        String t=type(row);
        if(space(t))return Kind.SPACE;
        String title=title(row);
        if(!title.isEmpty()&&DeliveryPromotionPolicy.essential(title))return Kind.KEEP;
        if(offer(t))return Kind.PROMO;
        if(media(t)){
            if(carousel(parent)||campaign(row))return Kind.PROMO;
            // An unclickable picture is decoration, not an advertisement.
            if(!full(row))return Kind.KEEP;
            if(!clickable(row))return Kind.STRIP;
            return horizontal(parent)&&!title.isEmpty()?Kind.STRIP:Kind.PROMO;
        }
        if(strip(t))return carousel(parent)||full(row)?Kind.STRIP:Kind.KEEP;
        if(depth>3||!(carousel(t)||horizontal(t)||grid(t)))return Kind.KEEP;
        List<?> children=items(row);
        if(children==null||children.isEmpty())return Kind.KEEP;
        boolean named=campaign(row),promo=named||carousel(t);
        for(Object child:children){
            Kind k=kind(child,t,depth+1);
            // Untitled picture tiles are kept unless the container is a named banner.
            if(k==Kind.KEEP&&!(named&&media(type(child))&&title(child).isEmpty()))return Kind.KEEP;
            promo|=k==Kind.PROMO;
        }
        return promo?Kind.PROMO:Kind.KEEP;
    }
    /** The card strip below a Featured heading, unless it lists products or other live content. */
    private static boolean featuredStrip(Object row){
        String t=type(row);
        if(!(horizontal(t)||carousel(t)||grid(t)))return false;
        List<?> children=items(row);
        if(children==null)return false;
        for(Object child:children){
            String c=type(child);
            if(!(space(c)||offer(c)||media(c)||strip(c)||carousel(c)))return false;
        }
        return true;
    }

    static List<?> filter(List<?> rows){
        if(rows==null||rows.isEmpty())return rows;
        int n=rows.size();
        boolean[] drop=new boolean[n];
        boolean changed=false,afterFeatured=false;
        for(int i=0;i<n;i++){
            Object row=rows.get(i);
            if(space(type(row)))continue;
            boolean f=featured(row);
            if(f||(afterFeatured&&featuredStrip(row))||kind(row,"",0)==Kind.PROMO)changed=drop[i]=true;
            else if(grid(type(row)))filterGrid(row);
            afterFeatured=f;
        }
        return changed?prune(rows,drop):rows;
    }
    /** Takes out the marked rows, then headings and separators that lost their content. */
    static List<?> prune(List<?> rows,boolean[] drop){
        int n=rows.size();
        // A heading left without the strip it introduced goes too.
        for(int i=0;i<n;i++){
            if(drop[i]||!header(type(rows.get(i))))continue;
            int next=i+1;
            while(next<n&&space(type(rows.get(next))))next++;
            if(next<n&&drop[next]&&!media(type(rows.get(next)))&&!content(rows,drop,next+1))drop[i]=true;
        }
        ArrayList<Object> kept=new ArrayList<>(n);
        boolean removed=false;
        for(int i=0;i<n;i++){
            Object row=rows.get(i);
            if(drop[i]){removed=true;continue;}
            // Do not stack two separators where a banner used to be.
            if(removed&&space(type(row))&&(kept.isEmpty()||space(type(kept.get(kept.size()-1)))))continue;
            removed=false;
            kept.add(row);
        }
        // Blinkit loads the next page from the last visible row.
        if(kept.isEmpty())kept.add(rows.get(n-1));
        return kept;
    }
    /** True when a heading still has its own content after the removed row. */
    private static boolean content(List<?> rows,boolean[] drop,int from){
        for(int i=from;i<rows.size();i++){
            String t=type(rows.get(i));
            if(space(t)||drop[i])continue;
            return !header(t);
        }
        return false;
    }
    /** Sticky rows are addressed by position, so nothing before them may move. */
    static int movable(Object row){
        int first=0;
        Object sticky=get(get(row,"layoutDetails"),"stickyItems");
        if(sticky instanceof List)for(Object s:(List<?>)sticky){
            Object at=get(s,"positionInParent");
            if(at instanceof Number)first=Math.max(first,((Number)at).intValue()+1);
        }
        return first;
    }
    /** Banners placed inside a mixed container, such as the search and category header. */
    private static void filterGrid(Object row){
        List<?> children=items(row);
        if(children==null)return;
        int first=movable(row);
        boolean top=false;
        for(int i=0;i<children.size();i++)if(structure(type(children.get(i)))){first=Math.max(first,i+1);top=true;}
        boolean only=top,promo=false;
        for(int i=first;i<children.size();i++){
            Kind k=kind(children.get(i),type(row),1);
            only&=k!=Kind.KEEP;promo|=k==Kind.PROMO;
        }
        if(!promo)return;
        ArrayList<Object> kept=new ArrayList<>(children.size());
        for(int i=0;i<children.size();i++){
            Object child=children.get(i);
            Kind k=i<first?Kind.KEEP:kind(child,type(row),1);
            if(k!=Kind.PROMO&&!(only&&k==Kind.STRIP))kept.add(child);
        }
        if(!kept.isEmpty())set(get(row,"data"),"items",kept);
    }
    private static void filterField(Object owner,String name){
        Object value=get(owner,name);
        if(!(value instanceof List))return;
        List<?> original=(List<?>)value,filtered=filter(original);
        if(filtered!=original)set(owner,name,filtered);
    }
}
