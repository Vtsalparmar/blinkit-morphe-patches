package dev.vtsal.zepto;
import java.util.*;
import java.util.regex.*;
import java.text.*;
final class History {
 static final Pattern date=Pattern.compile("(?i)\\b(\\d{1,2})(?:st|nd|rd|th)?[ /.-]+([a-z]{3,9}|\\d{1,2})[, /.-]+(20\\d{2}|\\d{2})\\b");
 static final Pattern money=Pattern.compile("(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)",2);
 static final Pattern time=Pattern.compile("(?i)\\b(\\d{1,2}:\\d{2})\\s*(am|pm)?");
 static final Pattern id=Pattern.compile("(?i)order\\s*(?:id|#|no\\.?)[:. #]*([a-z0-9-]{5,})");
 static final Pattern done=Pattern.compile("(?i)\\b(delivered|arrived|completed)\\b");
 static final Pattern cancel=Pattern.compile("(?i)\\b(cancelled|canceled|failed)\\b");
 static final class Row {
  String key,day; long cents;
  Row(String key,String day,long cents){this.key=key;this.day=day;this.cents=cents;}
 }
 static Row parse(String s){
  Matcher d=date.matcher(s),m=money.matcher(s),t=time.matcher(s),i=id.matcher(s);
  boolean cancelled=cancel.matcher(s).find(),delivered=done.matcher(s).find();
  if(cancelled==delivered||!d.find()||!m.find())return null;
  try{
   String month=d.group(2),year=d.group(3);
   if(year.length()==2)year="20"+year;
   SimpleDateFormat fmt=new SimpleDateFormat(month.matches("[0-9]+")?"d M yyyy":"d MMM yyyy",Locale.US);
   fmt.setLenient(false);
   Date value=fmt.parse(d.group(1)+" "+month+" "+year);
   if(value.getTime()>System.currentTimeMillis()+86400000L||d.find())return null;
   String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(value);
   long cents=Math.round(Double.parseDouble(m.group(1).replace(",",""))*100);
   if(cents>100000000L||m.find())return null;
   String key=i.find()?i.group(1):t.find()?day+"-"+t.group().replace(" ","").toLowerCase(Locale.US)+"-"+cents:null;
   if(key==null)return null;
   UUID token=UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   return new Row(token.toString(),day,cancelled?-1:cents);
  }catch(Exception e){return null;}
 }
}
