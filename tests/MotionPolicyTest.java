package dev.vtsal.blinkit.extension;
public class MotionPolicyTest {
    static void eq(int a,int b){if(a!=b)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        eq(MotionPolicy.interval(60),17);eq(MotionPolicy.interval(90),11);
        eq(MotionPolicy.interval(120),8);eq(MotionPolicy.interval(Float.NaN),17);
        eq(MotionPolicy.fling(0,-5000,2),-4800);eq(MotionPolicy.fling(1,5000,1),5000);
        eq(MotionPolicy.fling(0,3500,2),3500);
        eq(MotionPolicy.duration(200,true,false),128);eq(MotionPolicy.duration(200,false,true),90);
        eq(MotionPolicy.duration(70,true,true),70);eq(MotionPolicy.duration(200,false,false),200);
        eq(MotionPolicy.rollStart("1 item · ₹128","2 items · ₹160"),12);
        eq(MotionPolicy.rollStart("₹99","₹100"),1);eq(MotionPolicy.rollStart("₹1","₹1"),-1);
        eq(MotionPolicy.rollStart("1 item","₹2"),-1);eq(MotionPolicy.rollStart(null,"₹4"),-1);
        eq(MotionPolicy.direction("1 item · ₹99","2 items · ₹100"),1);
        eq(MotionPolicy.direction("₹100.50","₹100.05"),-1);
        eq(MotionPolicy.direction("₹100.0","₹100"),0);
        eq(MotionPolicy.direction("₹–","₹45"),0);
        eq(MotionPolicy.oldPlace("99","₹100",1),-1);
        eq(MotionPolicy.oldPlace("99","₹100",2),0);
        eq(MotionPolicy.oldPlace("128","₹168",3),2);
        eq(MotionPolicy.oldPlace("45.25","₹45",2),1);
        eq(MotionPolicy.oldPlace("45","₹45.25",4),-1);
        System.out.println("Motion policy passed");
    }
}
