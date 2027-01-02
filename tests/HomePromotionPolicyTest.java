package dev.vtsal.blinkit.extension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class HomePromotionPolicyTest {
    // Field names mirror the Home feed models used by both apps.
    static final class ApiParams {String url;}
    static final class Vm {ApiParams t1=new ApiParams();}
    static final class Page {Response response=new Response();}
    static final class Response {List<?> snippets;Tracking pageTrackingData;}
    static final class Tracking {String eventName;}
    static final class Text {String text;}
    static final class Meta {Map<String,Object> widgetMeta;}
    static final class Sticky {Integer positionInParent;}
    static final class Layout {List<Sticky> stickyItems;}
    static final class Data {List<?> items;Text titleData;Object clickAction;Integer sectionCount;Float visibleCards;}
    static final class Row {String type;Data data=new Data();Meta tracking;Layout layoutDetails;}

    static Row row(String type,Object... items){Row r=new Row();r.type=type;if(items.length>0)r.data.items=Arrays.asList(items);return r;}
    static Row titled(String type,String title){Row r=row(type);r.data.titleData=new Text();r.data.titleData.text=title;return r;}
    static Row click(Row r,int count){r.data.clickAction="link";r.data.sectionCount=count;return r;}
    static Row image(){return click(row("v2_image_text_snippet_type_19"),1);}
    static Row meta(Row r,String title){r.tracking=new Meta();r.tracking.widgetMeta=Map.of("widget_title",title);return r;}
    static void expect(boolean b,String message){if(!b)throw new AssertionError(message);}
    static void same(List<?> rows,String message){expect(HomePromotionPolicy.filter(rows)==rows,message);}
    static void left(List<?> rows,String message,Object... kept){
        List<?> result=HomePromotionPolicy.filter(rows);
        expect(result.equals(Arrays.asList(kept)),message);
        expect(HomePromotionPolicy.filter(result).equals(result),message+" twice");
    }
    public static void main(String[] args){
        Row promise=titled("image_text_view_type_promise_time","Blinkit in"),search=row("search_bar_vr"),tabs=row("tab_snippet_type_3",row("tab_item_snippet_type_1"));
        Row header=row("grid_container_vr",promise,search,tabs,row("snippet_separator_vr"));
        Row bought=titled("image_text_vr_type_header","Frequently bought"),group=titled("group_image_snippet","Milk, Curd & Paneer");
        Row all=titled("image_text_vr_type_footer_v2","See all products");
        Row categories=row("grid_container_vr",titled("image_text_view_type_grid_item","Vegetables & Fruits"));
        Row stores=row("grid_container_vr",click(titled("b_image_text_snippet_type_1","Pet Store"),2),click(titled("b_image_text_snippet_type_1","Sports Store"),2));
        Row product=titled("product_card_type_unbounded_v2","Amul Milk");
        same(List.of(header,bought,group,all,categories,stores,product),"Keep normal Home");

        // The reported screen: masthead, offer carousel and featured strip.
        Row cup=click(titled("v2_image_text_snippet_type_30","Participate in the cup"),1);
        Row masthead=row("grid_container_vr",image(),row("snippet_separator_vr"),cup);
        Row santa=row("b_carousel_snippet",click(titled("v2_image_text_snippet_type_30","Let's play Secret Santa"),1),row("v2_image_text_snippet_type_68"));
        Row featured=titled("image_text_vr_type_header","<b>Featured this week</b>");
        Row strip=row("horizontal_list",titled("v2_image_text_snippet_type_10","Art Attack"),titled("v2_image_text_snippet_type_10","Durex"));
        left(List.of(header,masthead,bought,group,all,santa,featured,strip,categories),"Clear Home",header,bought,group,all,categories);
        left(List.of(header,row("horizontal_list",titled("story_snippet_type_1","Chocolate Paradise")),image(),row("b_carousel_snippet",row("v2_image_text_snippet_type_68")),product),"Sample feed",header,product);

        // Banners inside the search header. Search and tabs never move.
        Row mixed=row("grid_container_vr",promise,search,tabs,image(),cup);
        mixed.layoutDetails=new Layout();Sticky at=new Sticky();at.positionInParent=1;mixed.layoutDetails.stickyItems=List.of(at);
        same(List.of(mixed,product),"Keep the header row");
        expect(mixed.data.items.equals(List.of(promise,search,tabs)),"Clear header banners");
        Row before=row("grid_container_vr",image(),search,tabs);
        same(List.of(before,product),"Keep rows above the tabs");
        expect(before.data.items.size()==3,"Sticky positions stay valid");

        // Anything that is not clearly a promotion stays.
        same(List.of(row("b_carousel_snippet",product,row("v2_image_text_snippet_type_68"))),"Keep product carousels");
        same(List.of(titled("image_text_vr_type_header","Snacks"),strip),"Keep other strips");
        Row products=row("horizontal_list",product);
        left(List.of(featured,products,all),"Keep featured products",products,all);
        Row tile=click(row("v2_image_text_snippet_type_19"),3);
        same(List.of(row("grid_container_vr",tile,tile,tile)),"Keep picture tiles");
        same(List.of(row("horizontal_list",click(titled("v2_image_text_snippet_type_19","Dairy"),1))),"Keep titled rails");
        same(List.of(row("v2_image_text_snippet_type_19")),"Keep decoration");
        same(List.of(click(titled("v2_image_text_snippet_type_19","Payment pending"),1)),"Keep order and payment cards");
        same(List.of(row("new_server_widget")),"Keep unknown widgets");
        left(List.of(product,meta(row("grid_container_vr",tile,tile),"masthead_all_feed_v2"),all),"Named masthead",product,all);

        // Headings, separators and pages made only of banners.
        Row line=row("snippet_separator_vr"),offers=titled("image_text_vr_type_header","Offers for you");
        left(List.of(product,line,offers,row("b_carousel_snippet",image()),line,bought,group),"No stray heading",product,line,bought,group);
        left(List.of(bought,image(),group),"Keep a heading with content",bought,group);
        expect(HomePromotionPolicy.filter(List.of(image(),image())).size()==1,"Never empty a page");

        Page page=new Page();page.response.snippets=List.of(image(),product);
        Vm vm=new Vm();vm.t1.url="/v1/layout/search?q=a";
        HomePromotionPolicy.filterPage(vm,page);expect(page.response.snippets.size()==2,"Other pages stay");
        vm.t1.url="/v1/layout/feed?page=2";
        HomePromotionPolicy.filterPage(vm,page);expect(page.response.snippets.equals(List.of(product)),"Home page");
        page.response.snippets=List.of(image(),product);page.response.pageTrackingData=new Tracking();page.response.pageTrackingData.eventName="Homepage Visit";
        HomePromotionPolicy.filterPage(null,page);expect(page.response.snippets.equals(List.of(product)),"Home tracking");
        HomePromotionPolicy.filterPage(null,null);HomePromotionPolicy.filterPage(new Object(),new Object());
        expect(HomePromotionPolicy.homeUrl("https://x/v2/layout/feed")&&!HomePromotionPolicy.homeUrl("/v1/layout/feedback")&&!HomePromotionPolicy.homeUrl(""),"Home address");
        System.out.println("Home promotion checks passed");
    }
}
