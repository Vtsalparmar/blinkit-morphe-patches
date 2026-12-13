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
        System.out.println("Native model fixture and container isolation checks passed");
    }
}
