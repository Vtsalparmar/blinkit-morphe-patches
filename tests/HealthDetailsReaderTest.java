package dev.vtsal.blinkit.extension;
import java.util.*;
public class HealthDetailsReaderTest{
    static Map<String,Object> m(Object... args){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<args.length;i+=2)m.put((String)args[i],args[i+1]);return m;}
    static Object text(String t){return m("text",t);}
    static Object row(String a,String b){return m("title_data",text(a),"right_title_data",text(b));}
    static Object option(String t,boolean selected,Object... actions){return m("is_selected",selected,"selected_state",m("text",text(t),"actions",Arrays.asList(actions)),"unselected_state",m("text",text(t),"actions",Arrays.asList(actions)));}
    static void check(boolean v){if(!v)throw new AssertionError();}
    static List<Object> bhujia(){return Arrays.asList(row("Energy","604 kcal"),row("Protein","11.3 g"),row("Total carbohydrates","37 g"),row("Total sugar","0 g"),row("Added sugar","0 g"),row("Total fat","45.4 g"),row("Saturated fat","10.7 g"),row("Trans fat","0.2 g"),row("Sodium","1114 mg"));}
    static Object payload(Object toggle,List<Object> values){List<Object> list=new ArrayList<>();list.add(toggle);list.addAll(values);return m("is_success",true,"response",m("snippets",Arrays.asList(m("data",m("items",list)))));}
    static Object action(Object page){return m("title",text("View details"),"click_action",m("type","open_bottom_sheet_v2","data",m("data",page)));}
    public static void main(String[] args){
        Object toggle=m("title",text("Nutrition Info"),"first_option",option("1 serve (12 g)",false),"second_option",option("100 g",true));
        Object page=payload(toggle,bhujia());
        check(HealthDetailsReader.fromResponse(page).score==25);
        check(HealthDetailsReader.fromPrimary(Arrays.asList(action(page))).result.score==25);
        check(HealthDetailsReader.fromPrimary(Arrays.asList(m("title",text("Similar products"),"items",Arrays.asList(action(page))))).result==null);
        List<Object> bad=new ArrayList<>(bhujia());bad.add(row("Sodium","20 mg"));
        check(HealthDetailsReader.fromResponse(payload(toggle,bad))==null);
        Object serving=m("title",text("Nutrition Info"),"first_option",option("1 serve (12 g)",true),"second_option",option("100 g",false));
        check(HealthDetailsReader.fromResponse(payload(serving,bhujia()))==null);
        Object idAction=m("data",m("snippet_list_updater_ids",Arrays.asList("100g")));
        Object withUpdater=m("title",text("Nutrition Info"),"first_option",option("1 serve (12 g)",true),"second_option",option("100 g",false,idAction));
        Object updaterPage=m("snippets",Arrays.asList(withUpdater),"snippet_list_updater_data",m("100g",Arrays.asList(m("payload",m("snippets",bhujia()))),"serving",m("payload",m("snippets",bad))));
        check(HealthDetailsReader.fromResponse(updaterPage).score==25);
        check(HealthDetailsReader.fromPrimary(Arrays.asList(m("title",text("View details"),"click_action",m("type","open_bottom_sheet_v2","data",m("api_params",m("url","test")))))).status.equals("Details require server response"));
        Object nativeRoute=m("click_action",m("type","open_bottom_sheet_v2","data",m("config",m("page_type","nutritional_info_bottom_sheet"),"data",page)));
        check(HealthDetailsReader.fromPrimary(Arrays.asList(nativeRoute)).result.score==25);
        check(HealthDetailsReader.fromPrimary(Arrays.asList(nativeRoute)).nutritionRoute);
        check(HealthScoreReader.foodTitle("MOM Roasted Flavoured Makhana Cheddar Cheese"));
        check(HealthScoreReader.foodTitle("Too Yumm Spicy Korean Banana Chips (No Palm Oil)"));
        check(!HealthScoreReader.foodTitle("Chocolate body wash"));
        Object actionItem=m("title_data",text("View details"),"action_item_data",m("type","open_bottom_sheet_v2","data",m("config",m("page_type","nutritional_info_bottom_sheet"),"data",page)));
        check(HealthDetailsReader.fromPrimary(Arrays.asList(m("rows",Arrays.asList(actionItem)))).result.score==25);
        check(HealthDetailsReader.visiblePairs(Arrays.asList(new String[]{"Total fat","45.4 g"},new String[]{"Saturated fat","10.7 g"},new String[]{"Total sugar","0 g"},new String[]{"Sodium","1114 mg"})).score==25);
        check(HealthDetailsReader.visiblePairs(Arrays.asList(new String[]{"Total fat","45.4 g"},new String[]{"Saturated fat","10.7 g"},new String[]{"Total sugar","0 g"}))==null);
        check(HealthScoreReader.foodTitle("MOM Roasted Flavoured Makhana\nCheddar Cheese"));
        check(HealthScoreReader.foodTitle("Sunfeast Dark Fantasy Choco Fill\nCookies"));
        check(HealthScoreReader.foodTitle("Cadbury Choc Layered Cake (Eggless)"));
        check(!HealthScoreReader.foodTitle("Chocolate\nbody wash"));
        try{
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            try(java.util.zip.GZIPOutputStream out=new java.util.zip.GZIPOutputStream(bytes)){out.write("{\"snippets\":[]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            check("{\"snippets\":[]}".equals(HealthDetailsReader.inflate(java.util.Base64.getEncoder().encodeToString(bytes.toByteArray()))));
            check(HealthDetailsReader.inflate("not gzip")==null);
        }catch(java.io.IOException ex){throw new AssertionError(ex);}
        Object raw=m("is_success",true,"response",m("snippets",Arrays.asList(m("new_primary_container",m("items",Arrays.asList(action(page)))))));
        check(HealthDetailsReader.fromRawPage(raw).result.score==25);
        Object related=m("is_success",true,"response",m("snippets",Arrays.asList(m("recommended_products",Arrays.asList(action(page))))));
        check(HealthDetailsReader.fromRawPage(related).result==null);
        HealthRawCapture.capture(raw);
        Object typedPage=new Object(),transformed=new Object();
        HealthRawCapture.bind(typedPage);
        HealthRawCapture.carry(typedPage,transformed);
        HealthScoreReader.PageInfo unknown=new HealthScoreReader.PageInfo(false,Collections.emptySet(),HealthScorePolicy.unavailable(),"test",null);
        check(HealthRawCapture.merge(transformed,unknown).result.score==25);
        check(!HealthRawCapture.merge(new Object(),unknown).result.rated());
        Object actual=m("widget_type","box_pill","data",m("title",text("View details"),"click_action",m("type","open_bottom_sheet_v2","data",m("config",m("page_type","nutritional_info_bottom_sheet"),"response",m("type","plain","data",page)))));
        check(HealthDetailsReader.fromPrimary(Arrays.asList(actual)).result.score==25);
        check(HealthDetailsReader.fromBoundDetails(m("click_action",m("type","open_bottom_sheet_v2","data",m("data",page)))).result.score==25);
        List<Object> withIngredients=new ArrayList<>(bhujia());withIngredients.add(row("Ingredients","Edible Vegetable Oil (Rice Bran Oil), Tepary Bean Flour, Gram Flour, Iodised Salt"));
        HealthDetailsReader.Outcome ingredientRated=HealthDetailsReader.fromPrimary(Arrays.asList(action(payload(toggle,withIngredients))));
        check(ingredientRated.result.score==25);
        check(ingredientRated.result.reasons[4].startsWith("Ingredients: edible vegetable oil (rice bran oil), tepary bean flour"));
        Object ingredientsOnly=m("snippets",Arrays.asList(row("Ingredients","Oats, salt")));
        HealthDetailsReader.Outcome noScore=HealthDetailsReader.fromPrimary(Arrays.asList(action(ingredientsOnly)));
        check(noScore.result!=null&&!noScore.result.rated()&&noScore.result.reasons.length==2);
        check(HealthScoreReader.foodTitle("Happilo Premium Cranberry Date Bites"));
        Object pane=m("inline_panes",Arrays.asList(nativeRoute));
        check(HealthDetailsReader.fromPage(pane,Collections.emptyList()).result.score==25);
        HealthScorePolicy.Result attrs=HealthDetailsReader.fromAttributeRows(Arrays.asList(m("name","Ingredients","value","Oats, salt")));
        check(attrs!=null&&!attrs.rated()&&attrs.reasons.length==2);
        System.out.println("Native details payload, exact 100 g selection, updater ID and screenshot nutrition fixture passed");
    }
}
