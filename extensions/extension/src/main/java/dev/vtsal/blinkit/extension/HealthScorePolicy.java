package dev.vtsal.blinkit.extension;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A custom four-nutrient label score, not Nutri-Score or a clinical recommendation.
 * Thresholds: UK front-of-pack guidance, foods per 100 g. Equal ordinal weights
 * summarize low / medium / high fat, saturates, total sugars and salt.
 * No estimation of absent values, portion conversions or ingredient safety. */
public final class HealthScorePolicy {
    private HealthScorePolicy(){}
    private static final String[] NAMES={"total fat","saturated fat","total sugars","salt"};
    private static final double[] LOW={3,1.5,5,.3}, HIGH={17.5,5,22.5,1.5};
    private static final Pattern HEADING=Pattern.compile("^(?:nutrition facts|nutrition information|nutritional information|nutritional facts|nutritional value|nutrition values|nutritional values)(?:\\s*[:–-]?\\s*\\(?\\s*(?:per|for)\\s*100\\s*(?:g|gm|grams?)\\s*\\)?)?\\s*:?$");
    private static final Pattern BASIS=Pattern.compile("^(?:(?:amount|value|values|quantity)\\s+)?(?:per|for)\\s*100\\s*(?:g|gm|grams?)\\s*:?$");
    private static final Pattern VALUE=Pattern.compile("^(total fat|fat|saturated fat|saturates|total sugars?|sugars|salt|sodium)\\s*[:=–-]?\\s*(\\d{1,4}(?:\\.\\d{1,5})?)\\s*(mg|g|gm|grams?)\\s*$");
    private static final Pattern LABEL=Pattern.compile("^(total fat|fat|saturated fat|saturates|total sugars?|sugars|salt|sodium)\\s*:?$");
    private static final Pattern AMOUNT=Pattern.compile("^\\d{1,4}(?:\\.\\d{1,5})?\\s*(?:mg|g|gm|grams?)$");
    private static final Pattern OTHER_NUTRIENT=Pattern.compile("^(?:energy|calories|protein|carbohydrates?|total carbohydrates?|dietary fi[bre]+|fi[bre]+|added sugars?|trans fat|cholesterol|monounsaturated fat|polyunsaturated fat|potassium|calcium|iron|vitamin [a-z0-9]+)(?:\\s*[:=–-]?\\s*\\d+(?:\\.\\d+)?\\s*(?:g|gm|grams?|mg|mcg|µg|kcal|kj|iu|%))?\\s*$");
    public static final class Result {
        public final int score;
        public final String label;
        public final String[] reasons;
        public final int[] levels;
        public Result(int score,String label,String[] reasons,int[] levels){
            this.score=score;this.label=label;this.reasons=reasons.clone();this.levels=levels.clone();
        }
        public boolean rated(){return score>=0;}
        public String signature(){return score+":"+label+":"+Arrays.toString(reasons);}
    }
    public static Result unavailable(){return new Result(-1,"Not enough data",new String[]{"Complete values per 100 g needed"},new int[]{1});}
    static String clean(String raw){
        if(raw==null||raw.length()>4000)return "";
        return raw.replace('\u00a0',' ').replace('\u202f',' ').replace("**","").replace("__","").trim().replaceFirst("^(?:[•*–-]\\s+|#{1,6}\\s+)","").replaceAll("[ \\t]+"," ").toLowerCase(Locale.ROOT);
    }
    private static boolean heading(String s){return HEADING.matcher(s).matches();}
    private static boolean basis(String s){return BASIS.matcher(s.replace("(","").replace(")","")).matches();}
    private static boolean headingBasis(String s){return heading(s)&&s.matches(".*(?:per|for)\\s*100\\s*(?:g|gm|grams?)\\s*\\)?\\s*:?$");}
    private static int index(String key){if(key.equals("sodium")||key.equals("salt"))return 3;if(key.equals("saturates")||key.equals("saturated fat"))return 1;if(key.contains("sugar"))return 2;return 0;}
    private static final class Section{
        boolean based,invalid;
        Double[] amounts=new Double[4];
        boolean add(String line){
            Matcher m=VALUE.matcher(line);
            if(!m.matches())return false;
            if(!based){invalid=true;return true;}
            double v=Double.parseDouble(m.group(2));
            if(m.group(3).equals("mg"))v/=1000;
            if(m.group(1).equals("sodium"))v*=2.5;
            int i=index(m.group(1));
            if(!Double.isFinite(v)||v<0||v>100){invalid=true;return true;}
            if(amounts[i]!=null&&Math.abs(amounts[i]-v)>1e-6){invalid=true;return true;}
            amounts[i]=v;return true;
        }
        Result finish(){
            if(!based||invalid)return unavailable();
            for(Double v:amounts)if(v==null)return unavailable();
            return evaluate(amounts[0],amounts[1],amounts[2],amounts[3]);
        }
    }
    /** Each list is one native text row. Empty lists represent a boundary.
     * An exact nutrition heading and explicit per-100-g basis must precede
     * all values. Multiple sections are rejected, even if one is complete.
     * Never combine two independent containers or infer values from claims. */
    public static Result parse(List<List<String>> rows){
        if(rows==null||rows.size()>128)return null;
        Section section=null;Result completed=null;int count=0;
        for(List<String> row:rows){
            if(row==null||row.isEmpty()){
                if(section!=null){completed=section.finish();section=null;}
                continue;
            }
            List<String> lines=new ArrayList<>();
            for(String value:row){
                if(value==null||value.length()>4000)continue;
                for(String piece:value.split("\\r?\\n|(?i:<br\\s*/?>)")){
                    String s=clean(piece);if(!s.isEmpty())lines.add(s);
                    if(lines.size()>48)return unavailable();
                }
            }
            for(int i=0;i<lines.size();i++){
                String line=lines.get(i);
                if(heading(line)){
                    if(++count>1)return unavailable();
                    section=new Section();section.based=headingBasis(line);continue;
                }
                if(section==null)continue;
                if(basis(line)){if(section.based&&Arrays.stream(section.amounts).anyMatch(Objects::nonNull))section.invalid=true;section.based=true;continue;}
                if(line.matches(".*(?:per\\s*(?:serving|portion|100\\s*ml)|serving size|as prepared|as consumed|%\\s*(?:rda|dv)).*")){
                    // Reject mixed bases/columns, not just the offending nutrient.
                    section.invalid=true;continue;
                }
                if(LABEL.matcher(line).matches()&&i+1<lines.size()&&AMOUNT.matcher(lines.get(i+1)).matches()){
                    section.add(line.replaceAll(":$","")+" "+lines.get(++i));continue;
                }
                if(section.add(line))continue;
                // A second numeric cell (e.g. a serving column) cannot be
                // silently treated as the end of an otherwise complete label.
                if(AMOUNT.matcher(line).matches()||LABEL.matcher(line).matches()){
                    section.invalid=true;continue;
                }
                if(OTHER_NUTRIENT.matcher(line.replaceAll("([:=]\\s*)<\\s*(?=\\d)","$1")).matches()){
                    if(i+1<lines.size()&&AMOUNT.matcher(lines.get(i+1)).matches())i++;
                    continue;
                }
                // Unrecognized text is a boundary, never scan later recommendations.
                completed=section.finish();section=null;
            }
        }
        if(section!=null)completed=section.finish();
        return count==0?null:completed==null?unavailable():completed;
    }
    public static Result evaluate(double fat,double saturated,double sugar,double salt){
        double[] v={fat,saturated,sugar,salt};
        for(double x:v)if(!Double.isFinite(x)||x<0||x>100)return unavailable();
        if(saturated>fat+.001||fat+sugar+salt>100.2)return unavailable();
        int sum=0,high=0;int[] levels=new int[4];String[] reasons=new String[4];
        for(int i=0;i<4;i++){
            int l=v[i]<=LOW[i]?0:v[i]<=HIGH[i]?1:2;
            levels[i]=l;sum+=2-l;if(l==2)high++;
            reasons[i]=(l==0?"Low ":l==1?"Moderate ":"High ")+NAMES[i];
        }
        int score=(int)Math.round(sum*100d/8d);
        String label=high==0&&score>=88?"Better":score>=50?"Mixed":"Limit";
        return new Result(score,label,reasons,levels);
    }
}
