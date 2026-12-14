package com.mxlfall.forja;

import android.app.Activity;
import android.graphics.Color;
import android.view.*;
import android.widget.*;

/** Compact in-app keyboard, built only when opened; no Android IME/service. */
public final class ForjaCompactKeyboard extends LinearLayout {
    public interface Sink{void key(String value);}
    private final Activity host;
    private final ViewGroup parent;
    private final Sink sink;
    private final Runnable closed;
    private LinearLayout keys;
    private final android.content.SharedPreferences position;
    private final boolean medium;
    private View.OnLayoutChangeListener parentResize;
    private boolean caps=false,symbols=false,accents=false;
    private float downX,downY,startX,startY;
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    public ForjaCompactKeyboard(Activity activity,ViewGroup overlay,Sink target,Runnable onClose){
        this(activity,overlay,target,onClose,false,"shared");
    }
    public ForjaCompactKeyboard(Activity activity,ViewGroup overlay,Sink target,Runnable onClose,boolean medium,String scope){
        super(activity);host=activity;parent=overlay;sink=target;closed=onClose;this.medium=medium;
        position=activity.getSharedPreferences("forja-keyboard-position-"+scope,android.content.Context.MODE_PRIVATE);
        setOrientation(VERTICAL);setPadding(dp(3),dp(3),dp(3),dp(3));setBackgroundColor(0xf5222222);setElevation(dp(24));setClickable(true);setFocusable(false);
        LinearLayout header=row();
        TextView drag=new TextView(host);drag.setText("⋮⋮  Teclado Forja");drag.setTextSize(12);drag.setTextColor(0xffd7b66d);drag.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(drag,new LinearLayout.LayoutParams(0,dp(26),1));
        Button close=button("×");header.addView(close,new LinearLayout.LayoutParams(dp(32),dp(26)));close.setOnClickListener(v->dismiss());
        drag.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();startX=getX();startY=getY();return true;
                case MotionEvent.ACTION_MOVE:place(startX+e.getRawX()-downX,startY+e.getRawY()-downY);return true;
                case MotionEvent.ACTION_UP:savePosition();return true;
                case MotionEvent.ACTION_CANCEL:return true;
                default:return true;
            }
        });
        addView(header,new LinearLayout.LayoutParams(-1,-2));
        keys=new LinearLayout(host);keys.setOrientation(VERTICAL);addView(keys,new LinearLayout.LayoutParams(-1,-2));rebuild();
        int available=overlay.getWidth()>0?overlay.getWidth():getResources().getDisplayMetrics().widthPixels;
        int width=keyboardWidth(available);
        if(parent instanceof FrameLayout)parent.addView(this,new FrameLayout.LayoutParams(width,-2,Gravity.TOP|Gravity.LEFT));
        else if(parent instanceof RelativeLayout){RelativeLayout.LayoutParams p=new RelativeLayout.LayoutParams(width,-2);p.addRule(RelativeLayout.ALIGN_PARENT_TOP);p.addRule(RelativeLayout.ALIGN_PARENT_LEFT);parent.addView(this,p);}
        else parent.addView(this,new ViewGroup.LayoutParams(width,-2));
        bringToFront();
        addOnLayoutChangeListener(new OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
            if(getWidth()<=0||getHeight()<=0||parent.getWidth()<=0)return;
            removeOnLayoutChangeListener(this);restorePosition();bringToFront();
        }});
        parentResize=(view,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot)post(()->{
                if(getParent()!=parent)return;
                ViewGroup.LayoutParams params=getLayoutParams();
                int resizedWidth=keyboardWidth(parent.getWidth());
                if(parent.getWidth()>0&&params.width!=resizedWidth){
                    params.width=resizedWidth;
                    addOnLayoutChangeListener(new OnLayoutChangeListener(){
                        public void onLayoutChange(View v,int l2,int t2,int r2,int b2,int ol2,int ot2,int or2,int ob2){
                            removeOnLayoutChangeListener(this);
                            if(getParent()==parent)restorePosition();
                        }
                    });
                    setLayoutParams(params);
                }else restorePosition();
            });
        };
        parent.addOnLayoutChangeListener(parentResize);
        requestLayout();invalidate();
    }
    private int keyboardWidth(int available){return Math.max(1,Math.min(dp(medium?420:300),available-dp(10)));}
    private void restorePosition(){
        float x=position.getFloat("x",1f),y=position.getFloat("y",1f);
        if(Float.isNaN(x)||Float.isInfinite(x))x=1f;
        if(Float.isNaN(y)||Float.isInfinite(y))y=1f;
        place(x*Math.max(0,parent.getWidth()-getWidth()-dp(5)),y*Math.max(0,parent.getHeight()-getHeight()-dp(5)));
    }
    private void savePosition(){
        float w=parent.getWidth()-getWidth()-dp(5),h=parent.getHeight()-getHeight()-dp(5);
        android.content.SharedPreferences.Editor edit=position.edit();
        if(w>0)edit.putFloat("x",Math.max(0f,Math.min(1f,getX()/w)));
        if(h>0)edit.putFloat("y",Math.max(0f,Math.min(1f,getY()/h)));
        edit.apply();
    }
    private void place(float x,float y){
        setX(Math.max(0,Math.min(x,Math.max(0,parent.getWidth()-getWidth()))));
        setY(Math.max(0,Math.min(y,Math.max(0,parent.getHeight()-getHeight()))));
    }
    private LinearLayout row(){LinearLayout r=new LinearLayout(host);r.setGravity(Gravity.CENTER);return r;}
    private Button button(String text){
        Button b=new Button(host);b.setText(text);b.setTextSize(medium?14:12);b.setTextColor(0xffe8dfcd);b.setAllCaps(false);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);
        b.setBackgroundColor(0xff343434);b.setFocusable(false);return b;
    }
    private void key(LinearLayout line,String label,float weight,Runnable run){
        Button b=button(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(medium?34:29),weight);p.setMargins(dp(1),dp(1),dp(1),dp(1));line.addView(b,p);b.setOnClickListener(v->run.run());
    }
    private void letters(String text){
        LinearLayout line=row();keys.addView(line,new LinearLayout.LayoutParams(-1,-2));
        for(String raw:text.split(" ")){
            String label=caps?raw.toUpperCase(java.util.Locale.ROOT):raw;
            key(line,label,1,()->sink.key(label));
        }
    }
    private void rebuild(){
        keys.removeAllViews();
        if(accents){letters("á à â ã ä é ê è ë");letters("í ì î ï ó ô õ ò ö");letters("ú ù û ü ç ñ");}
        else if(symbols){letters("1 2 3 4 5 6 7 8 9 0");letters("! ? @ # $ % & * ( )");letters("- _ + = / : ; . , '");}
        else{letters("1 2 3 4 5 6 7 8 9 0");letters("q w e r t y u i o p");letters("a s d f g h j k l");letters("z x c v b n m");}
        LinearLayout tools=row();keys.addView(tools,new LinearLayout.LayoutParams(-1,-2));
        key(tools,"⇧",1,()->{caps=!caps;rebuild();});
        key(tools,accents?"ABC":"ÁÉÇ",1.3f,()->{accents=!accents;symbols=false;rebuild();});
        key(tools,symbols?"ABC":"123",1.2f,()->{symbols=!symbols;accents=false;rebuild();});
        key(tools,"Espaço",2,()->sink.key(" "));
        key(tools,"⌫",1,()->sink.key("\b"));
        key(tools,"OK",1,()->sink.key("\n"));
        post(()->place(getX(),getY()));
    }
    @Override protected void onDetachedFromWindow(){
        if(parentResize!=null){parent.removeOnLayoutChangeListener(parentResize);parentResize=null;}
        super.onDetachedFromWindow();
    }
    public void dismiss(){if(getParent()!=parent)return;parent.removeView(this);if(closed!=null)closed.run();}
}
