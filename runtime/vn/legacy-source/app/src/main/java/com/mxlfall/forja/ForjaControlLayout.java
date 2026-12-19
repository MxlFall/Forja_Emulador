package com.mxlfall.forja;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Independent control positions in normalized usable-screen coordinates.
 * Editing intercepts game input. Save and cancel are separate operations.
 */
final class ForjaControlLayout extends FrameLayout {
    interface Selection { void changed(String label,int size,int opacity); }
    private static final String PREFIX="layout.v1.";
    private final SharedPreferences prefs;
    private Map<String,String> inherited=java.util.Collections.emptyMap();
    private boolean exclusive;
    private Map<String,String> beforeEdit=java.util.Collections.emptyMap();
    private final Map<View,Item> items=new LinkedHashMap<>();
    private final Paint outline=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Selection listener;
    private Item selected;
    private boolean editing;
    private boolean gameplayVisible=true,launchersVisible=true,menuOnly;
    private int pointer=-1;
    private float deltaX,deltaY;
    private int insetLeft,insetTop,insetRight,insetBottom;

    private static final class Item {
        final String id,label;
        final View view;
        final int width,height,edgeX,bottom;
        final boolean right;
        boolean launcher,enabled=true;
        int centerOffset,top;
        final int defaultSize,defaultOpacity;
        float x=-1f,y=-1f;
        int size=100,opacity=100;
        Item(String id,String label,View view,int width,int height,boolean right,int edgeX,int bottom,int defaultSize,int defaultOpacity){
            this.id=id;this.label=label;this.view=view;this.width=width;this.height=height;
            this.right=right;this.edgeX=edgeX;this.bottom=bottom;
            this.defaultSize=defaultSize;this.defaultOpacity=defaultOpacity;
        }
    }
    ForjaControlLayout(Context context,SharedPreferences prefs){
        super(context);
        this.prefs=prefs;
        if(prefs!=null)migrateToggle(prefs);
        setMotionEventSplittingEnabled(true);setClipChildren(false);
        setClipToPadding(false);setClickable(false);
        outline.setColor(0xffe0b85f);outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(dp(2));
    }
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private static float clamp(float n,float lo,float hi){return Math.max(lo,Math.min(hi,n));}
    private static float normalized(float n){return Float.isNaN(n)||Float.isInfinite(n)||n<0f?-1f:clamp(n,0f,1f);}
    void add(String id,String label,View view,int w,int h,boolean right,int edgeX,int bottom){
        add(id,label,view,w,h,right,edgeX,bottom,100,100);
    }
    void add(String id,String label,View view,int w,int h,boolean right,int edgeX,int bottom,int size,int opacity){
        if("forja".equals(id)){for(Item existing:items.values())if("forja".equals(existing.id))throw new IllegalArgumentException("Botão Forja duplicado.");}
        Item item=new Item(id,label,view,w,h,right,edgeX,bottom,(int)clamp(size,40,200),(int)clamp(opacity,10,100));
        items.put(view,item);
        addView(view,new FrameLayout.LayoutParams(dp(w),dp(h)));
        restore(item);updateVisibility(item);
    }
    void addLauncher(String id,String label,View view,int w,int h,int centerOffset,int top){
        add(id,label,view,w,h,false,0,0);
        Item item=items.get(view);item.launcher=true;item.centerOffset=centerOffset;item.top=top;
        if("forja".equals(id))view.setElevation(dp(2));
        updateVisibility(item);requestLayout();
    }
    void setControlEnabled(View view,boolean enabled){
        Item item=items.get(view);if(item==null)return;
        item.enabled=enabled||"forja".equals(item.id);updateVisibility(item);
    }
    boolean isControlEnabled(View view){Item item=items.get(view);return item!=null&&item.enabled;}
    boolean gameplayVisible(){return gameplayVisible;}
    private static void migrateToggle(SharedPreferences prefs){
        Map<String,?> old=prefs.getAll();
        Map<String,Object> migrated=ForjaProfileRules.collapseControlToggle(old);
        if(old.equals(migrated))return;
        SharedPreferences.Editor edit=prefs.edit();
        for(String key:old.keySet())if(!migrated.containsKey(key))edit.remove(key);
        for(Map.Entry<String,Object> entry:migrated.entrySet()){
            String key=entry.getKey();Object value=entry.getValue();
            if(java.util.Objects.equals(old.get(key),value))continue;
            if(value instanceof String)edit.putString(key,(String)value);
            else if(value instanceof Float)edit.putFloat(key,(Float)value);
            else if(value instanceof Integer)edit.putInt(key,(Integer)value);
            else if(value instanceof Long)edit.putLong(key,(Long)value);
            else if(value instanceof Boolean)edit.putBoolean(key,(Boolean)value);
        }
        edit.apply();
    }
    void showMenuLauncher(boolean show){if(menuOnly!=show){menuOnly=show;refreshVisibility();}}
    void showGameplay(boolean show){gameplayVisible=show;refreshVisibility();}
    void showLaunchers(boolean show){launchersVisible=show;refreshVisibility();}
    private void refreshVisibility(){for(Item item:items.values())updateVisibility(item);requestLayout();}
    private void updateVisibility(Item item){
        boolean show=item.enabled&&(editing||(menuOnly?launchersVisible&&"forja".equals(item.id):(item.launcher?launchersVisible:gameplayVisible)));
        item.view.setVisibility(show?VISIBLE:GONE);
    }
    private String value(String key){
        String base=inherited.get(key);
        if(!exclusive&&prefs!=null){
            Object local=prefs.getAll().get(key);
            if(local instanceof Number)return local.toString();
        }
        return base;
    }
    private float number(String key,float fallback){
        String v=value(key);
        if(v==null)return fallback;
        try{float n=Float.parseFloat(v);return Float.isNaN(n)||Float.isInfinite(n)?fallback:n;}
        catch(NumberFormatException e){return fallback;}
    }
    void removeControl(View view){
        if(editing)throw new IllegalStateException("Layout em edição");
        Item item=items.get(view);if(item!=null&&"forja".equals(item.id))return;
        if(items.remove(view)!=null){removeView(view);requestLayout();invalidate();}
    }
    private void restore(Item i){
        String p=PREFIX+i.id+".";
        i.x=normalized(number(p+"x",-1));i.y=normalized(number(p+"y",-1));
        i.size=(int)clamp(number(p+"size",i.defaultSize),40,200);
        i.opacity=(int)clamp(number(p+"opacity",i.defaultOpacity),10,100);
        appearance(i);
    }
    void useProfile(Map<String,String> settings,boolean exclusive){
        if(editing)throw new IllegalStateException("Layout em edição");
        this.inherited=new LinkedHashMap<>(settings);
        this.exclusive=exclusive;
        for(Item i:items.values())restore(i);
        requestLayout();invalidate();
    }
    Map<String,String> snapshot(){
        Map<String,String> values=new LinkedHashMap<>();
        for(Item i:items.values()){
            String p=PREFIX+i.id+".";
            values.put(p+"x",Float.toString(i.x));values.put(p+"y",Float.toString(i.y));
            values.put(p+"size",Integer.toString(i.size));values.put(p+"opacity",Integer.toString(i.opacity));
        }
        return values;
    }
    private void appearance(Item i){
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)i.view.getLayoutParams();
        lp.width=Math.max(1,dp(i.width*i.size/100f));lp.height=Math.max(1,dp(i.height*i.size/100f));
        i.view.setLayoutParams(lp);
        float minimum="forja".equals(i.id)?.45f:0f;
        i.view.setAlpha(editing?Math.max(.45f,i.opacity/100f):Math.max(minimum,i.opacity/100f));
    }
    void insets(int left,int top,int right,int bottom){
        insetLeft=left;insetTop=top;insetRight=right;insetBottom=bottom;requestLayout();
    }
    private int availableWidth(){return Math.max(1,getWidth()-insetLeft-insetRight);}
    private int availableHeight(){return Math.max(1,getHeight()-insetTop-insetBottom);}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int aw=availableWidth(),ah=availableHeight();
        for(Item i:items.values()){
            View v=i.view;if(v.getVisibility()==GONE)continue;
            int w=v.getMeasuredWidth(),h=v.getMeasuredHeight();
            float cx=i.x>=0?i.x*aw:i.launcher?aw/2f+dp(i.centerOffset):i.right?aw-dp(i.edgeX)-w/2f:dp(i.edgeX)+w/2f;
            float cy=i.y>=0?i.y*ah:i.launcher?dp(i.top)+h/2f:ah-dp(i.bottom)-h/2f;
            int x=insetLeft+Math.round(clamp(cx-w/2f,0f,Math.max(0,aw-w)));
            int y=insetTop+Math.round(clamp(cy-h/2f,0f,Math.max(0,ah-h)));
            v.layout(x,y,x+w,y+h);
        }
    }
    boolean isEditing(){return editing;}
    void begin(Selection listener){
        if(exclusive)return;
        beforeEdit=snapshot();this.listener=listener;editing=true;selected=null;pointer=-1;
        refreshVisibility();for(Item i:items.values())appearance(i);
        for(Item i:items.values())if(i.view.getVisibility()==VISIBLE){select(i);break;}
        invalidate();
    }
    void selectControl(String id){if(!editing)return;for(Item i:items.values())if(i.id.equals(id)&&i.view.getVisibility()==VISIBLE){select(i);return;}}
    private void select(Item i){
        selected=i;if(listener!=null)listener.changed(i.label,i.size,i.opacity);
        invalidate();
    }
    void size(int value){
        if(!editing||selected==null)return;
        selected.size=(int)clamp(value,40,200);appearance(selected);invalidate();
    }
    void opacity(int value){
        if(!editing||selected==null)return;
        selected.opacity=(int)clamp(value,10,100);appearance(selected);invalidate();
    }
    void defaults(){
        if(!editing)return;
        for(Item i:items.values()){i.x=i.y=-1f;i.size=i.defaultSize;i.opacity=i.defaultOpacity;appearance(i);}
        if(selected!=null)select(selected);requestLayout();
    }
    void finish(boolean save){
        if(!editing)return;
        if(save&&prefs!=null&&!exclusive){
            SharedPreferences.Editor e=prefs.edit();
            Map<String,String> after=snapshot();
            for(Map.Entry<String,String> entry:after.entrySet()){
                String k=entry.getKey(),v=entry.getValue();
                if(v.equals(beforeEdit.get(k)))continue;
                if(k.endsWith(".x")||k.endsWith(".y"))e.putFloat(k,Float.parseFloat(v));
                else e.putInt(k,Integer.parseInt(v));
            }
            e.apply();
        }
        beforeEdit=java.util.Collections.emptyMap();
        editing=false;pointer=-1;selected=null;listener=null;
        for(Item i:items.values())if(save)appearance(i);else restore(i);
        refreshVisibility();requestLayout();invalidate();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){return editing||super.onInterceptTouchEvent(e);}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!editing)return super.onTouchEvent(e);
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            pointer=e.getPointerId(0);
            ArrayList<Item> ordered=new ArrayList<>(items.values());
            for(int n=ordered.size()-1;n>=0;n--){
                Item i=ordered.get(n);View v=i.view;
                if(v.getVisibility()==VISIBLE&&e.getX()>=v.getLeft()&&e.getX()<=v.getRight()&&
                    e.getY()>=v.getTop()&&e.getY()<=v.getBottom()){
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                    select(i);deltaX=(v.getLeft()+v.getRight())/2f-e.getX();
                    deltaY=(v.getTop()+v.getBottom())/2f-e.getY();return true;
                }
            }
            pointer=-1;
        }else if(action==MotionEvent.ACTION_MOVE&&selected!=null&&pointer>=0){
            int index=e.findPointerIndex(pointer);
            if(index>=0){
                int aw=availableWidth(),ah=availableHeight();
                float hw=Math.min(aw/2f,selected.view.getWidth()/2f);
                float hh=Math.min(ah/2f,selected.view.getHeight()/2f);
                selected.x=clamp(e.getX(index)+deltaX-insetLeft,hw,aw-hw)/aw;
                selected.y=clamp(e.getY(index)+deltaY-insetTop,hh,ah-hh)/ah;
                requestLayout();invalidate();
            }
        }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||
            (action==MotionEvent.ACTION_POINTER_UP&&e.getPointerId(e.getActionIndex())==pointer)){pointer=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);}
        return true;
    }
    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        if(editing&&selected!=null&&selected.view.getVisibility()==VISIBLE){
            View v=selected.view;
            canvas.drawRect(v.getLeft(),v.getTop(),v.getRight(),v.getBottom(),outline);
        }
    }
}
