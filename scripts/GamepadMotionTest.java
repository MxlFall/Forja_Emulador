package com.mxlfall.forjaemulador;

public final class GamepadMotionTest {
    private static void equal(float actual,float expected){
        if(Math.abs(actual-expected)>0.00001f||!Float.isFinite(actual))throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args){
        equal(GamepadMotion.normalize(.04f,-1,1,.05f,false),0);
        equal(GamepadMotion.normalize(-2,-2,1,0,false),-1);
        equal(GamepadMotion.normalize(.5f,-2,1,0,false),.5f);
        equal(GamepadMotion.normalize(2,-1,1,0,false),1);
        equal(GamepadMotion.normalize(Float.NaN,-1,1,0,false),0);
        equal(GamepadMotion.normalize(1,0,0,0,true),0);
        equal(GamepadMotion.normalize(0,-1,1,0,true),.5f);
        equal(GamepadMotion.normalize(-1,-1,1,0,true),0);
        equal(GamepadMotion.normalize(1,-1,1,0,true),1);
        equal(GamepadMotion.normalize(1,Float.NaN,1,0,true),0);
        if(GamepadMotion.digital(0,0,0,0)!=0||GamepadMotion.digital(-1,1,1,0)!=25||GamepadMotion.digital(1,-1,0,1)!=38||GamepadMotion.digital(.5f,-.5f,.5f,.5f)!=0)throw new AssertionError("digital transitions");
        System.out.println("Gamepads: dead zone, asymmetric range, invalid values, triggers, digital directions and threshold.");
    }
}
