package dev.vtsal.zepto;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.*;
final class Surface implements Runnable {
 final Activity a;
 final FrameLayout root;
 final SharedPreferences prefs;
 final Map<String,History.Row> orders=new HashMap<>();
 final ArrayList<Item> items=new ArrayList<>();
 final int[] origin=new int[2],xy=new int[2];
 final Glow glow;
 TextView tab,settings;
 boolean running, emptyHistory;
 int w,h;
 static final int purple=0xff6416c7,ink=0xff221336,paper=0xfffaf7ff;
 boolean selected;
 void tabStyle(){
  tab.setElevation(0);tab.setTypeface(Typeface.DEFAULT);
  tab.setTextColor(selected?0xffff0060:0xff101317);
  tab.setBackground(fill(selected?0xffffebf2:Color.WHITE,40));
 }
 Surface(Activity activity){
  a=activity;root=a.findViewById(android.R.id.content);
  prefs=a.getSharedPreferences("zepto_features",0);
  glow=new Glow();tab=button("Insights");settings=button("Patch settings");tabStyle();
  tab.setOnLongClickListener(v->{preferences();return true;});
  tab.setOnClickListener(v->dashboard(0));settings.setOnClickListener(v->preferences());
 }
 int dp(int x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
 GradientDrawable fill(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
 TextView button(String title){
  TextView b=new TextView(a);b.setGravity(Gravity.CENTER);b.setTextColor(purple);b.setTypeface(Typeface.DEFAULT_BOLD);
  b.setTextSize(12);b.setText(title);b.setBackground(fill(0xfff1e6ff,30));b.setElevation(dp(5));b.setVisibility(View.GONE);return b;
 }
 final class Track {
  View anchor;
  final Rect offset=new Rect(), live=new Rect(), clip=new Rect();
  float opacity;
  void bind(Item item,Rect area){
   if(item==null||area==null){anchor=null;return;}
   anchor=item.v;offset.set(area);offset.offset(-item.r.left,-item.r.top);
  }
  Rect read(){
   View v=anchor;
   if(v==null||!v.isAttachedToWindow()||!v.isShown()||!v.getGlobalVisibleRect(clip))return null;
   opacity=1;
   for(View p=v;p!=null&&p!=root;p=p.getParent() instanceof View?(View)p.getParent():null){
    opacity*=p.getAlpha();if(opacity<.05f)return null;
   }
   v.getLocationInWindow(xy);
   live.set(offset);live.offset(xy[0]-origin[0],xy[1]-origin[1]);
   return live.bottom<=0||live.top>=h||live.right<=0||live.left>=w?null:live;
  }
 }
 final Track navTrack=new Track(),barTrack=new Track();
 final Rect currentSide=new Rect();
 Rect sideDelta;
 final ViewTreeObserver.OnPreDrawListener follow=()->{
  if(running&&this.page==null)syncFrame();
  return true;
 };
 void syncFrame(){
  root.getLocationInWindow(origin);
  Rect bar=barTrack.read(),slot=navTrack.read(),side=null;
  if(bar!=null&&sideDelta!=null){
   currentSide.set(sideDelta);currentSide.offset(bar.left,bar.top);side=currentSide;
  }
  if(bar!=null&&slot!=null&&slot.top<bar.bottom)slot=null;
  if(slot!=null)tab.setAlpha(navTrack.opacity);
  place(tab,slot);
  if(bar!=null)glow.setAlpha(barTrack.opacity);
  glow.update(null,side,bar);
 }
 void start(){
  running=true;root.getViewTreeObserver().addOnPreDrawListener(follow);root.addView(glow,-1,-1);root.addView(tab,new FrameLayout.LayoutParams(1,1));root.addView(settings,new FrameLayout.LayoutParams(1,1));root.post(this);
 }
 void stop(){
  running=false;root.getViewTreeObserver().removeOnPreDrawListener(follow);leave();root.removeCallbacks(this);root.removeView(tab);root.removeView(settings);root.removeView(glow);
 }
 static class Item{
  String s;Rect r;View v;
  Item(View v,String s,Rect r){this.v=v;this.s=s;this.r=r;}
 }
 Rect bounds(View v){
  v.getLocationInWindow(xy);int x=xy[0]-origin[0],y=xy[1]-origin[1];return new Rect(x,y,x+v.getWidth(),y+v.getHeight());
 }
 int visited;
 void walk(View v,int depth){
  if(v==glow||v==settings||v==tab||depth>65||++visited>3200||v.getVisibility()!=View.VISIBLE||v.getAlpha()<.1f)return;
  if(v instanceof EditText){
   if(((EditText)v).getHint()!=null&&((EditText)v).getHint().toString().toLowerCase(Locale.US).startsWith("search"))items.add(new Item(v,"search",bounds(v)));
   return;
  }
  if(v instanceof ViewGroup){
   ViewGroup g=(ViewGroup)v;
   for(int j=0;j<g.getChildCount()&&visited<3200;j++)walk(g.getChildAt(j),depth+1);
  }
  CharSequence c=v instanceof TextView?((TextView)v).getText():v.getContentDescription();
  if(c==null||c.length()==0||c.length()>450)return;
  Rect r=bounds(v);if(r.centerX()<0||r.centerX()>w||r.centerY()<0||r.centerY()>h||r.isEmpty())return;
  items.add(new Item(v,c.toString().trim().replace('\n',' '),r));
 }
 Item find(String s,int y1,int y2){
  for(Item i:items)if(i.r.centerY()>=y1&&i.r.centerY()<=y2&&i.s.equalsIgnoreCase(s))return i;
  return null;
 }
 void place(TextView b,Rect r){
  if(r==null){b.setVisibility(View.INVISIBLE);return;}
  if(b.getLayoutParams().width!=r.width()||b.getLayoutParams().height!=r.height()){
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(r.width(),r.height(),Gravity.TOP|Gravity.LEFT);
   b.setLayoutParams(lp);
  }
  b.setTranslationX(r.left);b.setTranslationY(r.top);b.setVisibility(View.VISIBLE);
 }
 boolean on(String k){return prefs.getBoolean(k,true);}
 public void run(){
  if(!running)return;
  try{if(page==null&&root.hasWindowFocus())scan();}catch(RuntimeException e){barTrack.anchor=null;navTrack.anchor=null;place(tab,null);place(settings,null);glow.update(null,null,null);}
  finally{items.clear();if(running)root.postDelayed(this,480);}
 }
 Rect pill(Item i,int minWidth,int maxHeight){
  Rect result=null;
  for(View v=i.v;v!=null&&v!=root;v=v.getParent() instanceof View?(View)v.getParent():null){
   Rect r=bounds(v);
   if(r.width()>=minWidth&&r.height()>=dp(32)&&r.height()<=dp(maxHeight)&&r.width()<w-dp(4)&&r.left>=0&&r.right<=w)result=r;
  }return result;
 }
 void scan(){
  w=root.getWidth();h=root.getHeight();if(w==0||h==0)return;
  root.getLocationInWindow(origin);visited=0;walk(root,0);
  Item home=find("Home",h*3/4,h),cat=find("Categories",h*3/4,h),deal=find("Deal Zone",h*3/4,h);
  detectHeader(home,cat,deal);
  Item tracked=null;Rect slot=null,nav=null,side=null,cart=null,pref=null;
  if(w<h&&w<=dp(520)&&home!=null&&cat!=null&&deal!=null&&home.r.centerX()<cat.r.centerX()&&cat.r.centerX()<deal.r.centerX()&&Math.abs(deal.r.centerY()-cat.r.centerY())<dp(12)){
   nav=pill(cat,w/2,78);
   if(nav==null||!nav.contains(deal.r.centerX(),deal.r.centerY())||nav.width()>w*.86){
    int cy=cat.r.centerY()-Math.round(w*.027f);int half=Math.max(dp(22),Math.round(w*.061f));
    nav=new Rect(w/55,cy-half,Math.round(w*.764f),cy+half);
   }
   int diameter=Math.min(nav.height(),dp(56));
   if(diameter>=dp(36)&&nav.right-diameter>=deal.r.right-dp(2)&&nav.right>w*.67&&nav.right<w*.84){
    slot=new Rect(nav.right-diameter,nav.centerY()-diameter/2,nav.right,nav.centerY()-diameter/2+diameter);
    if(tab.getWidth()!=diameter){
     tab.setPadding(0,0,0,0);tab.setIncludeFontPadding(false);
     tab.setContentDescription("Insights. Long press for patch settings.");
     tab.setTextSize(10);tabStyle();
    }
    
   }
  }
  for(Item i:items){
   if(i.r.centerY()<h*2/3||i.r.centerX()<w*.62)continue;
   String name=i.s.toLowerCase(Locale.US);
   if(!(name.equals("cart")||name.equals("view cart")||name.startsWith("cart ")||name.startsWith("double tap to view cart")))continue;
   int cy=i.r.centerY();boolean delivery=false;
   for(Item j:items)if(j.r.centerX()<w*.73&&Math.abs(j.r.centerY()-cy)<dp(23)){
    String text=j.s.toLowerCase(Locale.US);
    if(text.contains("free delivery")||text.startsWith("shop for")||text.contains("delivery unlocked"))delivery=true;
   }
   Rect bar=pill(i,(int)(w*.84),76);
   if(bar==null&&!delivery)continue;
   if(bar==null){
    int half=Math.round(w*.062f);
    bar=new Rect(w/55,cy-half,w-w/55,cy+half);
   }
   cart=bar;tracked=i;
   for(View v=i.v;v!=null&&v!=root;v=v.getParent() instanceof View?(View)v.getParent():null){
    Rect box=bounds(v);
    if(box.width()>w*.46)break;
    if(box.width()>w*.18&&box.height()>=dp(28)&&box.height()<=bar.height()&&box.left>w/2&&bar.contains(box.centerX(),box.centerY()))side=box;
   }
   if(side==null&&delivery){
    int margin=Math.max(2,bar.height()/10);
    side=new Rect(bar.right-margin-Math.round(w*.244f),bar.top+margin,bar.right-margin,bar.bottom-margin);
   }
   break;
  }
  if(cart==null&&on("glow")){
   for(Item i:items){
    if(i.r.centerY()<h*2/3||i.r.centerX()>w*.76||!i.v.isShown())continue;
    String msg=i.s.toLowerCase(Locale.US);
    if(!(msg.contains("unlock free delivery")||msg.contains("free delivery unlocked")||msg.startsWith("shop for")||msg.equals("free delivery")))continue;
    Rect visible=new Rect();if(!i.v.getGlobalVisibleRect(visible)||visible.height()<i.r.height()/2)continue;
    Rect bar=pill(i,(int)(w*.84),76);
    if(bar==null&&(nav!=null||i.r.centerY()>h*.85)){
     int cy=i.r.centerY()+Math.round(w*.013f),half=Math.round(w*.062f);
     if(nav!=null&&Math.abs(nav.top-cy)>w*.14&&i.r.centerY()<h*.85)continue;
     bar=new Rect(w/55,cy-half,w-w/55,cy+half);
    }
    if(bar!=null&&bar.height()>=dp(34)){cart=bar;tracked=i;break;}
   }
  }
  Item title=find("Profile",0,h/6);
  if(title==null)title=find("Account Settings",0,h/6);
  if(title==null)title=find("Settings",0,h/6);
  if(title!=null&&title.v instanceof TextView){
   TextView tv=(TextView)title.v;
   android.text.Layout layout=tv.getLayout();
   if(layout!=null&&layout.getLineCount()==1)title.r.right=Math.min(title.r.right,title.r.left+tv.getCompoundPaddingLeft()+(int)Math.ceil(layout.getLineRight(0)));
  }
  if(title!=null&&title.r.right<w-dp(131)){
   int cy=Math.max(dp(23),title.r.centerY());
   pref=new Rect(w-dp(125),cy-dp(20),w-dp(10),cy+dp(20));
   for(Item i:items)if(i!=title&&Rect.intersects(i.r,pref)&&i.r.width()<w/2){pref=null;break;}
  }
  boolean history=title==null&&(find("Your Orders",0,h/6)!=null||find("Order History",0,h/6)!=null||find("Orders",0,h/6)!=null);
  if(history&&on("insights")){
   emptyHistory=find("No orders yet",0,h)!=null;
   if(emptyHistory)orders.clear();else capture();
  }
  place(settings,pref);
  if(slot!=null&&!on("insights")){
   tab.setText("⚙");tab.setTextSize(20);tab.setContentDescription("Patch settings");
   tab.setOnClickListener(v->preferences());
  }else if(slot!=null&&!"▂▅▇\nInsights".contentEquals(tab.getText())){
   tab.setText("▂▅▇\nInsights");tab.setTextSize(10);tab.setContentDescription("Insights. Long press for patch settings.");
   tab.setOnClickListener(v->dashboard(0));
  }
  if(slot!=null||navTrack.anchor==null||!navTrack.anchor.isAttachedToWindow()||navTrack.read()!=null)navTrack.bind(cat,slot);
  barTrack.bind(tracked,on("glow")?cart:null);
  sideDelta=side==null?null:new Rect(side);
  if(sideDelta!=null)sideDelta.offset(-cart.left,-cart.top);
  syncFrame();
 }
 void capture(){
  for(Item i:items){
   if(!History.done.matcher(i.s).find()&&!History.cancel.matcher(i.s).find())continue;
   for(View v=i.v;v!=null&&v!=root;v=v.getParent() instanceof View?(View)v.getParent():null){
    Rect r=bounds(v);if(r.height()>dp(410))break;
    StringBuilder sb=new StringBuilder();
    for(Item child:items)if(child.v instanceof TextView&&r.contains(child.r.centerX(),child.r.centerY()))sb.append(child.s).append(' ');
    History.Row row=History.parse(sb.toString());
    if(row!=null){orders.put(row.key,row);break;}
   }
  }
 }
 final class Glow extends View{
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  final RectF path=new RectF();final Matrix matrix=new Matrix();
  Rect[] boxes={null,null,null};LinearGradient shader;
  Glow(){super(a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);setClickable(false);paint.setStyle(Paint.Style.STROKE);}
  void update(Rect first,Rect second,Rect third){
   if(Objects.equals(second,boxes[1])&&Objects.equals(third,boxes[2]))return;
   boxes[1]=second==null?null:new Rect(second);boxes[2]=third==null?null:new Rect(third);invalidate();
  }
  protected void onSizeChanged(int x,int y,int oldx,int oldy){
   if(x>0)shader=new LinearGradient(0,0,x,0,new int[]{0xff8724ff,0xffff006b,0xffff84bc,0xff6945ff,0xff19cde9,0xff8724ff},null,Shader.TileMode.REPEAT);
  }
  public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)invalidate();}
  protected void onDraw(Canvas canvas){
   if(shader==null||!running)return;
   boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled()&&hasWindowFocus();
   matrix.setTranslate(animate?(android.os.SystemClock.uptimeMillis()%8500)*getWidth()/8500f:0,0);
   shader.setLocalMatrix(matrix);paint.setShader(shader);
   boolean active=false;
   for(Rect r:boxes)if(r!=null){
    active=true;path.set(r);float rad=r.height()*.21f;
    for(int i=6;i>=1;i--){paint.setStrokeWidth(dp(i*3));paint.setAlpha(5+(6-i)*5);canvas.drawRoundRect(path,rad,rad,paint);}
   }
   if(active&&animate)postInvalidateDelayed(33);
  }
 }
 LinearLayout panel(){
  LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(18),dp(18),dp(18),dp(18));l.setBackgroundColor(paper);return l;
 }
 TextView label(LinearLayout l,String text,int size,int color){
  TextView t=new TextView(a);t.setText(text);t.setTextColor(color);t.setTextSize(size);t.setPadding(dp(10),dp(9),dp(10),dp(9));
  if(size>=17)t.setTypeface(Typeface.DEFAULT_BOLD);l.addView(t);return t;
 }
 AlertDialog dialog(LinearLayout l){
  ScrollView s=new ScrollView(a);s.addView(l);
  AlertDialog d=new AlertDialog.Builder(a,android.R.style.Theme_Material_Light_Dialog_Alert).setView(s).create();d.show();
  Window win=d.getWindow();if(win!=null){win.setBackgroundDrawable(fill(paper,22));win.setLayout(Math.min(w-dp(24),dp(480)),-2);}
  return d;
 }
 TextView link(LinearLayout l,String text){
  TextView t=label(l,text,15,purple);t.setTypeface(Typeface.DEFAULT_BOLD);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);return t;
 }
 void toggle(LinearLayout l,String k,String text){
  Switch s=new Switch(a);s.setText(text);s.setTextSize(16);s.setTextColor(ink);s.setPadding(dp(10),dp(12),dp(10),dp(12));s.setChecked(on(k));
  s.setOnCheckedChangeListener((v,yes)->{prefs.edit().putBoolean(k,yes).apply();if(!yes&&k.equals("insights"))orders.clear();});
  l.addView(s);
 }
 void preferences(){
  LinearLayout l=panel();label(l,"Patch settings",23,ink);
  toggle(l,"insights","Spending insights");toggle(l,"glow","Cart & delivery glow");
  link(l,"App icon     ›").setOnClickListener(v->IconSettings.show(a));
  TextView view=link(l,"View insights     ›");
  label(l,"Orders are read from Your Orders while visible. Scans stay in memory and reset when you leave Zepto.",13,ink);
  TextView clear=link(l,"Clear scanned orders");clear.setOnClickListener(v->{orders.clear();clear.setText("Scan cleared");});
  TextView close=link(l,"Done");AlertDialog d=dialog(l);view.setOnClickListener(v->{d.dismiss();dashboard(0);});close.setOnClickListener(v->d.dismiss());
 }
 String rs(long n){return "₹"+String.format(Locale.US,"%,.2f",n/100.0).replaceFirst("\\.00$","");}
 View navGroup;
 View muted;
 int headerEnd;
 Typeface nativeFace;
 void detectHeader(Item home,Item cat,Item deal){
  navGroup=null;
  if(home!=null&&cat!=null&&deal!=null){
   if(home.v instanceof TextView)nativeFace=((TextView)home.v).getTypeface();
   for(View v=cat.v;v!=null&&v!=root;v=v.getParent() instanceof View?(View)v.getParent():null){
    Rect b=bounds(v);
    if(b.width()>=w*.54f&&b.width()<w*.83f&&b.height()<=dp(82)&&b.height()>=dp(35)&&b.contains(home.r.centerX(),home.r.centerY())&&b.contains(deal.r.centerX(),deal.r.centerY())){
     navGroup=v;break;
    }
   }
  }
  int status=0;WindowInsets win=root.getRootWindowInsets();
  if(win!=null)status=Math.max(0,win.getSystemWindowInsetTop()-origin[1]);
  int search=0,eta=0;
  for(Item i:items){
   if(i.r.centerY()>h*.205f||!i.v.isShown())continue;
   String t=i.s.toLowerCase(Locale.US);
   if(t.contains("minute")||t.endsWith(" mins"))eta=Math.max(eta,i.r.bottom);
   if(!t.startsWith("search")&&!t.startsWith("double tap to search"))continue;
   if(i.r.left>w*.55f)continue;
   Rect box=pill(i,(int)(w*.72),64);
   int edge=box!=null?box.bottom:i.r.centerY()+Math.round(.061f*w);
   if(edge<h*.25f)search=Math.max(search,edge+dp(6));
  }
  headerEnd=search>0?search:eta>0?eta+dp(30):status+dp(58);
  headerEnd=Math.min(headerEnd,h/4);
 }
 boolean neutralize(){
  if(muted!=null)return true;
  if(navGroup==null||!navGroup.isAttachedToWindow()||navGroup.getLayerType()!=View.LAYER_TYPE_NONE)return false;
  Paint paint=new Paint();
  paint.setColorFilter(new ColorMatrixColorFilter(new float[]{
   0,1.04f,0,0,14, 0,1.03f,0,0,17, 0,1.02f,0,0,20, 0,0,0,1,0}));
  navGroup.setLayerType(View.LAYER_TYPE_HARDWARE,paint);muted=navGroup;
  return true;
 }
 void resetNav(){
  if(muted!=null){muted.setLayerType(View.LAYER_TYPE_NONE,null);muted=null;}
 }
 void fallbackNav(Rect s){
  LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
  row.setBackground(fill(Color.WHITE,48));
  String[] titles={"Home","Categories","Deal Zone"};
  for(int i=0;i<3;i++){
   final int icon=i;
   TextView v=new TextView(a){
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path line=new Path();
    protected void onDraw(Canvas c){
     super.onDraw(c);float size=getHeight()*.35f;
     c.save();c.translate(getWidth()/2f-size/2,getHeight()*.12f);c.scale(size/24,size/24);
     pen.setColor(0xff141518);pen.setStrokeWidth(2);pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStyle(Paint.Style.STROKE);
     if(icon==0){line.reset();line.moveTo(2,9);line.lineTo(12,2);line.lineTo(22,9);line.lineTo(22,22);line.lineTo(15,22);line.lineTo(15,15);line.lineTo(9,15);line.lineTo(9,22);line.lineTo(2,22);line.close();c.drawPath(line,pen);}
     else if(icon==1){for(int k=0;k<4;k++){int x=2+11*(k%2),y=2+11*(k/2);c.drawRoundRect(x,y,x+8,y+8,2,2,pen);}}
     else{c.drawCircle(12,12,10,pen);c.drawLine(8,16,16,8,pen);c.drawPoint(8,8,pen);c.drawPoint(16,16,pen);}
     c.restore();
    }
   };
   v.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);v.setPadding(0,0,0,dp(7));v.setTextSize(11);v.setTextColor(0xff141518);v.setText(titles[i]);if(nativeFace!=null)v.setTypeface(nativeFace);
   row.addView(v,new LinearLayout.LayoutParams(0,-1,1));
  }
  int x=w/55;
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(s.left-x+dp(7),s.height());lp.leftMargin=x;lp.topMargin=s.top;
  row.setPadding(0,0,dp(7),0);page.addView(row,lp);
 }
 FrameLayout page;
 Object callback;
 static final class Back {
  static Object add(Activity host,Runnable action){
   android.window.OnBackInvokedCallback cb=action::run;
   host.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY,cb);return cb;
  }
  static void remove(Activity host,Object cb){
   host.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback)cb);
  }
 }
 void leave(){
  if(page==null)return;
  if(callback!=null&&android.os.Build.VERSION.SDK_INT>=33)Back.remove(a,callback);
  callback=null;resetNav();root.removeView(page);page=null;selected=false;tabStyle();
  glow.setVisibility(View.VISIBLE);
  if(running){syncFrame();root.removeCallbacks(this);root.post(this);}
 }
 void showPage(LinearLayout body){
  if(page!=null){root.removeView(page);page=null;}
  selected=true;tabStyle();glow.setVisibility(View.GONE);settings.setVisibility(View.GONE);
  Rect slot=navTrack.read();
  boolean hasNav=slot!=null&&tab.getVisibility()==View.VISIBLE&&slot.top>h*3/4&&slot.bottom<=h;
  final int top=headerEnd;
  final int cut=hasNav?slot.top-dp(4):h;
  final int end=hasNav?slot.bottom:h;
  final int start=hasNav?slot.left:w;
  page=new FrameLayout(a){
   @Override public boolean dispatchTouchEvent(MotionEvent e){
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&e.getY()<top){post(Surface.this::leave);return false;}
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&e.getY()>=cut&&e.getY()<end){
     if(e.getX()>=start&&e.getX()<start+tab.getWidth())return true;
     post(Surface.this::leave);return false;
    }
    return super.dispatchTouchEvent(e);
   }
   @Override public boolean dispatchKeyEvent(KeyEvent e){
    if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)leave();return true;}
    return super.dispatchKeyEvent(e);
   }
  };
  page.setClickable(true);page.setFocusableInTouchMode(true);
  LinearLayout screen=panel();screen.setPadding(0,0,0,0);
  screen.setBackgroundColor(0xfff4f5f7);
  ScrollView scroll=new ScrollView(a);scroll.addView(body);
  screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-1,Math.max(1,cut-top));area.topMargin=top;page.addView(screen,area);
  if(hasNav){
   if(!neutralize())fallbackNav(slot);
   View bottom=new View(a);bottom.setBackgroundColor(0xfff4f5f7);FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,Math.max(0,h-end));bp.topMargin=end;page.addView(bottom,bp);
  }
  root.addView(page,-1,-1);page.requestFocus();
  if(callback==null&&android.os.Build.VERSION.SDK_INT>=33)callback=Back.add(a,this::leave);
 }
 void dashboard(int offset){
  LinearLayout l=panel();
  int delivered=0,cancelled=0,count=0;long total=0,high=0,monthly=0;
  Calendar c=Calendar.getInstance();c.set(Calendar.DAY_OF_MONTH,1);c.add(Calendar.MONTH,offset);
  String month=new SimpleDateFormat("yyyy-MM",Locale.US).format(c.getTime());
  long[] days=new long[32];int[] times=new int[32];
  for(History.Row row:orders.values()){
   if(row.cents<0){cancelled++;continue;}
   delivered++;total+=row.cents;high=Math.max(high,row.cents);
   if(row.day.startsWith(month)){
    int day=Integer.parseInt(row.day.substring(8));days[day]+=row.cents;times[day]++;count++;monthly+=row.cents;
   }
  }
  l.setBackgroundColor(0xfff4f5f7);l.setPadding(dp(14),dp(8),dp(14),dp(32));
  TextView section=label(l,"Spending insights",19,0xff11151a);
  if(nativeFace!=null)section.setTypeface(nativeFace,Typeface.BOLD);
  LinearLayout summary=panel();summary.setBackground(fill(Color.WHITE,14));summary.setPadding(dp(6),dp(8),dp(6),dp(12));l.addView(summary);
  if(delivered==0&&cancelled==0){
   TextView mark=label(summary,"▂ ▅ ▇",28,purple);mark.setGravity(Gravity.CENTER);mark.setPadding(0,dp(26),0,dp(12));
   TextView headline=label(summary,emptyHistory?"No orders yet":"Your spending at a glance",17,0xff161519);headline.setGravity(Gravity.CENTER);
   TextView hint=label(summary,on("insights")?"Visit Your Orders in Profile to see your spending here.":"Enable spending insights in Patch settings.",14,0xff616470);hint.setGravity(Gravity.CENTER);hint.setPadding(dp(20),0,dp(20),dp(24));
  }else{
   label(summary,"Total from scanned orders",13,0xff62656c);
   TextView amount=label(summary,rs(total),29,0xff17141c);amount.setPadding(dp(10),0,dp(10),0);
   label(summary,delivered+" delivered  ·  "+cancelled+" cancelled or failed",14,ink);
  }
  if(delivered>0){
   label(l,"Average  "+rs(Math.round((double)total/delivered))+"     Highest  "+rs(high),14,ink);
   LinearLayout arrows=new LinearLayout(a);arrows.setGravity(Gravity.CENTER);l.addView(arrows);
   TextView prev=link(arrows,"❮  ");label(arrows,new SimpleDateFormat("MMMM yyyy",Locale.US).format(c.getTime()),17,ink);TextView next=link(arrows,"  ❯");
   if(offset==0)next.setVisibility(View.INVISIBLE);
   label(l,rs(monthly)+"   ·   "+count+" orders",18,purple);
   GridLayout grid=new GridLayout(a);grid.setColumnCount(7);l.addView(grid);
   int pad=(c.get(Calendar.DAY_OF_WEEK)+5)%7,end=c.getActualMaximum(Calendar.DAY_OF_MONTH);
   for(int j=-7;j<end+pad;j++){
    int day=j-pad+1;TextView t=new TextView(a);t.setGravity(Gravity.CENTER);t.setTextSize(13);
    t.setTextColor(j<0?purple:ink);t.setText(j<0?"MTWTFSS".substring(j+7,j+8):day>0?String.valueOf(day):"");
    if(day>0&&times[day]>0){t.setBackground(fill(0xffeedcff,12));t.setTextColor(purple);t.setTypeface(Typeface.DEFAULT_BOLD);
     t.setOnClickListener(v->Toast.makeText(a,day+" · "+times[day]+" orders · "+rs(days[day]),Toast.LENGTH_SHORT).show());}
    GridLayout.LayoutParams params=new GridLayout.LayoutParams();params.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);params.width=0;params.height=dp(35);grid.addView(t,params);
   }
   for(int k=end;k>0;k--)if(times[k]>0)label(l,k+" "+new SimpleDateFormat("MMM",Locale.US).format(c.getTime())+"    ·    "+times[k]+" orders    ·    "+rs(days[k]),14,ink);
   prev.setOnClickListener(v->dashboard(offset-1));
   next.setOnClickListener(v->dashboard(offset+1));
  }
  showPage(l);
 }
}
