package dev.vtsal.blinkit.extension;
import java.util.*;
import com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse;
import com.blinkit.commonwidgetized.ui.models.response.CwResponse;
import com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel;
import com.blinkit.quickdelivery.ui.snippets.data.VerticalRvContainerData;
import com.zomato.ui.atomiclib.data.text.TextData;
import com.zomato.ui.lib.utils.rv.data.TextSnippetType1Data;
public class HealthScoreReaderTest{
    static void check(boolean v){if(!v)throw new AssertionError();}
    static TextData text(String s){TextData t=new TextData();t.text=s;return t;}
    static Object row(String label,String value){TextSnippetType1Data r=new TextSnippetType1Data();r.titleData=text(label);if(value!=null)r.subtitle1Data=text(value);CwBaseSnippetModel w=new CwBaseSnippetModel();w.data=r;return w;}
    static CwPageResponse page(Object... data){CwResponse r=new CwResponse();r.snippets=Arrays.asList(data);CwPageResponse p=new CwPageResponse();p.isSuccess=true;p.response=r;return p;}
    public static void main(String[] args){
        Object heading=row("Nutrition facts (per 100 g)",null),fat=row("Total fat","3 g"),sat=row("Saturated fat","1 g"),sug=row("Total sugars","4 g"),salt=row("Salt","0.2 g");
        check(HealthScoreReader.read(page(heading,fat,sat,sug,salt)).score==100);
        check(!HealthScoreReader.read(page(heading,fat,sat,sug)).rated());
        check(HealthScoreReader.read(page(row("Ingredients","Oats")))==null);
        VerticalRvContainerData group=new VerticalRvContainerData();group.items=Arrays.asList(heading,fat,sat,sug,salt);
        check(HealthScoreReader.read(page(group)).score==100);
        group.items=Arrays.asList(fat,sat,sug,salt);
        check(!HealthScoreReader.read(page(heading,group)).rated());
        CwPageResponse failure=page(heading,fat,sat,sug,salt);failure.isSuccess=false;check(HealthScoreReader.read(failure)==null);
        check(HealthScoreReader.read(new Object())==null);
        check(HealthScoreReader.foodType("Namkeen & Mixtures"));
        check(HealthScoreReader.foodType("Rolled oats"));
        check(!HealthScoreReader.foodType("Face wash"));
        check(!HealthScoreReader.foodType("Pet food"));
        check(!HealthScoreReader.foodType("Unknown"));
        com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippetData type=new com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippetData();
        type.title=text("Type");type.subtitle=text("Namkeen & Mixtures");
        com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippetData price=new com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippetData();
        price.productId=732917;price.title=text("140 g");price.bottomTitle=text("₹49");
        com.blinkit.commons.ui.ui.snippets.containers.snippets.grid.GridContainerData prices=new com.blinkit.commons.ui.ui.snippets.containers.snippets.grid.GridContainerData();
        prices.items=Arrays.asList(price);
        HealthScoreReader.PageInfo food=HealthScoreReader.inspect(page(type,prices));
        check(food.food&&food.priceIds.contains(732917)&&!food.result.rated());
        com.blinkit.quickdelivery.ui.snippets.data.BlinkitHorizontalData attributes=new com.blinkit.quickdelivery.ui.snippets.data.BlinkitHorizontalData();
        attributes.items=Arrays.asList(type);
        check(HealthScoreReader.inspect(page(attributes,prices)).food);
        com.blinkit.commons.ui.ui.snippets.pdpItemSnippet.PdpVariantSnippetData single=new com.blinkit.commons.ui.ui.snippets.pdpItemSnippet.PdpVariantSnippetData();
        single.productId=732917;single.price=text("₹119");single.title=text("400 g");
        check(HealthScoreReader.inspect(page(attributes,single)).food);
        check(HealthScoreReader.inspect(page(attributes,single)).priceIds.contains(732917));
        check(HealthScoreReader.foodAttribute(type)==1);
        VerticalRvContainerData outer=new VerticalRvContainerData();outer.items=Arrays.asList(type,prices);
        check(HealthScoreReader.inspect(page(outer)).food);
        check(HealthScoreReader.inspect(page(outer)).priceIds.contains(732917));
        check(HealthScoreReader.inspect(page(type,prices,heading,fat,sat,sug,salt)).result.score==100);
        type.subtitle=text("Face wash");
        check(!HealthScoreReader.inspect(page(type,prices,heading,fat,sat,sug,salt)).food);
        check(!HealthScoreReader.inspect(page(prices,heading,fat,sat,sug,salt)).food);
        // Evidence from a later recommendation cannot classify the product.
        type.subtitle=text("Namkeen & Mixtures");
        check(!HealthScoreReader.inspect(page(prices,type)).food);
        System.out.println("Native model fixture and container isolation checks passed");
    }
}
