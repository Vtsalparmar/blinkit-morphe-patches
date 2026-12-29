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
  tab.setBackground(null);tab.setTextColor(Color.TRANSPARENT);tab.setSelected(selected);
  if(badge!=null){
   badge.setTextColor(selected?0xffff0060:0xff101317);
   badge.setBackground(fill(selected?0xffffebf2:Color.WHITE,40));
  }
 }
 Surface(Activity activity){
  a=activity;root=a.findViewById(android.R.id.content);
  prefs=a.getSharedPreferences("zepto_features",0);
  glow=new Glow();lightLayer=new LocalLayer(glow);
  badge=new TextView(a);badge.setGravity(Gravity.CENTER);badge.setIncludeFontPadding(false);
  badgeLayer=new LocalLayer(badge);tab=button("Insights");settings=button("Patch settings");tabStyle();
  tab.setOnLongClickListener(v->{preferences();return true;});
  tab.setOnClickListener(v->dashboard(0));settings.setOnClickListener(v->preferences());
 }
 int dp(int x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
 GradientDrawable fill(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
 TextView button(String title){
  TextView b=new HitButton();b.setGravity(Gravity.CENTER);b.setTextColor(purple);b.setTypeface(Typeface.DEFAULT_BOLD);
  b.setTextSize(12);b.setText(title);b.setBackground(fill(0xfff1e6ff,30));b.setElevation(dp(5));b.setVisibility(View.GONE);return b;
 }
 // Draw in the owning view group. React Native continues to own its child list.
 final class LocalLayer {
  final View visual;
  ViewGroup host;
  final int[] location=new int[2];
  LocalLayer(View v){visual=v;v.setClickable(false);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  void clear(){
   if(host!=null){host.getOverlay().remove(visual);host=null;}
  }
  void attach(ViewGroup group,Rect box){
   if(group==null||box==null){clear();return;}
   if(host!=group){clear();host=group;host.getOverlay().add(visual);visual.invalidate();}
   host.getLocationInWindow(location);
   int x=box.left+origin[0]-location[0],y=box.top+origin[1]-location[1];
   int width=box.width(),height=box.height();
   if(visual.getWidth()!=width||visual.getHeight()!=height){
    visual.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
   }
   if(visual.getLeft()!=x||visual.getTop()!=y||visual.getWidth()!=width||visual.getHeight()!=height||visual.isLayoutRequested())visual.layout(x,y,x+width,y+height);
   visual.setVisibility(View.VISIBLE);
  }
 }
 LocalLayer badgeLayer,lightLayer;
 TextView badge;
 View settingsAnchor;
 final Rect lightBounds=new Rect(),outer=new Rect(),inner=new Rect();
 ViewGroup owner(View v,Rect area,int margin){
  if(area==null)return null;
  ViewGroup candidate=null;
  for(ViewParent p=v instanceof ViewGroup?(ViewGroup)v:v.getParent();p instanceof ViewGroup&&p!=root;p=p.getParent()){
   ViewGroup g=(ViewGroup)p;
   if(g.getWidth()<area.width()-dp(2)||g.getHeight()<area.height()-dp(2))continue;
   g.getLocationInWindow(xy);
   int x=area.left-xy[0]+origin[0],y=area.top-xy[1]+origin[1];
   int gap=Math.min(Math.min(x,y),Math.min(g.getWidth()-area.width()-x,g.getHeight()-area.height()-y));
   if(gap>=margin)return g;
   if(gap>=-dp(2)&&candidate==null)candidate=g;
   if(candidate!=null&&g.getHeight()>h/2)break;
  }
  return candidate;
 }
 // Only an unobstructed control may claim a gesture. Check again on ACTION_DOWN.
 boolean covered(View anchor,Rect area){
  if(anchor==null||area==null||!anchor.isShown()||!root.hasWindowFocus())return true;
  int cx=area.centerX()+origin[0],cy=area.centerY()+origin[1];
  View child=anchor;
  while(child!=root){
   if(!(child.getParent() instanceof ViewGroup))return true;
   ViewGroup parent=(ViewGroup)child.getParent();
   int index=parent.indexOfChild(child);
   for(int n=parent.getChildCount()-1;n>=0;n--){
    View other=parent.getChildAt(n);
    if(other==child||other==tab||other==settings||other==page||other.getVisibility()!=View.VISIBLE||other.getAlpha()<.02f)continue;
    if(other.getZ()<child.getZ()||(other.getZ()==child.getZ()&&n<=index))continue;
    if(other.getWidth()<w*.6f||other.getHeight()<dp(76))continue;
    if(obstructs(other,cx,cy,0))return true;
   }
   child=parent;
  }
  return false;
 }
 boolean obstructs(View v,int x,int y,int depth){
  if(depth>14||v.getVisibility()!=View.VISIBLE||v.getAlpha()<.02f||v.getWidth()<1||v.getHeight()<1)return false;
  v.getLocationInWindow(xy);
  if(x<xy[0]||y<xy[1]||x>=xy[0]+v.getWidth()||y>=xy[1]+v.getHeight())return false;
  if(v.isClickable()||v.isFocusable()||v.getBackground()!=null||v instanceof TextView||v instanceof ImageView)return true;
  if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;
   for(int i=group.getChildCount()-1;i>=0;i--)if(obstructs(group.getChildAt(i),x,y,depth+1))return true;
  }
  return false;
 }
 final class HitButton extends TextView{
  HitButton(){super(a);}
  public boolean dispatchTouchEvent(MotionEvent e){
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
    if(page!=null||!running)return false;
    if(this==tab){
     Rect slot=navTrack.read();
     if(slot==null||covered(navTrack.anchor,slot)||badgeLayer.host==null)return false;
    }else if(covered(settingsAnchor,bounds(this)))return false;
   }
   return super.dispatchTouchEvent(e);
  }
 }
 void drawLocal(Rect bar,Rect side,Rect slot){
  if(slot!=null&&covered(navTrack.anchor,slot))slot=null;
  ViewGroup host=owner(navTrack.anchor,slot,0);
  if(host==null)slot=null;
  if(!android.text.TextUtils.equals(badge.getText(),tab.getText())){
   badge.setText(tab.getText());badge.setTextSize(on("insights")?10:20);
  }
  badgeLayer.attach(host,slot);
  place(tab,slot);
  if(bar!=null&&covered(barTrack.anchor,bar))bar=null;
  int pad=dp(10);
  ViewGroup cartHost=owner(barTrack.anchor,bar,pad);
  if(cartHost==null){lightLayer.clear();glow.update(null,null,null);return;}
  lightBounds.set(bar);lightBounds.inset(-pad,-pad);
  outer.set(bar);outer.offset(-lightBounds.left,-lightBounds.top);
  if(side!=null){inner.set(side);inner.offset(-lightBounds.left,-lightBounds.top);}
  lightLayer.attach(cartHost,lightBounds);
  glow.update(null,side==null?null:inner,outer);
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
 final Track buttonTrack=new Track();
 final ViewTreeObserver.OnPreDrawListener follow=this::beforeDraw;
 boolean beforeDraw(){
  if(running)try{
   if(this.page==null){
    if(root.hasWindowFocus()&&w>0&&h>0)refreshCartIfNeeded();
    syncFrame();
   }
   else if(root.hasWindowFocus()&&navTrack.anchor!=null&&navTrack.read()!=null&&covered(navTrack.anchor,navTrack.live))leave();
  }catch(RuntimeException ignored){lightLayer.clear();badgeLayer.clear();tab.setVisibility(View.INVISIBLE);settings.setVisibility(View.INVISIBLE);}
  return true;
 };
 void syncFrame(){
  root.getLocationInWindow(origin);
  Rect bar=barTrack.read(),slot=navTrack.read(),side=null;
  if(bar!=null){
   Rect button=buttonTrack.read();
   if(button!=null&&bar.contains(button.centerX(),button.centerY()))side=button;
  }
  if(bar!=null&&slot!=null&&slot.top<bar.bottom)slot=null;
  drawLocal(bar,side,slot);
  if(settingsAnchor!=null&&settings.getVisibility()==View.VISIBLE&&covered(settingsAnchor,bounds(settings)))settings.setVisibility(View.INVISIBLE);
 }
 void start(){
  running=true;root.getViewTreeObserver().addOnPreDrawListener(follow);root.getViewTreeObserver().addOnGlobalLayoutListener(layoutChanged);root.addView(tab,new FrameLayout.LayoutParams(1,1));root.addView(settings,new FrameLayout.LayoutParams(1,1));root.post(this);
 }
 void stop(){
  running=false;root.getViewTreeObserver().removeOnPreDrawListener(follow);root.getViewTreeObserver().removeOnGlobalLayoutListener(layoutChanged);leave();root.removeCallbacks(this);root.removeView(tab);root.removeView(settings);lightLayer.clear();badgeLayer.clear();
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
 boolean cartDirty;
 final ViewTreeObserver.OnGlobalLayoutListener layoutChanged=()->cartDirty=true;
 long lastLookup;
 void refreshCartIfNeeded(){
  boolean lost=(barTrack.anchor!=null&&!barTrack.anchor.isAttachedToWindow())||
    (buttonTrack.anchor!=null&&!buttonTrack.anchor.isAttachedToWindow());
  if(!cartDirty&&!lost)return;
  long now=android.os.SystemClock.uptimeMillis();
  if(!lost&&now-lastLookup<64)return;
  cartDirty=false;lastLookup=now;
  if(!on("glow"))return;
  root.getLocationInWindow(origin);
  items.clear();visited=0;
  try{walkBottom(root,0);bindCart(navTrack.read());}finally{items.clear();}
 }
 void walkBottom(View v,int depth){
  if(v==glow||v==settings||v==tab||depth>65||visited>=3200||v.getVisibility()!=View.VISIBLE||v.getAlpha()<.1f)return;
  if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;visited++;
   if(group.getClipChildren()){
    v.getLocationInWindow(xy);
    if(xy[1]-origin[1]+v.getHeight()<h*2/3||xy[1]-origin[1]>=h)return;
   }
   for(int i=group.getChildCount()-1;i>=0;i--)walkBottom(group.getChildAt(i),depth+1);
   CharSequence desc=v.getContentDescription();
   if(desc!=null&&desc.length()>0&&desc.length()<450)items.add(new Item(v,desc.toString().trim(),bounds(v)));
  }else walk(v,depth);
 }
 Item stableBar(Item label,Rect area){
  if(label==null||area==null)return null;
  Item result=label;
  for(ViewParent parent=label.v.getParent();parent instanceof ViewGroup&&parent!=root;parent=parent.getParent()){
   ViewGroup group=(ViewGroup)parent;
   Rect r=bounds(group);
   if(r.height()>dp(80))break;
   if(r.width()>=w*.84f&&r.height()>=dp(32)&&r.contains(area.centerX(),area.centerY())&&group.getAlpha()>.1f)
    result=new Item(group,"",r);
  }
  return result;
 }
 void bindCart(Rect nav){
  cartDirty=false;
  if(!on("glow")){barTrack.anchor=null;buttonTrack.anchor=null;return;}
  Item tracked=null;Rect side=null,cart=null;
  for(Item i:items){
   if(!i.v.isShown()||i.r.centerY()>=h||i.r.centerY()<h*2/3||i.r.centerX()<w*.62)continue;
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
  buttonTrack.bind(tracked,side);
  if(cart!=null){
   barTrack.bind(stableBar(tracked,cart),cart);
  }else if(!(barTrack.anchor instanceof ViewGroup)||!barTrack.anchor.isAttachedToWindow()||
    !barTrack.anchor.isShown()||barTrack.anchor.getHeight()<dp(32)||((ViewGroup)barTrack.anchor).getChildCount()==0){
   barTrack.anchor=null;
  }
 }
 void scan(){
  w=root.getWidth();h=root.getHeight();if(w==0||h==0)return;
  root.getLocationInWindow(origin);visited=0;walk(root,0);
  Item home=find("Home",h*3/4,h),cat=find("Categories",h*3/4,h),deal=find("Deal Zone",h*3/4,h);
  detectHeader(home,cat,deal);
  Rect slot=null,nav=null,pref=null;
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
  bindCart(nav);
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
  settingsAnchor=title==null?null:title.v;
  place(settings,pref);
  if(slot!=null&&!on("insights")){
   tab.setText("⚙");tab.setTextSize(20);tab.setContentDescription("Patch settings");
   tab.setOnClickListener(v->preferences());
  }else if(slot!=null&&!"▂▅▇\nInsights".contentEquals(tab.getText())){
   tab.setText("▂▅▇\nInsights");tab.setTextSize(10);tab.setContentDescription("Insights. Long press for patch settings.");
   tab.setOnClickListener(v->dashboard(0));
  }
  if(slot!=null||navTrack.anchor==null||!navTrack.anchor.isAttachedToWindow()||navTrack.read()!=null)navTrack.bind(cat,slot);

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
  int search=0;
  for(Item i:items){
   if(i.r.centerY()>h*.205f||!i.v.isShown())continue;
   String t=i.s.toLowerCase(Locale.US);

   if(!t.startsWith("search")&&!t.startsWith("double tap to search"))continue;
   if(i.r.left>w*.55f)continue;
   Rect box=pill(i,(int)(w*.72),64);
   if(box==null||box.top<0||box.bottom>h/4)continue;
   int edge=box.bottom;
   if(edge<h*.25f)search=Math.max(search,edge+dp(6));
  }
  headerEnd=search;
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
 void enterInsights(View content,View indicator){
  if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
  android.view.animation.PathInterpolator ease=new android.view.animation.PathInterpolator(.2f,0f,0f,1f);
  content.setAlpha(0f);
  content.setTranslationX(dp(22)*(root.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL?-1:1));
  content.animate().alpha(1f).translationX(0f).setDuration(245).setInterpolator(ease).start();
  if(indicator!=null){
   indicator.setScaleX(.82f);indicator.setScaleY(.82f);indicator.setAlpha(.55f);
   indicator.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(230)
    .setInterpolator(new android.view.animation.OvershootInterpolator(.85f)).start();
  }
 }
 void showPage(LinearLayout body){
  boolean entering=page==null;
  TextView indicator=null;
  if(page!=null){root.removeView(page);page=null;}else{items.clear();scan();items.clear();}
  selected=true;tabStyle();lightLayer.clear();glow.setVisibility(View.GONE);settings.setVisibility(View.GONE);
  Rect slot=navTrack.read();
  boolean hasNav=slot!=null&&slot.top>h*3/4&&slot.bottom<=h;
  final int top=headerEnd;
  final int cut=hasNav?slot.top:h;
  final int end=hasNav?slot.bottom:h;
  final int start=hasNav?slot.left:w;
  final int right=hasNav?slot.right:0;
  final int leftEdge=navGroup==null?w/55:bounds(navGroup).left;
  final int gap=dp(6);
  page=new FrameLayout(a){
   @Override protected void onDraw(Canvas canvas){
    if(end<=cut)return;
    Path strip=new Path();strip.setFillType(Path.FillType.EVEN_ODD);
    strip.addRect(0,cut,getWidth(),end,Path.Direction.CW);
    float radius=(end-cut)/2f;
    strip.addRoundRect(leftEdge,cut,right,end,radius,radius,Path.Direction.CW);
    strip.addRoundRect(right+gap,cut,getWidth()+radius,end,dp(12),dp(12),Path.Direction.CW);
    Paint background=new Paint(Paint.ANTI_ALIAS_FLAG);background.setColor(0xfff4f5f7);canvas.drawPath(strip,background);
   }
   @Override public boolean dispatchTouchEvent(MotionEvent e){
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&e.getY()<top){post(Surface.this::leave);return false;}
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&e.getY()>=cut&&e.getY()<end){
     if(e.getX()<leftEdge||(e.getX()>=start&&e.getX()<right+gap))return true;
     post(Surface.this::leave);return false;
    }
    return super.dispatchTouchEvent(e);
   }
   @Override public boolean dispatchKeyEvent(KeyEvent e){
    if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)leave();return true;}
    return super.dispatchKeyEvent(e);
   }
  };
  page.setWillNotDraw(false);page.setClickable(true);page.setFocusableInTouchMode(true);
  LinearLayout screen=panel();screen.setPadding(0,0,0,0);
  screen.setBackgroundColor(0xfff4f5f7);
  WindowInsets win=root.getRootWindowInsets();
  int inset=win==null?0:Math.max(0,win.getSystemWindowInsetTop()-origin[1]);
  screen.setPadding(0,top==0?inset:0,0,hasNav?0:dp(24));
  ScrollView scroll=new ScrollView(a);scroll.addView(body);
  screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-1,Math.max(1,cut-top));area.topMargin=top;page.addView(screen,area);
  if(hasNav){
   badgeLayer.clear();tab.setVisibility(View.INVISIBLE);
   if(!neutralize())fallbackNav(slot);
   TextView active=new TextView(a);indicator=active;active.setText("▂▅▇\nInsights");active.setGravity(Gravity.CENTER);active.setTextSize(10);active.setSelected(true);
   active.setTextColor(0xffff0060);active.setBackground(fill(0xffffebf2,40));
   FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(slot.width(),slot.height());ap.leftMargin=slot.left;ap.topMargin=slot.top;page.addView(active,ap);
   View bottom=new View(a);bottom.setBackgroundColor(0xfff4f5f7);FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,Math.max(0,h-end));bp.topMargin=end;page.addView(bottom,bp);
  }
  root.addView(page,-1,-1);page.requestFocus();
  if(entering)enterInsights(body,indicator);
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
