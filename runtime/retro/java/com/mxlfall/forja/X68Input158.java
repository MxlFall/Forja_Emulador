package com.mxlfall.forja;

import android.view.*;
import java.util.Arrays;

/** UI events are accumulated on the main thread. Only the core thread
 * calls flush, which consumes relative motion but preserves held keys. */
final class X68Input158 {
    private final boolean[] keys=new boolean[324];
    private int dx,dy,buttons;
    private float lastX,lastY;
    private boolean located;
    private static int code(KeyEvent event){
        int k=event.getKeyCode();
        if(k>=KeyEvent.KEYCODE_A&&k<=KeyEvent.KEYCODE_Z)return 'a'+k-KeyEvent.KEYCODE_A;
        if(k>=KeyEvent.KEYCODE_F1&&k<=KeyEvent.KEYCODE_F12)return 282+k-KeyEvent.KEYCODE_F1;
        switch(k){
            case KeyEvent.KEYCODE_DPAD_UP:return 273;
            case KeyEvent.KEYCODE_DPAD_DOWN:return 274;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return 275;
            case KeyEvent.KEYCODE_DPAD_LEFT:return 276;
            case KeyEvent.KEYCODE_INSERT:return 277;
            case KeyEvent.KEYCODE_MOVE_HOME:return 278;
            case KeyEvent.KEYCODE_MOVE_END:return 279;
            case KeyEvent.KEYCODE_PAGE_UP:return 280;
            case KeyEvent.KEYCODE_PAGE_DOWN:return 281;
            case KeyEvent.KEYCODE_CTRL_LEFT:return 306;
            case KeyEvent.KEYCODE_CTRL_RIGHT:return 305;
            case KeyEvent.KEYCODE_SHIFT_LEFT:return 304;
            case KeyEvent.KEYCODE_SHIFT_RIGHT:return 303;
            case KeyEvent.KEYCODE_ALT_LEFT:return 308;
            case KeyEvent.KEYCODE_ALT_RIGHT:return 307;
            case KeyEvent.KEYCODE_ENTER:return 13;
            case KeyEvent.KEYCODE_DEL:return 8;
            case KeyEvent.KEYCODE_FORWARD_DEL:return 127;
            case KeyEvent.KEYCODE_TAB:return 9;
            case KeyEvent.KEYCODE_ESCAPE:return 27;
            default:
                int c=event.getUnicodeChar(0);return c>=32&&c<127?c:0;
        }
    }
    synchronized boolean key(KeyEvent event){
        int n=code(event);if(n==0)return false;
        keys[n]=!event.isCanceled()&&event.getAction()==KeyEvent.ACTION_DOWN;
        return true;
    }
    synchronized boolean mouse(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_HOVER_EXIT){
            buttons=0;located=false;return true;
        }
        float x=e.getX(),y=e.getY();
        if(located&&action!=MotionEvent.ACTION_DOWN){
            dx+=Math.round(x-lastX);dy+=Math.round(y-lastY);
        }
        located=true;lastX=x;lastY=y;
        buttons=e.isFromSource(InputDevice.SOURCE_MOUSE)?e.getButtonState():
            action==MotionEvent.ACTION_UP?0:e.getPointerCount()>1?2:1;
        return true;
    }
    synchronized void clear(){
        dx=dy=buttons=0;located=false;Arrays.fill(keys,false);
    }
    synchronized void flush(){
        RetroNative.x68Input(keys,dx,dy,buttons);dx=dy=0;
    }
}
