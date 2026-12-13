package dev.vtsal.blinkit.extension;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** Capture only a nutrition outcome from the exact PDP JSON transformer.
 * No raw JSON, identifiers, credentials, or account data are retained.
 * Correlate by response object identity, never by title or price. */
final class HealthRawCapture {
    private static final ThreadLocal<HealthDetailsReader.Outcome> PENDING=new ThreadLocal<>();
    private static final ArrayList<Entry> PAGES=new ArrayList<>();
    private static volatile String status="Raw hook not reached";
    private static final class Entry {
        final WeakReference<Object> page;
        final HealthDetailsReader.Outcome outcome;
        Entry(Object p,HealthDetailsReader.Outcome o){page=new WeakReference<>(p);outcome=o;}
    }
    static String status(){return status;}
    static void capture(Object json){
        PENDING.remove();
        try{
            HealthDetailsReader.Outcome out=HealthDetailsReader.fromRawPage(json);
            PENDING.set(out);status=out.status;
        }catch(RuntimeException|LinkageError e){status="Raw nutrition decode failed";}
    }
    static void bind(Object page){
        HealthDetailsReader.Outcome out=PENDING.get();PENDING.remove();
        if(page!=null&&out!=null)bindPage(page,out);
    }
    static void carry(Object from,Object to){
        HealthDetailsReader.Outcome out=get(from);
        if(to!=null&&out!=null)bindPage(to,out);
    }
    private static void bindPage(Object page,HealthDetailsReader.Outcome out){
        put(page,out);
        Object response=HealthDetailsReader.get(page,"response");
        if(response!=null)put(response,out);
    }
    private static synchronized void put(Object page,HealthDetailsReader.Outcome out){
        for(int i=PAGES.size()-1;i>=0;i--){
            Object old=PAGES.get(i).page.get();
            if(old==null||old==page)PAGES.remove(i);
        }
        if(PAGES.size()>=12)PAGES.remove(0);
        PAGES.add(new Entry(page,out));
    }
    private static synchronized HealthDetailsReader.Outcome get(Object page){
        for(int i=PAGES.size()-1;i>=0;i--){
            Object old=PAGES.get(i).page.get();
            if(old==null)PAGES.remove(i);
            else if(old==page)return PAGES.get(i).outcome;
        }
        return null;
    }
    static HealthScoreReader.PageInfo merge(Object page,HealthScoreReader.PageInfo typed){
        HealthDetailsReader.Outcome raw=get(page);
        if(raw==null||typed==null)return typed;
        // Do not replace complete typed data with an incomplete raw result.
        HealthScorePolicy.Result result=typed.result;
        if(raw.result!=null&&raw.result.rated()){
            if(result!=null&&result.rated()&&!HealthDetailsReader.sameNutrition(result,raw.result))
                return new HealthScoreReader.PageInfo(typed.food,typed.priceIds,HealthScorePolicy.unavailable(),"Conflicting raw/native labels",null);
            result=raw.result;
        }else if(raw.result!=null&&!result.rated())result=raw.result;
        return new HealthScoreReader.PageInfo(typed.food||raw.nutritionRoute||raw.result!=null&&raw.result.rated(),typed.priceIds,result,
            raw.status+" / "+typed.detailsStatus,typed.detailsParams!=null?typed.detailsParams:raw.params);
    }
}
