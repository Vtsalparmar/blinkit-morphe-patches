package dev.vtsal.blinkit.extension;

import java.lang.reflect.Field;
import java.util.*;

/** Read only known native display-text rows of the current PDP response.
 * No whole-response reflection, scraping, account data, image OCR or network.
 * A section must be self-contained in one list. Unsupported rows are boundaries. */
final class HealthScoreReader {
    private static final String PAGE="com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse";
    private static final String RESPONSE="com.blinkit.commonwidgetized.ui.models.response.CwResponse";
    private static final String WRAPPER="com.blinkit.commonwidgetized.core.models.snippet.CwBaseSnippetModel";
    private static final String DATA="com.blinkit.quickdelivery.ui.snippets.data.";
    private static final String CONTAINERS="com.blinkit.commons.ui.ui.snippets.containers.snippets.";
    private static final String BOX="com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippetData";
    private static final String PRICE="com.blinkit.commons.ui.ui.snippets.pdpItemSnippet.PdpVariantSnippetData";
    private static final String TEXT="com.zomato.ui.atomiclib.data.text.";
    private static final String RV="com.zomato.ui.lib.utils.rv.data.";
    private static final String TS="com.zomato.ui.lib.organisms.snippets.textsnippet.";
    private static final String COLLAPSE="com.blinkit.commons.ui.ui.snippets.typeCollapsibleSnippetType1.";
    private static final Map<String,String[]> ROW_FIELDS=new HashMap<>();
    static{
        ROW_FIELDS.put(RV+"TextSnippetType1Data",new String[]{"titleData","subtitle1Data","subtitle2Data"});
        ROW_FIELDS.put(RV+"TextSnippetType2Data",new String[]{"titleData","subtitle1","leftTitle","leftSubtitle","rightTitle","rightSubtitle"});
        ROW_FIELDS.put(RV+"TextSnippetType3Data",new String[]{"titleData"});
        ROW_FIELDS.put(TS+"type22.TextSnippetType22Data",new String[]{"titleData","subtitle1Data"});
        ROW_FIELDS.put(TS+"type24.TextSnippetDataType24",new String[]{"titleData","subtitleData","subtitle1Data","subtitle2Data","subtitle3Data"});
        ROW_FIELDS.put(TS+"type4.TextSnippetType4Data",new String[]{"titleData","subtitleData","subtitle2Data"});
        ROW_FIELDS.put(TS+"type6.TextSnippetType10Data",new String[]{"titleData","subtitle","subtitle2"});
        ROW_FIELDS.put(TS+"type6.TextSnippetType6Data",new String[]{"titleData","subtitle1Data","subtitle2Data","expandableDescription"});
        ROW_FIELDS.put(TS+"type6.ZTextSnippetType6Data",new String[]{"titleData","subtitle1Data","subtitle2Data","expandableDescription"});
        ROW_FIELDS.put(COLLAPSE+"ExpandedData",new String[]{"titleData","subtitleData"});
        ROW_FIELDS.put("com.zomato.ui.lib.organisms.snippets.imagetext.v3type42.VerticalSubtitles",new String[]{"titleData","subtitleData"});
    }
    static Object field(Object obj,String name){
        if(obj==null)return null;
        try{Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    static boolean is(Object o,String name){return o!=null&&name.equals(o.getClass().getName());}
    private static String text(Object obj){
        if(!is(obj,TEXT+"TextData")&&!is(obj,TEXT+"ZTextData"))return null;
        Object v=field(obj,"text");
        return v instanceof CharSequence&&((CharSequence)v).length()<=4000?v.toString():null;
    }
    private static final class Scan{
        int nodes,found;
        boolean overflow;
        HealthScorePolicy.Result result;
        Set<Object> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        void found(HealthScorePolicy.Result r){
            if(r!=null){found++;result=found==1?r:HealthScorePolicy.unavailable();}
        }
        void visit(Object source,int depth){
            if(!(source instanceof List))return;
            if(depth>5||!seen.add(source)||((List<?>)source).size()>128){overflow=true;return;}
            List<List<String>> rows=new ArrayList<>();
            for(Object item:(List<?>)source){
                if(++nodes>300){overflow=true;return;}
                Object data=is(item,WRAPPER)?field(item,"data"):item;
                if(data==null){rows.add(Collections.emptyList());continue;}
                if(container(data)){
                    rows.add(Collections.emptyList());visit(field(data,"items"),depth+1);continue;
                }
                if(is(data,COLLAPSE+"TextCollapsibleSnippetData")){
                    rows.add(Collections.emptyList());visit(field(data,"expandedData"),depth+1);continue;
                }
                String[] names=ROW_FIELDS.get(data.getClass().getName());
                if(names==null){rows.add(Collections.emptyList());continue;}
                List<String> line=new ArrayList<>();
                for(String name:names){String t=text(field(data,name));if(t!=null&&!t.trim().isEmpty())line.add(t);}
                rows.add(line);
                if(is(data,RV+"TextSnippetType3Data")){
                    // A separate list must have its own header/basis; never mix scopes.
                    visit(field(data,"verticalSubtitles"),depth+1);
                }
            }
            found(HealthScorePolicy.parse(rows));
        }
    }
    static Object unwrap(Object x){return is(x,WRAPPER)?field(x,"data"):x;}
    static boolean container(Object x){
        return is(x,DATA+"VerticalRvContainerData")||is(x,DATA+"GridContainerData")||
            is(x,CONTAINERS+"grid.GridContainerData")||is(x,CONTAINERS+"vertical.VerticalContainerData")||
            is(x,DATA+"BlinkitHorizontalData")||is(x,CONTAINERS+"horizontal.BHorizontalContainerData")||
            is(x,DATA+"ChipContainerData")||is(x,CONTAINERS+"chip.ChipContainerData");
    }
    private static List<?> items(Object x){Object v=field(x,"items");return v instanceof List?(List<?>)v:Collections.emptyList();}
    private static String textField(Object x,String f){Object v=field(x,f);if(v instanceof String)return (String)v;return text(v);}
    private static final Set<String> FOOD_TYPES=new HashSet<>(Arrays.asList(
        "fruits & vegetables","dairy & breakfast","bakery & biscuits","snacks & munchies","sweet tooth","atta, rice & dal","dry fruits, masala & oil","sauces & spreads","chicken, meat & fish","cold drinks & juices","tea, coffee & health drinks","instant & frozen food","makhana","roasted makhana","banana chips","fox nuts","snacks","namkeens","dry fruits, nuts & seeds","namkeen & mixtures","bhujia & mixtures","namkeen snacks","namkeen","bhujia","chips & wafers","potato chips","chips","nachos","popcorn","papad & fryums","healthy snacks",
        "biscuits","cookies","biscuits & cookies","crackers","rusk","bread","breads & buns","cakes","cake","bakery","breakfast cereals","oats","rolled oats","muesli","granola","corn flakes",
        "peanut butter","nut butter","jam","jams & spreads","honey","chocolate","chocolates","candy","sweets","indian sweets","ice cream","frozen desserts","desserts",
        "rice","atta","wheat flour","flour","poha","sooji","dalia","dal","pulses","lentils","millets","grains","dry fruits","nuts","seeds","dry fruits & nuts",
        "edible oil","cooking oil","rice bran oil","sunflower oil","mustard oil","olive oil","soybean oil","ghee","butter","salt","sugar","jaggery","spices","masala","mixed spices",
        "milk","curd","yogurt","yoghurt","paneer","cheese","dairy","eggs","egg","chicken","fish","meat","seafood","fruits","vegetables","fresh fruits","fresh vegetables",
        "noodles","instant noodles","pasta","soup","sauces","ketchup","mayonnaise","pickles","ready to eat","ready to cook","frozen snacks",
        "tea","coffee","fruit juice","juice","soft drinks","carbonated drinks","beverages","energy drinks","drinking water","packaged drinking water","coconut water"
    ));
    static boolean foodType(String s){return s!=null&&FOOD_TYPES.contains(HealthScorePolicy.clean(s).replace(" and "," & "));}
    private static final class Category {
        boolean food,unknown;
        void add(String label,String value){
            if(label==null||value==null)return;
            String key=HealthScorePolicy.clean(label).replaceFirst(":$","");
            if(!key.equals("type")&&!key.equals("category")&&!key.equals("product type")&&!key.equals("food type"))return;
            if(foodType(value))food=true;else unknown=true;
        }
    }
    private static void category(Object x,Category c,int depth,int[] limit){
        if(x==null||depth>5||--limit[0]<0)return;
        x=unwrap(x);
        if(container(x)){for(Object item:items(x))category(item,c,depth+1,limit);return;}
        if(is(x,BOX)||is(x,DATA+"AttributePillSnippetData")){
            String label=textField(x,"title");
            if(label==null||label.trim().isEmpty())label=textField(x,"bottomTitle");
            for(String f:new String[]{"subtitle","bottomTitle","bottomSubtitle","subtitle2","rightSubtitle"}){
                String value=textField(x,f);if(value!=null&&!value.trim().isEmpty()&&!value.equals(label)){c.add(label,value);break;}
            }
        }
        String[] names=ROW_FIELDS.get(x==null?"":x.getClass().getName());
        if(names!=null){
            ArrayList<String> values=new ArrayList<>();
            for(String name:names){String t=textField(x,name);if(t!=null&&!t.trim().isEmpty())values.add(t);}
            if(values.size()==2)c.add(values.get(0),values.get(1));
        }
    }
    /** Exact native attribute pair, also usable after stock data conversion. */
    static int foodAttribute(Object x){
        x=unwrap(x);
        if(!is(x,BOX)&&!is(x,DATA+"AttributePillSnippetData"))return 0;
        Category c=new Category();category(x,c,0,new int[]{8});
        return c.unknown?-1:c.food?1:0;
    }
    private static boolean rupees(Object x,String f){
        Object v=field(x,f);String s=text(v);
        String prefix=textField(v,"prefixText");
        if(s==null)return false;
        return (s.matches("(?s).*₹\\s*[0-9].*")||
            s.matches("(?is).*\\b(?:rs\\.?|inr)\\s*[0-9].*")||
            ("₹".equals(prefix)&&s.matches("\\s*[0-9].*")));
    }
    static Set<Integer> priceGroup(Object x){
        x=unwrap(x);Set<Integer> ids=new LinkedHashSet<>();
        if(is(x,PRICE)){
            Object id=field(x,"productId");
            if(id instanceof Integer&&((Integer)id)>0&&rupees(x,"price"))ids.add((Integer)id);
            return ids;
        }
        if(!container(x))return ids;
        List<?> children=items(x);if(children.isEmpty()||children.size()>16)return ids;
        for(Object child:children){
            Object d=unwrap(child);
            if(!is(d,BOX)&&!is(d,PRICE)&&!is(d,DATA+"VariantPillData"))return Collections.emptySet();
            Object id=field(d,"productId");
            if(!(id instanceof Integer)||((Integer)id)<=0||
                !(rupees(d,"price")||rupees(d,"bottomTitle")||rupees(d,"bottomSubtitle")||rupees(d,"subtitle")||rupees(d,"title")))return Collections.emptySet();
            ids.add((Integer)id);
        }
        return ids;
    }
    private static Set<Integer> firstPrice(Object x,Category category,int depth,int[] limit){
        if(x==null||depth>5||--limit[0]<0)return Collections.emptySet();
        x=unwrap(x);
        Set<Integer> ids=priceGroup(x);if(!ids.isEmpty())return ids;
        if(container(x)){
            for(Object child:items(x)){
                ids=firstPrice(child,category,depth+1,limit);if(!ids.isEmpty())return ids;
            }
        }else category(x,category,depth,limit);
        return Collections.emptySet();
    }
    // Only primary native Product metadata, not a related-product rail.
    static Object primaryProduct(Object item){
        Object x=unwrap(item);
        if(!is(x,"com.blinkit.quickdelivery.ui.widgets.pdp.BType141Data"))return null;
        Object p=field(x,"product");
        return is(p,"com.blinkit.commons.ui.models.product.Product")?p:null;
    }
    static boolean primaryFood(Object item){
        Object p=primaryProduct(item);if(p==null)return false;
        Object leaf=field(p,"leafCategory");
        if(foodType(textField(leaf,"name")))return true;
        for(String key:new String[]{"level0Categories","level1Categories","level0Category","level1Category","categories","subcategories"}){
            Object group=field(p,key);if(group instanceof List)for(Object c:(List<?>)group)if(foodType(HealthScorePolicy.clean(String.valueOf(HealthDetailsReader.get(c,"name")))))return true;
        }
        return false;
    }
    static boolean foodTitle(String title){
        String s=HealthScorePolicy.clean(title).replaceAll("\\s+"," ");
        if(s.length()<5||s.length()>180||s.matches(".*\\b(?:pet|dog|cat|shampoo|soap|face wash|cream for|lotion|perfume|cleaner|detergent|candle|toy|flavoured condom|toothpaste|lip balm|body wash|hair oil)\\b.*"))return false;
        return s.matches(".*\\b(?:date bites|dates|dried fruit|trail mix|dry fruits|protein bar|energy bar|bhujia|namkeen|makhana|makha shaka|ragi chips|banana chips|potato chips|biscuits?|cookies?|cakes?|brownies?|muffins?|crackers?|bread|rolled oats|muesli|granola|peanut butter|atta|basmati rice|toor dal|moong dal|corn flakes|paneer|yogurt|yoghurt|curd|chocolate|noodles|pasta|ice cream|fruit juice|edible oil|rice bran oil)\\b.*");
    }
    static final class PageInfo{
        final boolean food;final Set<Integer> priceIds;final HealthScorePolicy.Result result;final String detailsStatus;final Object detailsParams;
        PageInfo(boolean food,Set<Integer> ids,HealthScorePolicy.Result result,String status,Object params){
            this.food=food;this.priceIds=Collections.unmodifiableSet(new LinkedHashSet<>(ids));this.result=result;this.detailsStatus=status;this.detailsParams=params;
        }
    }
    /** Primary header only: do not infer food from package weight, price, title,
     * ingredients alone, recommended products, or a generic vegetarian icon. */
    static PageInfo inspect(Object page){
        if(!is(page,PAGE)||!Boolean.TRUE.equals(field(page,"isSuccess")))return null;
        Object response=field(page,"response");
        if(!is(response,RESPONSE))return null;
        return inspectResponse(response);
    }
    static PageInfo inspectResponse(Object response){
        if(!is(response,RESPONSE))return null;
        Object data=field(response,"snippets");if(!(data instanceof List))return null;
        List<?> rows=(List<?>)data;
        Category category=new Category();int[] limit={240};
        Set<Integer> ids=Collections.emptySet();int count=0;
        for(Object item:rows){
            if(++count>12||limit[0]<0)break;
            if(primaryFood(item))category.food=true;
            ids=firstPrice(item,category,0,limit);
            if(!ids.isEmpty())break;
        }
        boolean food=category.food&&!category.unknown&&limit[0]>=0;
        // Food eligibility remains a separate UI gate. A converted header may
        // prove food visually even when this model cannot classify its type.
        // The label reader still rejects incomplete or multiple nutrition sections.
        // Only use a section within the initial PDP detail portion, not a later
        // recommendation or product grid. If label scope is ambiguous, no score.
        List<Object> scoped=new ArrayList<>();
        for(Object item:rows){
            if(scoped.size()>=24)break;
            Object d=unwrap(item);
            Object type=field(item,"type");
            String t=type instanceof String?((String)type).toLowerCase(Locale.ROOT):"";
            if(t.contains("recommend")||t.contains("similar")||t.contains("cross_sell")||t.contains("product_card")||t.contains("product_rail"))break;
            // BType141Data is a primary product model, not a recommendation boundary.
            scoped.add(item);
        }
        Scan s=new Scan();s.visit(scoped,0);
        HealthScorePolicy.Result result=s.overflow||s.result==null?HealthScorePolicy.unavailable():s.result;
        HealthDetailsReader.Outcome details=HealthDetailsReader.fromPage(response,scoped);
        if(food){
            for(Object item:scoped){Object product=primaryProduct(item);if(product!=null){
                HealthScorePolicy.Result attr=HealthDetailsReader.fromProductAttributes(product);
                if(attr!=null){if(!result.rated())result=attr;else for(String line:attr.reasons)if(line.startsWith("Ingredients: "))result=HealthDetailsReader.withIngredients(result,line);}
                break;
            }}
        }
        if(details.result!=null&&(details.result.rated()||!result.rated()))result=details.result;
        return HealthRawCapture.merge(response,new PageInfo(!category.unknown&&(food||details.nutritionRoute||details.result!=null&&details.result.rated()),ids,result,details.status,details.params));
    }
    static HealthScorePolicy.Result read(Object page){
        if(!is(page,PAGE)||!Boolean.TRUE.equals(field(page,"isSuccess")))return null;
        Object response=field(page,"response");
        if(!is(response,RESPONSE))return null;
        Scan s=new Scan();s.visit(field(response,"snippets"),0);
        return s.overflow&&s.found>0?HealthScorePolicy.unavailable():s.result;
    }
}
