package com.mxlfall.forja;

import java.util.function.BooleanSupplier;

/** Session-only fast advance for the existing RPG Maker Z command.
 * Hold long enough for native fast-forward, then release briefly for engines
 * which advance on a new press. A separate owner protects manual inputs. */
final class ForjaAdvance129 {
    private static final int HOLD=500,GAP=100;
    private final ForjaInputState input;
    private final int key;
    private final ForjaInputState.TimedCombos.Scheduler scheduler;
    private final BooleanSupplier allowed;
    private final Runnable changed;
    private final String owner="forja-advance:"+java.util.UUID.randomUUID();
    private boolean active,down;
    private Runnable pending;
    private long generation;
    ForjaAdvance129(ForjaInputState input,int key,ForjaInputState.TimedCombos.Scheduler scheduler,
                    BooleanSupplier allowed,Runnable changed){
        this.input=input;this.key=key;this.scheduler=scheduler;this.allowed=allowed;this.changed=changed;
    }
    boolean active(){return active;}
    void toggle(){
        if(active){stop();return;}
        if(!allowed.getAsBoolean())return;
        active=true;changed.run();
        step(++generation);
    }
    void stop(){
        if(!active)return;
        active=false;generation++;
        if(pending!=null){scheduler.remove(pending);pending=null;}
        down=false;input.release(owner);changed.run();
    }
    private void step(long token){
        if(!active||token!=generation)return;
        if(!allowed.getAsBoolean()){stop();return;}
        down=!down;
        if(down)input.replace(owner,key);else input.release(owner);
        pending=()->step(token);
        try{scheduler.post(pending,down?HOLD:GAP);}
        catch(RuntimeException unavailable){stop();}
    }
}
