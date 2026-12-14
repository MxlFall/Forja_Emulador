package com.mxlfall.forja;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/** Drag only the title/handle. Sliders and save/cancel retain normal touch events. */
final class ForjaEditorDrag {
    private ForjaEditorDrag(){}
    static void attach(ViewGroup parent,View bar,View handle){
        handle.setContentDescription("Arrastar barra de edição");
        handle.setOnTouchListener(new View.OnTouchListener(){
            private int pointer=-1;
            private float startX,startY,barX,barY;
            private float clamp(float value,float max){return Math.max(0,Math.min(Math.max(0,max),value));}
            @Override public boolean onTouch(View v,MotionEvent event){
                int action=event.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){
                    pointer=event.getPointerId(0);
                    startX=event.getRawX();startY=event.getRawY();
                    barX=bar.getX();barY=bar.getY();
                    parent.requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                if(action==MotionEvent.ACTION_MOVE&&pointer>=0){
                    int index=event.findPointerIndex(pointer);
                    if(index>=0){
                        // getRawX/Y are for pointer 0 on Android 10 and earlier.
                        float rawX=event.getRawX()+event.getX(index)-event.getX();
                        float rawY=event.getRawY()+event.getY(index)-event.getY();
                        bar.setX(clamp(barX+rawX-startX,parent.getWidth()-bar.getWidth()));
                        bar.setY(clamp(barY+rawY-startY,parent.getHeight()-bar.getHeight()));
                    }
                }
                if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||
                    (action==MotionEvent.ACTION_POINTER_UP&&event.getPointerId(event.getActionIndex())==pointer)){
                    pointer=-1;parent.requestDisallowInterceptTouchEvent(false);
                }
                return true;
            }
        });
        parent.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
            @Override public void onLayoutChange(View view,int left,int top,int right,int bottom,int oldLeft,int oldTop,int oldRight,int oldBottom){
                if(bar.getParent()!=parent){parent.removeOnLayoutChangeListener(this);return;}
                bar.setX(Math.max(0,Math.min(Math.max(0,parent.getWidth()-bar.getWidth()),bar.getX())));
                bar.setY(Math.max(0,Math.min(Math.max(0,parent.getHeight()-bar.getHeight()),bar.getY())));
            }
        });
    }
}
