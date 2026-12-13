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
        return v instanceof String?(String)v:null;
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
                if(is(data,DATA+"VerticalRvContainerData")||is(data,DATA+"GridContainerData")){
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
    static HealthScorePolicy.Result read(Object page){
        if(!is(page,PAGE)||!Boolean.TRUE.equals(field(page,"isSuccess")))return null;
        Object response=field(page,"response");
        if(!is(response,RESPONSE))return null;
        Scan s=new Scan();s.visit(field(response,"snippets"),0);
        return s.overflow&&s.found>0?HealthScorePolicy.unavailable():s.result;
    }
}
