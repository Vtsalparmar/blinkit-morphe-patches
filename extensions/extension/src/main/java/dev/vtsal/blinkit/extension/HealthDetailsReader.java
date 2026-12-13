package dev.vtsal.blinkit.extension;

import java.lang.reflect.Field;
import java.util.*;
import java.util.regex.*;

/** Read the native View details action, not marketing copy or unrelated recommendations.
 * Accept only the explicit Nutrition Info section and the 100 g table. Never
 * execute a native action, request an endpoint, or traverse tracking/account fields. */
final class HealthDetailsReader {
    private static final String ACTION="com.zomato.ui.atomiclib.data.action.ActionItemData";
    private static final String BOTTOM="com.blinkit.commonwidgetized.ui.models.actions.bottomsheet.";
    private static final String WRAPPER="com.blinkit.commonwidgetized.core.models.page.response.base.CwPageResponseWrapper";
    private static final String PAGE="com.blinkit.commonwidgetized.ui.models.page.response.CwPageResponse";
    private static final String RESPONSE="com.blinkit.commonwidgetized.ui.models.response.CwResponse";
    private static final String TOGGLE="com.blinkit.commons.ui.ui.snippets.bTextToggleSnippet.BTextToggleSnippetData";
    private static final Map<Class<?>,Map<String,Field>> FIELD_CACHE=new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<String> OPEN=new HashSet<>(Arrays.asList("open_bottom_sheet","open_bottom_sheet_v2","open_cw_dialog","open_cw_dialog_v2"));
    private static final String[] CONTENT={"inlinePanes","pageLevelComponents","attributeCollection","attributesData","bottomContainerItems","expandedContainerItems","verticalTitles","horizontalItems","rightSubTitle1Data","rightSubTitle2Data","curatedChildItems","childItems","rows","rowData","itemsData","verticalTitlesData","subtitleItemsData","expandableSubtitles","bottomContainerData","middleContainerData","rightButton2Data","topRightButtonData","zTitleData","zSubtitleData","subtitleData2","expandedContainerData","expandableData","baseNutritionalData","headerTitle","rightTitleData","subtitle4Data","subtitle5Data","subtitle6Data","leftContainerData","rightContainerData","topContainer","bottomContainer","textData","item","items","snippets","data","expandedData","expandedContent","expandedContainerData","expandedStateContainer","curatedExpandedSnippets","itemsList","verticalSubtitles","verticalTitlesList","expandedVerticalTitlesList","subtitlesList","headerData","topContainerData","accordion","content","header","children","leftTitle","rightTitle","leftTitleData","rightTitleData","titleData","subtitleData","subtitle1Data","subtitle2Data","subtitle3Data","title","subtitle","subtitle1","subtitle2","subtitle3","bottomTitle","bottomSubtitle","rightSubtitle","rightSubTitleData","leftSubtitle","rightText","text","rightButtonData","rightButton","buttonData","button","collapsedButtonData","expandedButtonData"};
    private static final String[] TEXT_FIELDS={"rightSubTitle1Data","rightSubTitle2Data","subtitleData2","zTitleData","zSubtitleData","headerTitle","subtitle4Data","subtitle5Data","subtitle6Data","title","titleData","leftTitle","leftTitleData","subtitle","subtitleData","subtitle1","subtitle1Data","subtitle2","subtitle2Data","subtitle3","subtitle3Data","rightTitle","rightTitleData","rightText","rightSubtitle","rightSubTitleData","leftSubtitle","bottomTitle","bottomSubtitle","text"};
    /** Native response wrappers hold an obfuscated Gson JsonElement. APK
     * repository helper calls serialization.gson.j.a().c(element, Type).
     * Decode only an already-received details object; no requests/actions. */
    // Stock CwResponseDataHolder.b calls Base64.decode -> GZIPInputStream ->
    // UTF-8 -> Gson. Keep both compressed and inflated sizes bounded.
    static String inflate(String input){
        if(input==null||input.length()>700000)return null;
        try{
            byte[] packed=java.util.Base64.getMimeDecoder().decode(input);
            if(packed.length>512000)return null;
            try(java.util.zip.GZIPInputStream stream=new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(packed));
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=stream.read(buf))!=-1){if(out.size()+n>2000000)return null;out.write(buf,0,n);}
                return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
            }
        }catch(java.io.IOException|RuntimeException e){return null;}
    }
    private static Object compressed(Object x){
        Object v=get(x,"encodedValue");
        if(v==null)return x;
        Object raw=v instanceof String?v:get(v,"value");
        if(!(raw instanceof String))return x;
        String json=inflate((String)raw);
        if(json==null)return null;
        try{
            Class<?> token=Class.forName("com.google.gson.reflect.a");
            Object mapType=token.getConstructor(java.lang.reflect.Type.class).newInstance(Map.class);
            Object gson=Class.forName("com.blinkit.base.utility.serialization.gson.j").getMethod("a").invoke(null);
            return gson.getClass().getMethod("f",String.class,token).invoke(gson,json,mapType);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    static Object materialize(Object x){
        if(x==null||x instanceof Map||x instanceof List||model(x))return x;
        if(x instanceof String){
            String s=((String)x).trim();
            if(s.length()>512000||!s.startsWith("{"))return x;
            try{
                Object gson=Class.forName("com.blinkit.base.utility.serialization.gson.j").getMethod("a").invoke(null);
                return gson.getClass().getMethod("g",String.class,java.lang.reflect.Type.class).invoke(gson,s,Map.class);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
        }
        try{
            Class<?> element=Class.forName("com.google.gson.n");
            if(!element.isInstance(x))return x;
            if(x.toString().length()>512000)return null;
            Object gson=Class.forName("com.blinkit.base.utility.serialization.gson.j").getMethod("a").invoke(null);
            return gson.getClass().getMethod("c",element,java.lang.reflect.Type.class).invoke(gson,x,Map.class);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }
    private static String snake(String n){return n.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);}
    static Object get(Object obj,String name){
        if(obj instanceof Map){
            Map<?,?> m=(Map<?,?>)obj;
            if(m.containsKey(name))return m.get(name);
            String snake=snake(name);if(m.containsKey(snake))return m.get(snake);
            // Actual @SerializedName values in 18.45.1, not Java field names.
            if(name.equals("actionType"))return m.get("type");
            if(name.equals("actionData"))return m.get("data");
            if(name.equals("type"))return m.get("widget_type");
            return null;
        }
        if(obj==null||!model(obj))return null;
        try{
            Map<String,Field> fields=FIELD_CACHE.get(obj.getClass());
            if(fields==null){
                Map<String,Field> found=new HashMap<>();
                for(Class<?> c=obj.getClass();c!=null&&modelClass(c);c=c.getSuperclass()){
                    for(Field f:c.getDeclaredFields())if(!java.lang.reflect.Modifier.isStatic(f.getModifiers())&&!found.containsKey(f.getName())){
                        try{f.setAccessible(true);found.put(f.getName(),f);}catch(RuntimeException ignored){}
                    }
                }
                fields=found;if(FIELD_CACHE.size()<256)FIELD_CACHE.put(obj.getClass(),fields);
            }
            Field f=fields.get(name);return f==null?null:f.get(obj);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    private static boolean model(Object x){
        if(x==null)return false;String n=x.getClass().getName();
        return n.startsWith("com.blinkit.")||n.startsWith("com.zomato.ui.");
    }
    private static String str(Object x){
        if(x instanceof CharSequence&&((CharSequence)x).length()<=4000)return HealthScorePolicy.clean(x.toString());
        Object t=get(x,"text");return t instanceof CharSequence&&((CharSequence)t).length()<=4000?HealthScorePolicy.clean(t.toString()):"";
    }
    private static Set<String> words(Object x){
        Set<String> w=new LinkedHashSet<>();
        for(String f:TEXT_FIELDS){String t=str(get(x,f));if(!t.isEmpty())w.add(t);}
        return w;
    }
    private static List<?> list(Object x){return x instanceof List?(List<?>)x:Collections.emptyList();}
    private static boolean heading(String t){return t.matches("nutrition info(?:rmation)?|nutritional information|nutrition facts|nutritional facts");}
    static boolean selectedHundred(Object toggle){
        if(!HealthScoreReader.is(toggle,TOGGLE))return false;
        boolean h=false;for(String w:words(toggle))if(heading(w))h=true;
        if(!h)return false;
        Object a=get(toggle,"firstOption"),b=get(toggle,"secondOption");
        boolean ah=hundred(optionText(a)),bh=hundred(optionText(b));
        if(ah==bh)return false;
        Object selected=ah?a:b,other=ah?b:a;
        return Boolean.TRUE.equals(get(selected,"isSelected"))&&!Boolean.TRUE.equals(get(other,"isSelected"))&&optionText(other).matches(".*(?:serve|serving|portion).*");
    }
    static HealthScorePolicy.Result visiblePairs(List<String[]> pairs){
        Values v=new Values();
        for(String[] p:pairs)if(p!=null&&p.length==2)v.put(HealthScorePolicy.clean(p[0]),HealthScorePolicy.clean(p[1]));
        return v.finish();
    }
    static boolean nutrientLabel(String s){return index(HealthScorePolicy.clean(s))>=0;}
    static boolean nutrientAmount(String s){return AMOUNT.matcher(HealthScorePolicy.clean(s)).matches();}
    private static boolean hundred(String t){return t.matches("(?:per\\s*)?100\\s*(?:g|gm|grams?)");}
    private static boolean boundary(Object x){
        for(String t:words(x))if(t.equals("similar products")||t.equals("you may also like")||t.equals("frequently bought together")||t.equals("recommended products"))return true;
        String type=str(get(x,"type"));return type.contains("recommend")||type.contains("similar")||type.contains("product_rail")||type.contains("cross_sell")||type.contains("product_card");
    }
    private static class Walker{
        int budget=900;boolean overflow;final Set<Object> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        boolean enter(Object x,int depth){
            if(x==null||x instanceof CharSequence||x instanceof Number||x instanceof Boolean||(!model(x)&&!(x instanceof Map)&&!(x instanceof List)))return false;
            if(!seen.add(x))return false;
            if(depth>15||--budget<0){overflow=true;return false;}
            if(x instanceof List&&((List<?>)x).size()>128){overflow=true;return false;}
            if(x instanceof Map&&((Map<?,?>)x).size()>128){overflow=true;return false;}
            return true;
        }
    }
    // Raw PDP JSON can contain additional container keys which the typed
    // snippet converter discards. Traverse only structural map/list children,
    // never tracking, account, cart, credentials, recommendations or action
    // payloads belonging to unrelated operations.
    private static boolean structural(String key){
        String k=snake(key);
        if(k.matches(".*(?:track|analytic|account|customer|user|token|auth|address|payment|cart|order|recommend|similar|cross_sell|product_rail|postback|header[s]?_|cookie|session).*"))return false;
        return !k.matches(".*(?:action|api_params|updater|selected_state|unselected_state|first_option|second_option).*");
    }
    private static List<Object> children(Object x){
        List<Object> out=new ArrayList<>();
        Set<Object> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for(String f:CONTENT){Object y=get(x,f);if(y!=null&&seen.add(y))out.add(y);}
        if(x instanceof Map)for(Map.Entry<?,?> entry:((Map<?,?>)x).entrySet()){
            if(!(entry.getKey() instanceof String)||!structural((String)entry.getKey()))continue;
            Object y=entry.getValue();if((y instanceof Map||y instanceof List)&&seen.add(y))out.add(y);
        }
        // On-device objects are not necessarily maps. Follow declared
        // display-model fields and native container lists, including inherited
        // data fields omitted by older name-only walkers.
        if(model(x)){
            for(Class<?> c=x.getClass();c!=null&&modelClass(c);c=c.getSuperclass()){
                for(Field f:c.getDeclaredFields()){
                    String name=f.getName(),type=f.getType().getName();
                    if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||!structural(name))continue;
                    if(!name.matches("(?i).*(?:container|items|children|snippet|title|subtitle|button|content|row|data|product|attribute|category|section|group|pane).*"))continue;
                    if(!modelClass(f.getType())&&!List.class.isAssignableFrom(f.getType())&&!Map.class.isAssignableFrom(f.getType()))continue;
                    try{f.setAccessible(true);Object y=f.get(x);if(y!=null&&seen.add(y))out.add(y);}
                    catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                }
            }
        }
        return out;
    }
    private static boolean modelClass(Class<?> c){
        String n=c.getName();return n.startsWith("com.blinkit.")||n.startsWith("com.zomato.ui.");
    }
    private static final class Details extends Walker{
        final Set<Object> payloads=Collections.newSetFromMap(new IdentityHashMap<>());
        boolean remote,nutritionRoute;Object params;boolean conflictingParams;
        int actionsSeen;
        final Set<Object> checked=Collections.newSetFromMap(new IdentityHashMap<>());
        void actions(Object x){
            if(x instanceof List){for(Object a:list(x))actions(a);return;}
            if(x==null||!HealthScoreReader.is(x,ACTION)&&!(x instanceof Map))return;
            if(!checked.add(x))return;
            String type=str(get(x,"actionType"));if(!OPEN.contains(type))return;
            actionsSeen++;
            Object raw=get(x,"actionData"),p=materialize(raw);if(p==null)return;
            Object config=get(p,"config");
            boolean nutrition="nutritional_info_bottom_sheet".equals(str(get(config,"pageType")));
            if(nutrition){
                nutritionRoute=true;
                Object typed=p;
                try{
                    Class<?> element=Class.forName("com.google.gson.n");
                    if(element.isInstance(raw)||raw instanceof Map){
                        Object gson=Class.forName("com.blinkit.base.utility.serialization.gson.j").getMethod("a").invoke(null);
                        Object json=element.isInstance(raw)?raw:gson.getClass().getMethod("o",Object.class).invoke(gson,raw);
                        typed=gson.getClass().getMethod("c",element,java.lang.reflect.Type.class).invoke(gson,json,Class.forName(BOTTOM+"OpenCwBottomSheetDataV2"));
                    }
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                Object candidate=get(typed,"apiParams");
                if(candidate!=null){
                    if(params!=null&&!params.equals(candidate))conflictingParams=true;
                    else params=candidate;
                }
            }
            if(!(p instanceof Map)&&!p.getClass().getName().startsWith(BOTTOM)&&
                !p.getClass().getName().startsWith("com.blinkit.commonwidgetized.ui.models.actions.dialog.OpenCwDialogData"))return;
            Object data=materialize(get(p,"data")),wrapper=materialize(get(p,"response"));
            if(data!=null)payloads.add(data);
            if(wrapper!=null){
                payloads.add(wrapper);
            }
            if(data==null&&wrapper==null&&get(p,"apiParams")!=null)remote=true;
        }
        boolean nutritionAction(Object a){
            if(a instanceof List){for(Object x:list(a))if(nutritionAction(x))return true;return false;}
            if(a==null||!OPEN.contains(str(get(a,"actionType"))))return false;
            Object p=materialize(get(a,"actionData"));
            return "nutritional_info_bottom_sheet".equals(str(get(get(p,"config"),"pageType")));
        }
        void find(Object x,int depth){
            if(!enter(x,depth)||boundary(x))return;
            if(x instanceof List){for(Object child:list(x))find(child,depth+1);return;}
            if(nutritionAction(x)){actions(x);return;}
            // An explicit action object is recognized even under a new wrapper key.
            if(OPEN.contains(str(get(x,"actionType"))))return;
            // The native nutrition page type is itself a positive identity.
            // Other bottom sheets still require the explicit View details label.
            for(String f:new String[]{"clickAction","actionItemData","secondaryClickActions","defaultClickAction","action","actions"}){
                Object a=get(x,f);
                if(nutritionAction(a))actions(a);
            }
            if(words(x).stream().anyMatch(w->w.replaceAll("\\s+"," ").equals("view details"))){
                for(String f:new String[]{"clickAction","actionItemData","secondaryClickActions","defaultClickAction","action","actions"})actions(get(x,f));
                // TextData itself can carry a clickAction; the parent still has the label.
                for(String f:TEXT_FIELDS){Object t=get(x,f);if("view details".equals(str(t))){actions(get(t,"clickAction"));actions(get(t,"secondaryClickActions"));}}
            }
            for(Object child:children(x))find(child,depth+1);
        }
    }
    static final class Outcome {
        final HealthScorePolicy.Result result;final String status;final boolean nutritionRoute;final Object params;
        Outcome(HealthScorePolicy.Result r,String s){this(r,s,false,null);}
        Outcome(HealthScorePolicy.Result r,String s,boolean n,Object p){result=r;status=s;nutritionRoute=n;params=p;}
    }
    static Outcome fromBoundDetails(Object x){
        Details d=new Details();
        if(x==null)return new Outcome(null,"Details view not bound");
        // The visible label is verified by the caller, before the primary price.
        for(String f:new String[]{"clickAction","actionItemData","secondaryClickActions","defaultClickAction","action","actions"})d.actions(get(x,f));
        d.find(x,0);
        return finish(d);
    }
    static Outcome fromPage(Object response,List<?> rows){
        Details d=new Details();int count=0;
        for(Object item:rows){if(++count>18||boundary(item))break;d.find(item,0);}
        Object panes=get(response,"inlinePanes");
        if(!d.overflow&&panes instanceof List){
            for(Object pane:list(panes)){
                if(d.nutritionAction(pane))d.actions(pane);
                else if(!boundary(pane))d.find(pane,0);
            }
        }
        return finish(d);
    }
    static Outcome fromPrimary(List<?> rows){
        Details d=new Details();int count=0;
        for(Object item:rows){if(++count>12||boundary(item))break;d.find(item,0);}
        return finish(d);
    }
    private static Outcome finish(Details d){
        if(d.overflow)return new Outcome(null,"Details scope exceeded ("+d.actionsSeen+" actions)");
        if(d.payloads.isEmpty())return new Outcome(null,d.remote?"Details require server response":"Details actions "+d.actionsSeen+"; no embedded table",d.nutritionRoute,d.conflictingParams?null:d.params);
        HealthScorePolicy.Result result=null;String ingredient=null;boolean ingredientConflict=false;
        for(Object x:d.payloads){
            String note=ingredients(x);
            if(note!=null){if(ingredient!=null&&!ingredient.equals(note))ingredientConflict=true;else ingredient=note;}
            HealthScorePolicy.Result r=fromResponse(x);
            if(r!=null&&r.rated()){
                if(result!=null&&!sameNutrition(result,r))return new Outcome(null,"Conflicting detail labels");
                result=r;
            }
        }
        if(!ingredientConflict&&ingredient!=null)result=withIngredients(result,ingredient);
        return new Outcome(result,result==null?"Details found; 100 g table not recognized":result.rated()?"Native details: 100 g table read":"Ingredients found; nutrition incomplete",d.nutritionRoute,d.conflictingParams?null:d.params);
    }
    private static final class IngredientRows extends Walker{
        String value;boolean conflict;
        void scan(Object x,int depth){
            if(!enter(x,depth)||boundary(x))return;
            if(x instanceof List){for(Object y:list(x))scan(y,depth+1);return;}
            Set<String> w=words(x);
            if(w.contains("ingredients")||w.contains("ingredients:")){
                ArrayList<String> candidates=new ArrayList<>();
                for(String t:w)if(!t.equals("ingredients")&&!t.equals("ingredients:")&&t.length()>=3)candidates.add(t);
                if(candidates.size()==1){
                    String s=candidates.get(0).split("(?i)allergen(?: statement| information)?\\s*:|may contain|allergy advice",2)[0].trim();
                    if(s.length()>0&&s.length()<=3000){
                        if(value!=null&&!value.equals(s))conflict=true;else value=s;
                    }
                }
            }
            for(Object child:children(x))scan(child,depth+1);
        }
    }
    /** Product.attributeCollection is a stock field in this APK. Read
     * explicitly named display attributes, not cart attributes or marketing.
     * Nutrition text is rated only when all values and 100 g basis are clear. */
    static HealthScorePolicy.Result fromProductAttributes(Object product){
        if(!HealthScoreReader.is(product,"com.blinkit.commons.ui.models.product.Product"))return null;
        return fromAttributeRows(get(product,"attributeCollection"));
    }
    static HealthScorePolicy.Result fromAttributeRows(Object collection){
        List<?> rows=list(collection);if(rows.isEmpty()||rows.size()>80)return null;
        String ingredient=null;HealthScorePolicy.Result score=null;
        for(Object row:rows){
            String label=str(get(row,"name"));if(label.isEmpty())label=str(get(row,"title"));
            Object raw=get(row,"value");if(raw==null)raw=get(row,"valueData");
            String val=raw instanceof String?(String)raw:str(raw);
            if(val.isEmpty()||val.length()>3000)continue;
            if(label.equals("ingredients")||label.equals("ingredients:")){
                Map<String,Object> pair=new HashMap<>();pair.put("title","Ingredients");pair.put("subtitle",val);
                String note=ingredients(Collections.singletonMap("snippets",Collections.singletonList(pair)));
                if(note!=null){if(ingredient!=null&&!ingredient.equals(note))return null;ingredient=note;}
            }else if(label.matches("nutrition(?:al)? (?:info(?:rmation)?|facts|values)(?:\\s*\\(?per 100 g\\)?)?")){
                String combined=label+"\n"+val;
                HealthScorePolicy.Result candidate=HealthScorePolicy.parse(Arrays.asList(Arrays.asList(combined.split("\\r?\\n"))));
                if(candidate!=null&&candidate.rated()){if(score!=null&&!sameNutrition(score,candidate))return null;score=candidate;}
            }
        }
        return withIngredients(score,ingredient);
    }
    static String ingredients(Object page){
        Object body=response(page);if(body==null)return null;
        IngredientRows s=new IngredientRows();s.scan(get(body,"snippets"),0);
        if(s.conflict||s.overflow||s.value==null)return null;
        // Keep the compact card compact: display the first two listed
        // ingredients, not an invented ingredient-quality score.
        String text=s.value.replaceAll("\\s+"," ").replaceAll("[;.]$","");
        int nesting=0,commas=0,end=text.length();
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);
            if(ch=='('||ch=='[')nesting++;
            else if(ch==')'||ch==']')nesting=Math.max(0,nesting-1);
            else if(ch==','&&nesting==0&&++commas==2){end=i;break;}
        }
        text=text.substring(0,end).trim();
        if(text.length()>110)text=text.substring(0,107).trim()+"…";
        else if(end<s.value.length()&&commas>=2)text+="…";
        return text.isEmpty()?null:"Ingredients: "+text;
    }
    static HealthScorePolicy.Result withIngredients(HealthScorePolicy.Result r,String note){
        if(note==null)return r;
        if(r==null)r=HealthScorePolicy.unavailable();
        for(String s:r.reasons)if(s.startsWith("Ingredients: "))return r;
        String[] reasons=Arrays.copyOf(r.reasons,r.reasons.length+1);reasons[reasons.length-1]=note;
        int[] levels=Arrays.copyOf(r.levels,r.levels.length+1);levels[levels.length-1]=-1;
        return new HealthScorePolicy.Result(r.score,r.label,reasons,levels);
    }
    static boolean sameNutrition(HealthScorePolicy.Result a,HealthScorePolicy.Result b){
        if(a==null||b==null||a.score!=b.score)return false;
        if(!a.rated())return true;
        return a.levels.length>=4&&b.levels.length>=4&&Arrays.equals(Arrays.copyOf(a.levels,4),Arrays.copyOf(b.levels,4));
    }
    static Outcome fromRawPage(Object raw){
        Object body=response(raw);
        if(body==null)return new Outcome(null,"Raw PDP response not recognized");
        List<?> rows=list(get(body,"snippets"));
        Outcome out=fromPrimary(rows);
        if(out.result!=null||out.nutritionRoute)return out;
        return new Outcome(null,"Raw PDP: "+rows.size()+" rows; "+out.status);
    }
    // Product name candidates from the first two native details header rows.
    // Never use recommendation content or a generic section label as identity.
    static Set<String> headerNames(Object x){
        Object r=response(x);Set<String> names=new LinkedHashSet<>();
        if(r==null)return names;
        List<?> rows=list(get(r,"snippets"));
        Walker guard=new Walker();
        for(int i=0;i<Math.min(2,rows.size());i++)headerNames(rows.get(i),names,guard,0);
        if(guard.overflow||names.size()>16)return Collections.emptySet();
        return names;
    }
    private static void headerNames(Object x,Set<String> names,Walker guard,int depth){
        if(depth>6||!guard.enter(x,depth)||boundary(x))return;
        if(x instanceof List){for(Object y:list(x))headerNames(y,names,guard,depth+1);return;}
        for(String f:new String[]{"title","titleData","leftTitle","leftTitleData","text"}){
            String s=str(get(x,f));
            if(s.length()>=10&&s.length()<=180&&s.matches(".*\\p{L}.*")&&!heading(s)&&
                !s.matches(".*(?:all details|key information|key features|ingredients|description|nutrition|view details|per 100|serving|similar products).*")&&
                !s.startsWith("₹"))names.add(s);
        }
        for(String f:new String[]{"data","items","headerData","topContainerData","header"})headerNames(get(x,f),names,guard,depth+1);
    }
    // The exact native handler already holds the fully typed bottom-sheet
    // model. Reading it does not launch UI or execute any action.
    static Outcome fromTypedSheet(Object sheet){
        if(!HealthScoreReader.is(sheet,BOTTOM+"OpenCwBottomSheetDataV2"))return new Outcome(null,"Native sheet type unsupported");
        boolean nutrition="nutritional_info_bottom_sheet".equals(str(get(get(sheet,"config"),"pageType")));
        if(!nutrition)return new Outcome(null,"Other native sheet");
        Object data=get(sheet,"data"),wrapper=get(sheet,"response");
        HealthScorePolicy.Result a=fromResponse(data),b=fromResponse(wrapper);
        if(a!=null&&b!=null&&!sameNutrition(a,b))return new Outcome(null,"Native sheet conflict",true,null);
        HealthScorePolicy.Result r=a!=null?a:b;
        String note=ingredients(data);if(note==null)note=ingredients(wrapper);
        r=withIngredients(r,note);
        return new Outcome(r,r!=null&&r.rated()?"Native typed sheet read":"Native typed sheet; table unavailable",true,get(sheet,"apiParams"));
    }
    private static Object response(Object x){
        for(int i=0;i<6&&x!=null;i++){
            x=compressed(materialize(x));if(x==null)return null;
            if(get(x,"snippets") instanceof List)return x;
            if(Boolean.FALSE.equals(get(x,"isSuccess")))return null;
            Object next=materialize(get(x,"response"));if(next==null)next=materialize(get(x,"data"));
            if(next==x)return null;x=next;
        }
        return null;
    }
    private static final class Table extends Walker{
        final ArrayList<Object> toggles=new ArrayList<>();
        final Set<String> headings=new LinkedHashSet<>();
        void find(Object x,int depth){
            if(!enter(x,depth)||boundary(x))return;
            if(x instanceof List){for(Object y:list(x))find(y,depth+1);return;}
            Set<String> ws=words(x);
            boolean h=false;for(String w:ws)if(heading(w)){headings.add(w);h=true;}
            if(h&&(HealthScoreReader.is(x,TOGGLE)||x instanceof Map)&&get(x,"firstOption")!=null&&get(x,"secondOption")!=null)toggles.add(x);
            for(Object child:children(x))find(child,depth+1);
        }
    }
    private static String optionText(Object opt){
        String a=str(get(get(opt,"selectedState"),"text")),b=str(get(get(opt,"unselectedState"),"text"));
        if(!a.isEmpty()&&!b.isEmpty()&&!a.equals(b))return "";
        return a.isEmpty()?b:a;
    }
    private static final Pattern AMOUNT=Pattern.compile("^(\\d{1,4}(?:\\.\\d{1,5})?)\\s*(mg|g|gm|grams?)$");
    private static final Pattern PAIR=Pattern.compile("^(total fat|fat|saturated fat|saturates|total sugars?|sugars|salt|sodium)\\s*[:=–-]?\\s*(\\d{1,4}(?:\\.\\d{1,5})?\\s*(?:mg|g|gm|grams?))$");
    private static int index(String s){
        if(s.equals("total fat")||s.equals("fat"))return 0;
        if(s.equals("saturated fat")||s.equals("saturates"))return 1;
        if(s.equals("total sugar")||s.equals("total sugars")||s.equals("sugars"))return 2;
        if(s.equals("salt")||s.equals("sodium"))return 3;return -1;
    }
    private static final class Values extends Walker{
        final Double[] v=new Double[4];boolean invalid;
        void put(String label,String value){
            int i=index(label);Matcher m=AMOUNT.matcher(value);
            if(i<0||!m.matches())return;
            double q=Double.parseDouble(m.group(1));if(m.group(2).equals("mg"))q/=1000;
            if(label.equals("sodium"))q*=2.5;
            if(!Double.isFinite(q)||q>100||v[i]!=null&&Math.abs(v[i]-q)>1e-5){invalid=true;return;}
            v[i]=q;
        }
        void visit(Object x,int depth){
            if(!enter(x,depth)||boundary(x))return;
            if(x instanceof List){for(Object y:list(x)){if(sectionEnd(y,0))break;visit(y,depth+1);}return;}
            Set<String> ws=words(x);Set<String> labels=new LinkedHashSet<>(),amounts=new LinkedHashSet<>();
            for(String w:ws){
                Matcher m=PAIR.matcher(w);if(m.matches())put(m.group(1),m.group(2));
                if(index(w.replaceFirst(":$",""))>=0)labels.add(w.replaceFirst(":$",""));
                if(AMOUNT.matcher(w).matches())amounts.add(w);
            }
            if(labels.size()==1&&amounts.size()==1)put(labels.iterator().next(),amounts.iterator().next());
            else if(!labels.isEmpty()&&!amounts.isEmpty())invalid=true;
            // A row may use two TextData children for label and numeric value.
            // Do not pair across multiple independent rows.
            for(Object child:children(x))visit(child,depth+1);
        }
        HealthScorePolicy.Result finish(){
            if(invalid||overflow)return null;
            for(Double x:v)if(x==null)return null;
            HealthScorePolicy.Result r=HealthScorePolicy.evaluate(v[0],v[1],v[2],v[3]);return r.rated()?r:null;
        }
    }
    private static boolean contains(Object x,Object target,int depth,int[] budget,Set<Object> seen){
        if(x==target)return true;if(x==null||depth>15||--budget[0]<0||!seen.add(x))return false;
        if(x instanceof List){for(Object y:list(x))if(contains(y,target,depth+1,budget,seen))return true;}
        else if(model(x)||x instanceof Map)for(Object child:children(x))if(contains(child,target,depth+1,budget,seen))return true;
        return false;
    }
    private static boolean contains(Object x,Object target){return contains(x,target,0,new int[]{1200},Collections.newSetFromMap(new IdentityHashMap<>()));}
    private static Object scope(Object x,Object toggle,int depth){
        if(depth>12)return x;
        if(x instanceof List){
            List<?> rows=list(x);
            for(int i=0;i<rows.size();i++)if(contains(rows.get(i),toggle)){
                Object item=rows.get(i);
                if(item!=toggle){Object inner=scope(item,toggle,depth+1);Values test=new Values();test.visit(inner,0);if(test.finish()!=null)return inner;}
                // A flat section starts at the toggle, ends at next known details header.
                ArrayList<Object> out=new ArrayList<>();
                for(int z=i;z<rows.size();z++){
                    Object next=rows.get(z);
                    if(z>i&&sectionEnd(next,0))break;
                    out.add(next);
                }
                return out;
            }
        }else if(model(x)||x instanceof Map){
            for(Object y:children(x)){if(y!=null&&contains(y,toggle)){Object inner=scope(y,toggle,depth+1);Values test=new Values();test.visit(inner,0);if(test.finish()!=null)return inner;}}
        }
        return x;
    }
    private static boolean sectionEnd(Object x,int depth){
        if(x==null||depth>4)return false;
        for(String t:words(x))if(t.equals("key information")||t.equals("info")||t.equals("ingredients")||t.equals("description")||t.equals("key features")||t.equals("disclaimer"))return true;
        if(x instanceof List){for(Object y:list(x))if(sectionEnd(y,depth+1))return true;}
        else if(model(x)||x instanceof Map)for(String f:new String[]{"data","headerData","titleData","title","items","topContainerData"})if(sectionEnd(get(x,f),depth+1))return true;
        return false;
    }
    private static void updateIds(Object state,Set<String> ids){
        for(Object a:list(get(state,"actions"))){
            Object d=materialize(get(a,"actionData"));
            for(Object id:list(get(d,"snippetListUpdaterIds")))if(id instanceof String&&((String)id).length()<=128)ids.add((String)id);
        }
    }
    private static void updateValues(Object x,Values v,int depth,Set<Object> seen){
        if(x==null||depth>8||!seen.add(x))return;
        if(x instanceof List){for(Object y:list(x))updateValues(y,v,depth+1,seen);return;}
        for(String f:new String[]{"payload","updaterData","data","snippet","snippets","items","rvItemData"}){Object y=get(x,f);if(y!=null){v.visit(y,0);updateValues(y,v,depth+1,seen);}}
    }
    private static HealthScorePolicy.Result explicitTable(Object rows){
        // Non-toggle labels only: a single explicitly per-100-g heading,
        // never infer units from a package weight or marketing claim.
        ExplicitTable t=new ExplicitTable();t.scan(rows,0);
        return !t.overflow&&t.count==1?t.result:null;
    }
    private static final class ExplicitTable extends Walker{
        int count;HealthScorePolicy.Result result;
        void scan(Object x,int depth){
            if(!enter(x,depth)||boundary(x))return;
            if(x instanceof List){
                List<?> l=list(x);
                for(int i=0;i<l.size();i++){
                    Object y=l.get(i);Set<String> w=words(y);
                    boolean basis=false,heading=false;
                    for(String s:w){if(s.matches("(?:nutrition info(?:rmation)?|nutrition facts|nutritional information|nutritional facts)\\s*[:(–-]?\\s*(?:per\\s*)?100\\s*g\\)?")){heading=true;basis=true;}else if(HealthDetailsReader.heading(s))heading=true;else if(hundred(s))basis=true;}
                    if(heading&&basis){
                        count++;ArrayList<Object> section=new ArrayList<>();
                        for(int n=i;n<l.size();n++){Object z=l.get(n);if(n>i&&sectionEnd(z,0))break;section.add(z);}
                        Values v=new Values();v.visit(section,0);result=v.finish();
                    }
                    scan(y,depth+1);
                }
                return;
            }
            for(Object child:children(x))scan(child,depth+1);
        }
    }
    static HealthScorePolicy.Result fromResponse(Object x){
        Object r=response(x);if(r==null)return null;
        Object rows=get(r,"snippets");
        Table t=new Table();t.find(rows,0);
        if(t.overflow)return null;
        if(t.toggles.isEmpty())return explicitTable(rows);
        if(t.toggles.size()!=1)return null;
        Object toggle=t.toggles.get(0),a=get(toggle,"firstOption"),b=get(toggle,"secondOption");
        boolean ah=hundred(optionText(a)),bh=hundred(optionText(b));
        if(ah==bh)return null;
        Object per100=ah?a:b,other=ah?b:a;
        if(!optionText(other).matches(".*(?:serve|serving|portion).*"))return null;
        boolean selected=Boolean.TRUE.equals(get(per100,"isSelected"))&&!Boolean.TRUE.equals(get(other,"isSelected"));
        if(selected){
            Values v=new Values();v.visit(scope(rows,toggle,0),0);return v.finish();
        }
        // Only follow the updater IDs referenced by the actual 100 g option.
        // Never read arbitrary updater tables (they may hold other variants).
        if(!Boolean.TRUE.equals(get(other,"isSelected"))||Boolean.TRUE.equals(get(per100,"isSelected")))return null;
        Set<String> ids=new LinkedHashSet<>();updateIds(get(per100,"selectedState"),ids);updateIds(get(per100,"unselectedState"),ids);
        Object updater=materialize(get(r,"snippetListUpdaterData"));
        if(!(updater instanceof Map)||ids.isEmpty()||ids.size()>8)return null;
        Values v=new Values();
        for(String id:ids){Object data=materialize(((Map<?,?>)updater).get(id));if(data==null)return null;updateValues(data,v,0,Collections.newSetFromMap(new IdentityHashMap<>()));}
        return v.finish();
    }
}
