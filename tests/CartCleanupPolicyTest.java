package dev.vtsal.blinkit.extension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class CartCleanupPolicyTest {
    // Class and field names mirror the cart models used by both apps.
    static final class CartViewModel {}
    static final class CwCartViewModel {}
    static final class SearchListingViewModel {}
    static final class Page {Response response=new Response();}
    static final class Response {List<?> snippets;}
    static final class Text {String text;Text(String t){text=t;}}
    static final class Meta {Map<String,Object> commonAttributes;}
    static final class Sticky {Integer positionInParent;}
    static final class Layout {List<Sticky> stickyItems;}
    static final class Data {List<?> items;Text titleData;Object clickAction;}
    static final class Row {String type;Object data;Meta tracking=new Meta();Layout layoutDetails;
        public String toString(){return type+":"+(data==null?"":data.getClass().getSimpleName());}}
    // The older cart builds rows without a type around these models.
    static final class BHorizontalContainerData {List<?> items;BHorizontalContainerData(Object... i){items=new ArrayList<>(Arrays.asList(i));}}
    static final class GridContainerData {List<?> items;GridContainerData(Object... i){items=new ArrayList<>(Arrays.asList(i));}}
    static final class ImageTextDataTypeHeader {Text titleData,subtitleData;ImageTextDataTypeHeader(String t,String s){titleData=new Text(t);subtitleData=s==null?null:new Text(s);}}
    static final class SeparatorV2Data {}
    static final class CartShipmentData {}
    static final class CartItemProductCardData {}
    static final class BillDetailItemData {}
    static final class CartPromoStripData {}
    static final class BTipSnippetData {}
    static final class GiftWrappingSnippetData {}
    static final class DeliveryInstructionsV2Data {}
    static final class RewardCardSnippetData {}
    static final class RecommendationPill {}
    static final class Product {Double price;Product(double p){price=p;}}
    static final class ImageTextSnippetDataType13 {Text titleData;Object clickAction="link";}

    static Row row(String type,Object... items){Row r=new Row();r.type=type;Data d=new Data();if(items.length>0)d.items=new ArrayList<>(Arrays.asList(items));r.data=d;return r;}
    static Row titled(String type,String title){Row r=row(type);((Data)r.data).titleData=new Text(title);return r;}
    static Row click(Row r){((Data)r.data).clickAction="link";return r;}
    static Row old(Object data){Row r=new Row();r.data=data;return r;}
    static void expect(boolean b,String message){if(!b)throw new AssertionError(message);}
    static void same(List<?> rows,String message){expect(CartCleanupPolicy.filter(rows)==rows,message+" "+CartCleanupPolicy.filter(rows));}
    static void left(List<?> rows,String message,Object... kept){
        List<?> result=CartCleanupPolicy.filter(rows);
        expect(result.equals(Arrays.asList(kept)),message+" "+result);
        expect(CartCleanupPolicy.filter(result).equals(result),message+" twice");
    }
    public static void main(String[] args){
        // The new cart sends typed rows.
        Row address=row("cart_address_strip"),shipment=row("cart_shipment_data"),item=row("cart_item_product_card_v2"),second=row("product_card_cart_item_v2");
        Row coupon=row("coupon_snippet_type_1"),bill=row("cart_bill_item"),tip=row("b_tip_snippet"),wrap=row("gift_wrapping_snippet"),line=row("snippet_separator_vr");
        Row offer=row("multiple_offer_card_snippet"),voucher=row("promo_voucher"),pay=titled("v2_image_text_snippet_type_30","Ordering for someone else?");
        Row policy=titled("v2_image_text_snippet_type_10","Cancellation Policy"),billTitle=titled("image_text_vr_type_header","Bill details");
        Row card=row("product_card_type_small"),like=titled("image_text_vr_type_header","You might also like"),rail=row("horizontal_list",card,card);
        List<Row> needed=List.of(address,shipment,item,second,coupon,offer,voucher,wrap,billTitle,bill,bill,tip,click(pay),policy);
        same(needed,"Keep every cart row");
        left(List.of(address,shipment,item,second,line,like,rail,line,coupon,billTitle,bill,tip),"Suggestions with heading",address,shipment,item,second,line,coupon,billTitle,bill,tip);
        left(List.of(shipment,item,rail,billTitle,bill),"Suggestions without heading",shipment,item,billTitle,bill);
        left(List.of(shipment,item,like,card,card,card,billTitle,bill),"Suggestion grid",shipment,item,billTitle,bill);
        left(List.of(shipment,item,like,rail,titled("image_text_vr_type_footer_v2","See all products"),bill),"See all line",shipment,item,bill);
        left(List.of(shipment,item,row("grid_container_vr",like,line,rail),bill),"Grouped suggestions",shipment,item,bill);
        same(List.of(shipment,item,card,bill),"Keep a product without a heading");
        same(List.of(shipment,item,titled("image_text_vr_type_footer_v2","View all coupons"),bill),"Keep other lines");

        // Gifts, replacements and unavailable items stay.
        for(String heading:new String[]{"Claim your free gift","Similar items","Replace unavailable items","These are out of stock","Your free sample"})
            same(List.of(shipment,item,titled("image_text_vr_type_header",heading),rail,bill),"Keep "+heading);
        Row gift=row("product_card_type_small");gift.tracking.commonAttributes=Map.of("price",0.0);
        same(List.of(shipment,item,like,row("horizontal_list",gift,card),bill),"Keep a free product");
        same(List.of(shipment,item,like,row("horizontal_list",card,coupon),bill),"Keep a mixed rail");

        // Picture banners go, titled cards and coupon carousels stay.
        Row picture=click(row("v2_image_text_snippet_type_19"));
        left(List.of(shipment,item,picture,coupon,row("b_carousel_snippet",picture,click(row("v2_image_text_snippet_type_68"))),bill),"Banners",shipment,item,coupon,bill);
        left(List.of(shipment,item,billTitle,picture,bill),"Keep the heading above a banner",shipment,item,billTitle,bill);
        same(List.of(shipment,item,row("v2_image_text_snippet_type_19"),row("b_carousel_snippet",coupon,coupon),row("grid_container_vr",pay,picture),bill).subList(0,4),"Keep pictures without a link and coupon carousels");

        // Suggestions placed inside a group with other content.
        Row group=row("grid_container_vr",item,line,like,rail,line,wrap);
        same(List.of(address,group,bill),"Keep a mixed group");
        expect(((Data)group.data).items.equals(List.of(item,line,wrap)),"Clear a mixed group "+((Data)group.data).items);
        Row pinned=row("grid_container_vr",item,like,rail,wrap);pinned.layoutDetails=new Layout();Sticky at=new Sticky();at.positionInParent=3;pinned.layoutDetails.stickyItems=List.of(at);
        same(List.of(pinned,bill),"Keep a pinned group");
        expect(((Data)pinned.data).items.size()==4,"Sticky positions stay valid");

        // An empty cart shows nothing but suggestions, so they stay.
        same(List.of(titled("image_text_vr_type_header","Your cart is empty"),like,rail),"Keep an empty cart");

        // The older cart.
        Row oldShipment=old(new CartShipmentData()),oldItem=old(new CartItemProductCardData()),oldBill=old(new BillDetailItemData()),gap=old(new SeparatorV2Data());
        Row oldTitle=old(new ImageTextDataTypeHeader("Before you checkout",null)),pills=old(new BHorizontalContainerData(new RecommendationPill(),new RecommendationPill()));
        Row products=old(new BHorizontalContainerData(new Product(25),new Product(99))),none=old(new BHorizontalContainerData());
        Row oldTip=old(new BTipSnippetData()),strip=old(new CartPromoStripData()),gifts=old(new BHorizontalContainerData(new RewardCardSnippetData()));
        same(List.of(oldShipment,oldItem,gifts,strip,oldBill,gap,oldTip,old(new GiftWrappingSnippetData()),old(new DeliveryInstructionsV2Data()),none),"Keep every older cart row");
        left(List.of(oldShipment,oldItem,gap,oldTitle,pills,products,gap,strip,oldBill),"Older suggestions",oldShipment,oldItem,gap,strip,oldBill);
        left(List.of(oldShipment,oldItem,oldTitle,pills,none,oldBill,none),"Older empty list",oldShipment,oldItem,oldBill,none);
        same(List.of(oldShipment,oldItem,old(new ImageTextDataTypeHeader("Choose one","Claim your gift")),products,oldBill),"Keep older gifts");
        same(List.of(oldShipment,oldItem,old(new BHorizontalContainerData(new Product(0))),oldBill),"Keep an older free product");
        left(List.of(oldShipment,oldItem,old(new BHorizontalContainerData(new ImageTextSnippetDataType13(),new ImageTextSnippetDataType13())),oldBill),"Older banners",oldShipment,oldItem,oldBill);
        ImageTextSnippetDataType13 info=new ImageTextSnippetDataType13();info.titleData=new Text("Add GSTIN");
        same(List.of(oldItem,old(info),old(new BHorizontalContainerData(info)),old(new GridContainerData(new CartItemProductCardData(),new Product(10)))),"Keep older titled cards");

        Page page=new Page();page.response.snippets=List.of(shipment,item,like,rail,bill);
        CartCleanupPolicy.filterPage(new SearchListingViewModel(),page);expect(page.response.snippets.size()==5,"Other pages stay");
        CartCleanupPolicy.filterPage(new CwCartViewModel(),page);expect(page.response.snippets.equals(List.of(shipment,item,bill)),"New cart");
        page.response.snippets=List.of(oldItem,products);
        CartCleanupPolicy.filterPage(new CartViewModel(),page);expect(page.response.snippets.equals(List.of(oldItem)),"Older cart");
        CartCleanupPolicy.filterPage(null,null);CartCleanupPolicy.filterPage(new CartViewModel(),new Object());
        same(List.of(),"Nothing to do");
        System.out.println("Cart cleanup checks passed");
    }
}
