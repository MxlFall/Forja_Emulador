package com.mxlfall.forja;

import java.util.*;

public final class ForjaAdvance129Test {
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static final class Clock implements ForjaInputState.TimedCombos.Scheduler{
        final List<Runnable> queue=new ArrayList<>();
        int delay;boolean failed;
        public void post(Runnable r,int ms){if(failed)throw new IllegalStateException();queue.add(r);delay=ms;}
        public void remove(Runnable r){queue.remove(r);}
        void tick(){check(queue.size()==1,"one scheduled edge");queue.remove(0).run();}
    }
    public static void main(String[] args){
        for(int z:new int[]{54,90}){
            List<String> events=new ArrayList<>();List<Boolean> states=new ArrayList<>();
            ForjaInputState input=new ForjaInputState((k,d)->events.add(k+":"+d));
            Clock c=new Clock();boolean[] allowed={true};
            ForjaAdvance129[] ref=new ForjaAdvance129[1];
            ForjaAdvance129 a=ref[0]=new ForjaAdvance129(input,z,c,()->allowed[0],()->states.add(ref[0].active()));
            a.toggle();check(a.active()&&input.isPressed(z)&&c.delay==500,"start hold");
            Runnable stale=c.queue.get(0);a.toggle();
            check(!a.active()&&!input.isPressed(z)&&c.queue.isEmpty(),"second touch stops and releases immediately");
            check(events.equals(List.of(z+":true",z+":false"))&&states.equals(List.of(true,false)),"exact edges and visible state");
            a.toggle();stale.run();check(c.queue.size()==1&&input.isPressed(z),"cancelled callback cannot resume");
            c.tick();check(a.active()&&!input.isPressed(z)&&c.delay==100,"periodic release");
            c.tick();check(input.isPressed(z)&&c.delay==500,"repeat starts");
            input.replace("manual",z,13);a.stop();
            check(input.isPressed(z)&&input.isPressed(13)&&c.queue.isEmpty(),"manual Z and OK keep independent ownership");
            input.release("manual");check(!input.isPressed(z)&&!input.isPressed(13),"manual input releases");
            a.toggle();c.tick();a.toggle();check(!a.active()&&!input.isPressed(z)&&c.queue.isEmpty(),"stop during gap");
            a.toggle();allowed[0]=false;c.tick();check(!a.active()&&!input.isPressed(z)&&c.queue.isEmpty(),"menu/focus gate");
            a.toggle();check(!a.active()&&c.queue.isEmpty(),"blocked start");
            allowed[0]=true;c.failed=true;a.toggle();check(!a.active()&&!input.isPressed(z)&&c.queue.isEmpty(),"scheduler failure releases");
        }
        System.out.println("PASS RPG Maker RGSS/MV/MZ advance toggle, repeat, cancel and isolated inputs");
    }
}
