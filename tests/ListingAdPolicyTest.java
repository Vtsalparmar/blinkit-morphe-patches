package dev.vtsal.blinkit.extension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ListingAdPolicyTest {
    // Class and field names mirror the page models used by both apps.
    static final class ApiParams {String url;Map<String,String> queryParamsMap;Map<String,Object> bodyParamsMap;}
    static class CwViewModel {}
    static final class SearchListingViewModel extends CwViewModel {}
    static final class SplitDetailViewModel extends CwViewModel {}
    static final class CartViewModel extends CwViewModel {}
    static final class Page {Response response=new Response();}
    static final class Response {List<?> snippets;}
    static final class Text {String text;Text(String t){text=t;}}
    static final class Badge {Text text;Badge(String t){text=new Text(t);}}
    static final class Meta {Map<String,Object> widgetMeta,commonAttributes,entrySourceMap;}
    static final class Data {List<?> items;Text titleData,displayName;Object clickAction;Map<String,Object> overlayBadgesData;}
    static final class Row {String type;Data data=new Data();Meta tracking=new Meta();
        public String toString(){return type+(data.displayName!=null?":"+data.displayName.text:data.titleData!=null?":"+data.titleData.text:"");}}

    static Row row(String type,Object... items){Row r=new Row();r.type=type;if(items.length>0)r.data.items=new ArrayList<>(Arrays.asList(items));return r;}
    static Row titled(String type,String title){Row r=row(type);r.data.titleData=new Text(title);return r;}
    static Row product(String brand,String name,String ptype){
        Row r=row("product_card_type_unbounded_v3");r.data.displayName=new Text(name);
        r.tracking.commonAttributes=new HashMap<>(Map.of("brand",brand,"name",name,"ptype",ptype,"ads_campaign_id",""));
        return r;
    }
    static Row ad(Row r){r.tracking.commonAttributes=new HashMap<>(r.tracking.commonAttributes==null?Map.of():r.tracking.commonAttributes);r.tracking.commonAttributes.put("ads_campaign_id",185885.0);return r;}
    static Row banner(String slot){Row r=row("v2_image_text_snippet_type_30");r.data.clickAction="link";r.tracking.widgetMeta=Map.of("widget_title",slot);return r;}
    static void expect(boolean b,String message){if(!b)throw new AssertionError(message);}
    static void left(List<?> rows,String query,ListingAdPolicy.Kind kind,String message,Object... kept){
        List<?> result=ListingAdPolicy.filter(rows,query,kind);
        expect(result.equals(Arrays.asList(kept)),message+" "+result);
        expect(ListingAdPolicy.filter(result,query,kind).equals(result),message+" twice");
    }
    static void same(List<?> rows,String query,ListingAdPolicy.Kind kind,String message){
        expect(ListingAdPolicy.filter(rows,query,kind)==rows,message+" "+ListingAdPolicy.filter(rows,query,kind));
    }
    public static void main(String[] args){
        ListingAdPolicy.Kind search=ListingAdPolicy.Kind.SEARCH,category=ListingAdPolicy.Kind.CATEGORY,plain=ListingAdPolicy.Kind.PLAIN;
        Row heading=titled("image_text_vr_type_header","Showing results"),line=row("snippet_separator_vr");
        Row amul=product("Amul","Amul Taaza Toned Milk","Milk"),dairy=product("Mother Dairy","Mother Dairy Cow Milk","Milk");
        Row paid=ad(product("Country Delight","Country Delight Cow Milk","Milk")),gold=ad(product("Amul","Amul Gold Full Cream Milk","Milk"));

        // A search for a kind of product drops every marked product.
        left(List.of(heading,paid,gold,amul,dairy),"milk",search,"Search for milk",heading,amul,dairy);
        // A search for a brand keeps that brand, also when it is advertised.
        left(List.of(heading,paid,gold,amul,dairy),"Amul milk 500 ml",search,"Search for a brand",heading,gold,amul,dairy);
        Row lays=ad(product("Lay's","Lay's Classic Salted Potato Chips","Chips")),bingo=product("Bingo","Bingo Mad Angles Chips","Chips"),uncle=product("Uncle Chipps","Uncle Chipps Spicy Treat","Chips");
        left(List.of(lays,bingo,uncle),"chips",search,"Search for chips",bingo,uncle);
        for(String typed:new String[]{"lays","Lay's","lay’s chips","leys"})same(List.of(lays,bingo,uncle),typed,search,"Search for "+typed);
        Row kitkat=ad(product("Nestle","Nestle KitKat Chocolate Bar","Chocolate")),silk=product("Cadbury","Cadbury Dairy Milk Silk Chocolate Bar","Chocolate"),munch=product("Nestle","Nestle Munch Chocolate Bar","Chocolate");
        for(String typed:new String[]{"kitkat","kit kat","kitkt"})same(List.of(kitkat,silk,munch),typed,search,"Search for "+typed);
        left(List.of(kitkat,silk,munch),"chocolate",search,"Search for chocolate",silk,munch);
        same(List.of(ad(product("7UP","7UP Soft Drink 750 ml","Soft Drink")),product("Sprite","Sprite Soft Drink","Soft Drink")),"7up",search,"Search for 7up");

        // No mark, no change. Entry source ids only tell how the page was opened.
        Row opened=product("Amul","Amul Butter","Butter");opened.tracking.entrySourceMap=Map.of("ads_campaign_id",5);
        Row zero=product("Britannia","Britannia Butter","Butter");zero.tracking.commonAttributes.put("ads_campaign_id","0");
        same(List.of(heading,opened,zero,amul),"butter",search,"Keep normal products");
        Row labelled=product("Nutralite","Nutralite Butter","Butter");labelled.data.overlayBadgesData=Map.of("bottom_right",new Badge("Ad"));
        Row premium=product("President","President Butter","Butter");premium.data.overlayBadgesData=Map.of("top_center",new Badge("Premium"));
        left(List.of(labelled,premium,opened),"butter",search,"Ad label",premium,opened);

        // Pages with nothing but marked products belong to a brand the user opened.
        same(List.of(heading,paid,gold),"milk",search,"Never empty a page");
        same(List.of(heading,paid,gold),"",category,"Keep a brand page");
        same(List.of(amul,paid,gold),"",plain,"Keep a mostly advertised page");
        left(List.of(amul,dairy,paid),"",plain,"Plain product page",amul,dairy);

        // Rails: marked cards go, the rest stays, an emptied rail takes its heading along.
        Row sponsored=titled("image_text_vr_type_header","Brands for you");
        Row mixed=row("horizontal_list",paid,amul,gold);
        same(List.of(heading,mixed,dairy),"",category,"Keep a mixed rail");
        expect(mixed.data.items.equals(List.of(amul)),"Clear a mixed rail");
        left(List.of(amul,line,sponsored,row("horizontal_list",paid,line,gold),line,heading,dairy),"",category,"Advertised rail",amul,line,heading,dairy);
        Row shelf=row("horizontal_list",product("Cetaphil","Cetaphil Lotion","Lotion"));shelf.tracking.widgetMeta=Map.of("widget_title","monet_placeholder_23");
        left(List.of(amul,shelf,dairy),"milk",search,"Paid shelf",amul,dairy);
        same(List.of(amul,shelf,dairy),"cetaphil",search,"Paid shelf of the searched brand");

        // Banners: marked ones go everywhere, unmarked ones only on category pages.
        Row monet=banner("monet_banner_2"),service=banner("ambulance");
        left(List.of(service,amul,monet,dairy),"ambulance",search,"Keep services in search",service,amul,dairy);
        left(List.of(service,amul,monet,dairy),"",category,"Category banners",amul,dairy);
        Row marked=row("b_carousel_snippet",ad(banner("x")),ad(banner("y")));
        left(List.of(amul,marked,dairy),"milk",search,"Advertised carousel",amul,dairy);
        same(List.of(amul,titled("new_server_widget","x"),dairy,row("horizontal_list",titled("v2_image_text_snippet_type_10","Shop by brand"))),"milk",search,"Keep unknown widgets");

        // Page identification.
        expect(ListingAdPolicy.kind("CwViewModel","/v1/layout/search?q=a")==search&&ListingAdPolicy.kind("SearchListingViewModel","")==search,"Search page");
        expect(ListingAdPolicy.kind("SplitDetailViewModel","")==category&&ListingAdPolicy.kind("CwViewModel","/v1/layout/listing_widgets?l0_cat=1")==category,"Category page");
        expect(ListingAdPolicy.kind("CwViewModel","/v2/layout/brand?cart_id=1")==plain,"Plain page");
        for(String url:new String[]{"","/v1/layout/feed","/v1/layout/cart","/v1/layout/order_history","/v1/layout/address_change"})
            expect(ListingAdPolicy.kind("CwViewModel",url)==ListingAdPolicy.Kind.NONE,"Other page "+url);
        expect(ListingAdPolicy.kind("CartViewModel","/v5/carts")==ListingAdPolicy.Kind.NONE,"Cart page");

        Page page=new Page();ApiParams params=new ApiParams();
        page.response.snippets=List.of(paid,gold,amul,dairy);params.url="/v1/layout/search";params.queryParamsMap=Map.of("q","milk");
        ListingAdPolicy.filterPage(new CartViewModel(),null,page);expect(page.response.snippets.size()==4,"Cart stays");
        ListingAdPolicy.filterPage(new SearchListingViewModel(),params,page);expect(page.response.snippets.equals(List.of(amul,dairy)),"Search request");
        page.response.snippets=List.of(paid,gold,amul,dairy);params.queryParamsMap=null;params.url="/v1/layout/search?offset=20&q=amul%20milk&size=20";
        ListingAdPolicy.filterPage(new SearchListingViewModel(),params,page);expect(page.response.snippets.equals(List.of(gold,amul,dairy)),"Next page address");
        ListingAdPolicy.filterPage(null,null,null);ListingAdPolicy.filterPage(new Object(),new Object(),new Object());
        expect(ListingAdPolicy.query(null,"").isEmpty()&&ListingAdPolicy.query(params,"x?q=%zz").equals("%zz"),"Broken address");
        expect(ListingAdPolicy.words("Amul 500ml, दूध & 2 x 7UP").equals(new java.util.LinkedHashSet<>(List.of("amul","दूध","7up"))),"Words "+ListingAdPolicy.words("Amul 500ml, दूध & 2 x 7UP"));
        expect(!ListingAdPolicy.close("milk","bread")&&!ListingAdPolicy.close("oil","old")&&ListingAdPolicy.close("biscuit","biscuits"),"Word distance");
        System.out.println("Listing ad checks passed");
    }
}
