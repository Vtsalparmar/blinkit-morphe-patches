package dev.vtsal.blinkitlit.extension;

final class MotionPolicy {
    static int fling(int x,int y,float density) {
        // Leave horizontal pagers, diagonal gestures and fine adjustments alone.
        if(x!=0 || Math.abs((long)y)<1800*density)return y;
        return Math.round(y*.96f);
    }
    static int duration(int ms,boolean rapid,boolean busy) {
        return busy?Math.min(ms,90):rapid?Math.round(ms*.64f):ms;
    }
    static int interval(float hz) {
        if(!(hz>=30 && hz<=240))hz=60;
        return Math.round(1000f/hz);
    }
    static int rollStart(String a,String b) {
        if(a==null||b==null)return -1;
        int i=a.lastIndexOf('₹'),j=b.lastIndexOf('₹');
        if(i<0||j<0)return -1;
        String old=a.substring(i+1),next=b.substring(j+1);
        if(old.equals(next))return -1;
        int k=0;
        if(old.length()==next.length())while(k<old.length()&&old.charAt(k)==next.charAt(k))k++;
        return j+1+k;
    }
    static int direction(String old,String next) {
        try{
            java.math.BigDecimal before=new java.math.BigDecimal(old.substring(old.lastIndexOf('₹')+1));
            return new java.math.BigDecimal(next.substring(next.lastIndexOf('₹')+1)).compareTo(before);
        }catch(NumberFormatException e){return 0;}
    }
    // Match digits by decimal place, even when the number of digits changes.
    static int oldPlace(String previous,String label,int pos){
        int a=previous.indexOf('.'),b=label.indexOf('.');
        if(a<0)a=previous.length();
        if(b<0)b=label.length();
        int old=a+pos-b;
        return old>=0&&old<previous.length()?old:-1;
    }
}
