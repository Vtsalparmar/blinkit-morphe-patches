import dev.vtsal.blinkit.extension.HealthScorePolicy;
import java.util.*;
public class HealthScorePolicyTest{
    static void check(boolean v){if(!v)throw new AssertionError();}
    static List<List<String>> rows(String... lines){
        List<List<String>> r=new ArrayList<>();for(String l:lines)r.add(Collections.singletonList(l));return r;
    }
    public static void main(String[] args){
        check(HealthScorePolicy.evaluate(3,1.5,5,.3).score==100);
        check(HealthScorePolicy.evaluate(17.5,5,22.5,1.5).score==50);
        check(HealthScorePolicy.evaluate(18,5.1,22.6,1.51).score==0);
        check(!HealthScorePolicy.evaluate(2,3,1,.1).rated());
        check(!HealthScorePolicy.evaluate(Double.NaN,1,1,.1).rated());
        check(!HealthScorePolicy.evaluate(90,10,30,1).rated());
        HealthScorePolicy.Result r=HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Total fat 3 g","Saturated fat 1 g","Total sugars 5 g","Sodium 120 mg"));
        check(r.rated()&&r.score==100);
        check(HealthScorePolicy.parse(rows("Nutrition facts (per 100 g)","Fat 18 g","Saturated fat 6 g","Sugars 24 g","Salt 2 g")).score==0);
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 ml","Fat 3 g","Saturated fat 1 g","Sugars 5 g","Salt 0.2 g")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Fat 3 g","Saturated fat 1 g","Sugars 5 g","Salt 0.2 g")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Fat 3 g","Saturated fat 1 g","Added sugar 0 g","Salt 0.2 g")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Fat 3 g","Saturated fat 1 g","Sugars 5 g","Salt 0.2 g","Per serving")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Fat 3 g","Saturated fat 1 g","Sugars 5 g","Salt 0.2 g","Salt 1.2 g")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Fat 3 g","Saturated fat 1 g","Recommended products","Sugars 5 g","Salt 0.2 g")).rated());
        check(!HealthScorePolicy.parse(rows("Nutrition facts","Per 100 g","Fat 3 g","Saturated fat 1 g","Sugars 5 g","Salt 0.2 g","Nutrition facts")).rated());
        check(HealthScorePolicy.parse(rows("Ingredients","Whole oats","No added sugar"))==null);
        List<List<String>> split=rows("Nutritional information","Per 100 g");
        split.add(Arrays.asList("Total fat","3 g"));split.add(Arrays.asList("Saturated fat","1 g"));split.add(Arrays.asList("Total sugar","4 g"));split.add(Arrays.asList("Salt","0.2 g"));
        check(HealthScorePolicy.parse(split).score==100);
        System.out.println("Nutrition threshold, missing data, section boundary, sodium conversion and mixed basis tests passed");
    }
}
