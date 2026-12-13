package com.mxlfall.forjaemulador;

import android.content.Context;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.webkit.WebView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.TreeMap;

/** Translates Android gamepad events into the standard gamepad representation used by the original UI. */
final class NativeGamepads implements InputManager.InputDeviceListener {
    private final InputManager manager;
    private final WebView web;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final TreeMap<Integer,Pad> pads=new TreeMap<>();
    private boolean active,queued;
    private final Runnable pendingMotion=()->{queued=false;if(active)publish();};
    private static final class Pad {
        final InputDevice device;
        final boolean[] keys=new boolean[17];
        final float[] axes=new float[4];
        float hatX,hatY,left,right;
        Pad(InputDevice device){this.device=device;}
    }
    NativeGamepads(Context context,WebView web){
        this.web=web;manager=(InputManager)context.getSystemService(Context.INPUT_SERVICE);
        if(manager!=null)manager.registerInputDeviceListener(this,handler);
    }
    private static boolean supports(InputDevice d){
        return d!=null&&!d.isVirtual()&&((d.getSources()&InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD||(d.getSources()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK);
    }
    private Pad pad(int id){
        InputDevice d=InputDevice.getDevice(id);
        if(!supports(d))return null;
        Pad p=pads.get(id);
        if(p==null){p=new Pad(d);pads.put(id,p);}
        return p;
    }
    private void refresh(){
        pads.keySet().removeIf(id->!supports(InputDevice.getDevice(id)));
        for(int id:InputDevice.getDeviceIds())pad(id);
    }
    void resume(){if(active)return;active=true;refresh();publish();}
    void pause(){if(!active)return;active=false;handler.removeCallbacks(pendingMotion);queued=false;for(Pad p:pads.values()){Arrays.fill(p.keys,false);Arrays.fill(p.axes,0);p.hatX=p.hatY=p.left=p.right=0;}publish();}
    void close(){active=false;handler.removeCallbacksAndMessages(null);if(manager!=null)manager.unregisterInputDeviceListener(this);pads.clear();}
    @Override public void onInputDeviceAdded(int id){if(active){pad(id);schedule();}}
    @Override public void onInputDeviceRemoved(int id){pads.remove(id);schedule();}
    @Override public void onInputDeviceChanged(int id){pads.remove(id);if(active){pad(id);schedule();}}
    private static int button(int key){
        switch(key){
            case KeyEvent.KEYCODE_BUTTON_A:return 0;
            case KeyEvent.KEYCODE_BUTTON_B:return 1;
            case KeyEvent.KEYCODE_BUTTON_X:return 2;
            case KeyEvent.KEYCODE_BUTTON_Y:return 3;
            case KeyEvent.KEYCODE_BUTTON_L1:return 4;
            case KeyEvent.KEYCODE_BUTTON_R1:return 5;
            case KeyEvent.KEYCODE_BUTTON_L2:return 6;
            case KeyEvent.KEYCODE_BUTTON_R2:return 7;
            case KeyEvent.KEYCODE_BUTTON_SELECT:return 8;
            case KeyEvent.KEYCODE_BUTTON_START:return 9;
            case KeyEvent.KEYCODE_BUTTON_THUMBL:return 10;
            case KeyEvent.KEYCODE_BUTTON_THUMBR:return 11;
            case KeyEvent.KEYCODE_DPAD_UP:return 12;
            case KeyEvent.KEYCODE_DPAD_DOWN:return 13;
            case KeyEvent.KEYCODE_DPAD_LEFT:return 14;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return 15;
            case KeyEvent.KEYCODE_BUTTON_MODE:return 16;
            default:return -1;
        }
    }
    boolean key(KeyEvent event){
        if(!active||!supports(event.getDevice()))return false;
        int index=button(event.getKeyCode());
        if(index<0||event.getAction()!=KeyEvent.ACTION_DOWN&&event.getAction()!=KeyEvent.ACTION_UP)return false;
        Pad p=pad(event.getDeviceId());if(p==null)return false;
        boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(p.keys[index]!=down){p.keys[index]=down;publish();}
        return true;
    }
    private static float axis(MotionEvent e,InputDevice device,int axis,boolean trigger){
        InputDevice.MotionRange r=device.getMotionRange(axis,e.getSource());
        if(r==null)return 0;
        float raw=e.getAxisValue(axis),min=r.getMin(),max=r.getMax();
        return GamepadMotion.normalize(raw,min,max,r.getFlat(),trigger);
    }
    boolean motion(MotionEvent event){
        if(!active||event.getAction()!=MotionEvent.ACTION_MOVE||(event.getSource()&InputDevice.SOURCE_JOYSTICK)!=InputDevice.SOURCE_JOYSTICK||!supports(event.getDevice()))return false;
        Pad p=pad(event.getDeviceId());if(p==null)return false;
        InputDevice device=event.getDevice();if(device==null)return false;
        int beforeDigital=GamepadMotion.digital(p.hatX,p.hatY,p.left,p.right);
        float oldX=p.axes[0],oldY=p.axes[1],oldZ=p.axes[2],oldR=p.axes[3];
        float oldHatX=p.hatX,oldHatY=p.hatY,oldLeft=p.left,oldRight=p.right;
        p.axes[0]=axis(event,device,MotionEvent.AXIS_X,false);p.axes[1]=axis(event,device,MotionEvent.AXIS_Y,false);
        p.axes[2]=axis(event,device,device.getMotionRange(MotionEvent.AXIS_Z,event.getSource())!=null?MotionEvent.AXIS_Z:MotionEvent.AXIS_RX,false);
        p.axes[3]=axis(event,device,device.getMotionRange(MotionEvent.AXIS_RZ,event.getSource())!=null?MotionEvent.AXIS_RZ:MotionEvent.AXIS_RY,false);
        p.hatX=axis(event,device,MotionEvent.AXIS_HAT_X,false);p.hatY=axis(event,device,MotionEvent.AXIS_HAT_Y,false);
        p.left=Math.max(axis(event,device,MotionEvent.AXIS_LTRIGGER,true),axis(event,device,MotionEvent.AXIS_BRAKE,true));
        p.right=Math.max(axis(event,device,MotionEvent.AXIS_RTRIGGER,true),axis(event,device,MotionEvent.AXIS_GAS,true));
        int afterDigital=GamepadMotion.digital(p.hatX,p.hatY,p.left,p.right);
        if(beforeDigital!=afterDigital){
            handler.removeCallbacks(pendingMotion);queued=false;publish();
        }else if(oldX!=p.axes[0]||oldY!=p.axes[1]||oldZ!=p.axes[2]||oldR!=p.axes[3]||
                 oldHatX!=p.hatX||oldHatY!=p.hatY||oldLeft!=p.left||oldRight!=p.right)schedule();
        return true;
    }
    private void schedule(){if(!active||queued)return;queued=true;handler.postDelayed(pendingMotion,32);}
    void publish(){
        JSONArray result=new JSONArray();
        if(active)for(Pad p:pads.values()){
            try{
                JSONArray buttons=new JSONArray(),axes=new JSONArray();
                for(int i=0;i<17;i++){
                    float value=p.keys[i]?1:0;
                    if(i==6)value=Math.max(value,p.left);if(i==7)value=Math.max(value,p.right);
                    if(i==12&&p.hatY<-.5f||i==13&&p.hatY>.5f||i==14&&p.hatX<-.5f||i==15&&p.hatX>.5f)value=1;
                    buttons.put(new JSONObject().put("pressed",value>.5f).put("value",value));
                }
                for(float v:p.axes)axes.put(v);
                result.put(new JSONObject().put("index",p.device.getId()).put("id",p.device.getName()).put("descriptor",p.device.getDescriptor()).put("connected",true).put("buttons",buttons).put("axes",axes));
            }catch(Exception ignored){}
        }
        web.evaluateJavascript("window.ForjaNativePads69 && window.ForjaNativePads69("+result.toString()+")",null);
    }
}
