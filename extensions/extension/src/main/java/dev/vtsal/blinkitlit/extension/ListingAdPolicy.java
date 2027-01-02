package dev.vtsal.blinkitlit.extension;

import static dev.vtsal.blinkitlit.extension.HomePromotionPolicy.*;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Removes advertisements from search results and category pages.
 * A product goes only when Blinkit itself marked it as an advertisement, and
 * never when the search text names it, because the ad may be its only copy.
 */
public final class ListingAdPolicy {
    private ListingAdPolicy(){}
    /** PLAIN: any other product page, where only marked products may go. */
    enum Kind {NONE,SEARCH,CATEGORY,PLAIN}

    static Kind kind(String model,String url){
        if(model.equals("SearchListingViewModel")||url.contains("/layout/search")||url.contains("/layout/empty_search"))return Kind.SEARCH;
        if(model.equals("SplitDetailViewModel")||url.contains("/layout/listing"))return Kind.CATEGORY;
        if(url.isEmpty()||!(model.equals("CwViewModel")||model.equals("ComposeCwViewModel")))return Kind.NONE;
        int query=url.indexOf('?');
        String path=query<0?url:url.substring(0,query);
        for(String word:new String[]{"feed","cart","checkout","order","payment","address","profile","account","support","refund","print"})
            if(path.contains(word))return Kind.NONE;
        return Kind.PLAIN;
    }
    static void filterPage(Object vm,Object params,Object page){
        Object response=get(page,"response"),address=get(params,"url");
        if(response==null||vm==null)return;
        String url=address instanceof String?(String)address:"";
        Kind kind=kind(vm.getClass().getSimpleName(),url);
        if(kind==Kind.NONE)return;
        String query=kind==Kind.SEARCH?query(params,url):"";
        for(String field:new String[]{"snippets","components"}){
            Object rows=get(response,field);
            if(!(rows instanceof List))continue;
            List<?> kept=filter((List<?>)rows,query,kind);
            if(kept!=rows)set(response,field,kept);
        }
    }
    private static Object entry(Object map,String key){return map instanceof Map?((Map<?,?>)map).get(key):null;}
    static String query(Object params,String url){
        Object text=entry(get(params,"queryParamsMap"),"q");
        if(!(text instanceof String))text=entry(get(params,"bodyParamsMap"),"search_string");
        if(text instanceof String)return (String)text;
        // The next page repeats the text in its address.
        int at=Math.max(url.indexOf("?q="),url.indexOf("&q="));
        if(at<0)return "";
        int end=url.indexOf('&',at+3);
        String raw=end<0?url.substring(at+3):url.substring(at+3,end);
        try{return URLDecoder.decode(raw,"UTF-8");}catch(java.io.UnsupportedEncodingException|RuntimeException e){return raw;}
    }

    /** Numbers arrive as 185885 or 185885.0. Empty and zero mean no campaign. */
    private static boolean present(Object id){
        if(id==null)return false;
        String s=id.toString().trim();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c!='0'&&c!='.')return !(s.equals("null")||s.equals("-1")||s.equals("false"));
        }
        return false;
    }
    private static boolean campaign(Object map){
        return present(entry(map,"ads_campaign_id"))||present(entry(map,"ads_subcampaign_id"));
    }
    private static boolean label(Object o,int depth){
        if(o==null||depth>4)return false;
        if(o instanceof String){
            String s=((String)o).trim().toLowerCase(Locale.ROOT);
            return s.equals("ad")||s.equals("sponsored")||s.equals("advertisement");
        }
        if(o instanceof Map){for(Object child:((Map<?,?>)o).values())if(label(child,depth+1))return true;return false;}
        if(o instanceof List){for(Object child:(List<?>)o)if(label(child,depth+1))return true;return false;}
        for(String f:new String[]{"text","items","bottomRight","bottomLeft","bottomCenter","topRight","topLeft","topCenter"})
            if(label(get(o,f),depth+1))return true;
        return false;
    }
    /** Campaign ids on the card itself. The entry source only tells how the page was opened. */
    static boolean ad(Object row){
        Object tracking=get(row,"tracking"),data=get(row,"data");
        if(campaign(get(tracking,"commonAttributes"))||campaign(get(tracking,"widgetMeta")))return true;
        for(String f:new String[]{"overlayBadgesData","overlayBadgeData","overlayTags","topTag"})
            if(label(get(data,f),0))return true;
        return false;
    }
    /** Blinkit names its banner advertising slots monet_... */
    private static boolean slot(Object row){
        Object meta=get(get(row,"tracking"),"widgetMeta");
        for(String key:new String[]{"widget_title","widget_name","widget_tracking_id"}){
            Object value=entry(meta,key);
            if(value instanceof String&&((String)value).startsWith("monet_"))return true;
        }
        return false;
    }
    static boolean product(Object row){return type(row).contains("product_card");}
    private static boolean container(String t){return horizontal(t)||carousel(t)||grid(t);}

    private static final Set<String> SKIP=new HashSet<>(Arrays.asList("and","the","for","with","of","in","to","by","on","me","or","ka","ki","ke"));
    private static final Set<String> UNITS=new HashSet<>(Arrays.asList("g","gm","gms","gram","grams","kg","kgs","ml","l","ltr","litre","litres","pc","pcs","x","mg","cm","mm","m"));
    static Set<String> words(String text){
        LinkedHashSet<String> found=new LinkedHashSet<>();
        StringBuilder word=new StringBuilder();
        for(int i=0;i<=text.length();i++){
            char c=i<text.length()?text.charAt(i):' ';
            if(c=='\''||c=='\u2019'||c=='`')continue;
            if(Character.isLetterOrDigit(c)||Character.getType(c)==Character.NON_SPACING_MARK||
                Character.getType(c)==Character.COMBINING_SPACING_MARK){word.append(Character.toLowerCase(c));continue;}
            String w=word.toString();word.setLength(0);
            int digits=0;
            while(digits<w.length()&&Character.isDigit(w.charAt(digits)))digits++;
            if(w.length()<2||SKIP.contains(w)||digits==w.length()||(digits>0&&UNITS.contains(w.substring(digits))))continue;
            found.add(w);
        }
        return found;
    }
    /** Same word, a longer form of it, or one typing mistake. */
    static boolean close(String a,String b){
        if(a.equals(b))return true;
        int x=a.length(),y=b.length(),min=Math.min(x,y);
        if(min<3)return false;
        if(a.startsWith(b)||b.startsWith(a))return true;
        int allowed=min<4?0:min<8?1:2;
        if(allowed==0||Math.abs(x-y)>allowed)return false;
        int[] last=new int[y+1],row=new int[y+1];
        for(int j=0;j<=y;j++)last[j]=j;
        for(int i=1;i<=x;i++){
            row[0]=i;
            for(int j=1;j<=y;j++)row[j]=Math.min(Math.min(row[j-1],last[j])+1,last[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));
            int[] swap=last;last=row;row=swap;
        }
        return last[y]<=allowed;
    }
    private static boolean any(Set<String> words,String word){
        for(String w:words)if(close(w,word))return true;
        return false;
    }
    private static final class Product {
        final Set<String> name,group;
        final String brand;
        Product(Object row){
            Object data=get(row,"data"),facts=get(get(row,"tracking"),"commonAttributes");
            String title=first(entry(facts,"name"),entry(facts,"title"),get(get(data,"displayName"),"text"),get(get(data,"name"),"text"));
            String maker=first(entry(facts,"brand"),get(get(data,"brandName"),"text"));
            name=words(title+" "+maker);
            group=words(first(entry(facts,"ptype"))+" "+first(entry(facts,"l0_category"))+" "+first(entry(facts,"l1_category"))+" "+first(entry(facts,"l2_category")));
            brand=!maker.isEmpty()?maker.toLowerCase(Locale.ROOT):name.isEmpty()?"":name.iterator().next();
        }
        private static String first(Object... values){
            for(Object v:values)if(v instanceof String&&!((String)v).trim().isEmpty())return ((String)v).trim();
            return "";
        }
    }
    /** True when the search asks for this product by name, not only for its kind. */
    private static boolean named(Set<String> query,Product ad,List<Product> normal){
        for(String word:query){
            if(!any(ad.name,word))continue;
            // A word shared by several brands, such as milk, names a kind of product.
            Set<String> brands=new HashSet<>();
            for(Product p:normal)if(any(p.name,word)||any(p.group,word))brands.add(p.brand);
            if(brands.size()<2&&(brands.isEmpty()||!any(ad.group,word)))return true;
        }
        return false;
    }
    /** A paid shelf carries the mark itself and may list its products without one. */
    private static boolean shelf(Object row){return ad(row)||slot(row);}
    private static int collect(List<?> rows,List<Product> normal,boolean paid,int depth){
        int ads=0;
        for(Object row:rows){
            if(product(row)){if(paid||ad(row))ads++;else normal.add(new Product(row));}
            else if(depth<3&&container(type(row))&&items(row)!=null)ads+=collect(items(row),normal,paid||shelf(row),depth+1);
        }
        return ads;
    }

    static List<?> filter(List<?> rows,String query,Kind kind){
        if(rows==null||rows.isEmpty())return rows;
        ArrayList<Product> normal=new ArrayList<>();
        int ads=collect(rows,normal,false,0);
        // A page of advertised products only is a brand page the user opened.
        boolean products=ads>0&&!normal.isEmpty()&&(kind!=Kind.PLAIN||normal.size()>=ads);
        Filter filter=new Filter(words(query),normal,products,kind!=Kind.PLAIN);
        int n=rows.size();
        boolean[] drop=new boolean[n];
        boolean changed=false;
        for(int i=0;i<n;i++)changed|=drop[i]=filter.drops(rows.get(i),false,0);
        List<?> kept=changed?prune(rows,drop):rows;
        // Search also shows services as unmarked cards, so only categories lose every banner.
        return kind==Kind.CATEGORY?HomePromotionPolicy.filter(kept):kept;
    }
    private static final class Filter {
        final Set<String> query;final List<Product> normal;final boolean products,banners;
        Filter(Set<String> query,List<Product> normal,boolean products,boolean banners){
            this.query=query;this.normal=normal;this.products=products;this.banners=banners;
        }
        boolean drops(Object row,boolean paid,int depth){
            String t=type(row);
            if(space(t)||header(t))return false;
            if(product(row))return products&&(paid||ad(row))&&!named(query,new Product(row),normal);
            if(DeliveryPromotionPolicy.essential(title(row)))return false;
            List<?> children=container(t)?items(row):null;
            if(children==null||children.isEmpty())return banners&&(paid||ad(row)||media(t)&&slot(row));
            return depth<3&&children(row,children,paid||shelf(row),depth);
        }
        /** Takes marked cards out of a rail. True when nothing but headings would stay. */
        private boolean children(Object row,List<?> children,boolean paid,int depth){
            int first=movable(row);
            boolean[] drop=new boolean[children.size()];
            boolean changed=false,content=false;
            for(int i=0;i<drop.length;i++){
                Object child=children.get(i);
                changed|=drop[i]=drops(child,paid,depth+1);
                content|=!drop[i]&&!space(type(child))&&!header(type(child));
            }
            if(!changed)return false;
            if(!content)return true;
            ArrayList<Object> kept=new ArrayList<>(drop.length);
            for(int i=0;i<drop.length;i++)if(!drop[i]||i<first)kept.add(children.get(i));
            if(kept.size()<drop.length)set(get(row,"data"),"items",kept);
            return false;
        }
    }
}
