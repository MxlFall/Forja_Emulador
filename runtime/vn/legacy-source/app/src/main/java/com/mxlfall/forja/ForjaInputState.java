package com.mxlfall.forja;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Engine-independent digital input ownership. All calls belong on the UI thread.
 * Each physical key, axis direction or touch pointer owns its own source id.
 * Multiple sources can hold the same engine key without prematurely releasing it.
 */
public final class ForjaInputState {
    public interface Sink { void key(int code, boolean down); }
    private final Sink sink;
    private final Map<String, Set<Integer>> bySource = new HashMap<>();
    private final Map<Integer, Integer> counts = new HashMap<>();

    public ForjaInputState(Sink sink) {
        if (sink == null) throw new IllegalArgumentException("sink");
        this.sink = sink;
    }

    public void replace(String source, int... keys) {
        if (source == null || source.isEmpty()) throw new IllegalArgumentException("source");
        Set<Integer> next = new HashSet<>();
        for (int key : keys) {
            if (key < 0) throw new IllegalArgumentException("key");
            next.add(key);
        }
        Set<Integer> old = bySource.get(source);
        if (old == null) old = java.util.Collections.emptySet();
        // Update ownership first, so each transition is emitted only once.
        Set<Integer> ups = new java.util.TreeSet<>();
        Set<Integer> downs = new java.util.TreeSet<>();
        for (int key : old) {
            if (next.contains(key)) continue;
            int n = counts.get(key) - 1;
            if (n == 0) { counts.remove(key); ups.add(key); }
            else counts.put(key, n);
        }
        for (int key : next) {
            if (old.contains(key)) continue;
            Integer count = counts.get(key);
            int n = count == null ? 0 : count;
            counts.put(key, n + 1);
            if (n == 0) downs.add(key);
        }
        if (next.isEmpty()) bySource.remove(source);
        else bySource.put(source, next);
        for (int key : ups) sink.key(key, false);
        for (int key : downs) sink.key(key, true);
    }

    public void release(String source) { replace(source); }

    /** Prefix must include its delimiter, e.g. "device:12:". */
    public void releasePrefix(String prefix) {
        if (prefix == null || prefix.isEmpty()) throw new IllegalArgumentException("prefix");
        for (String source : new HashSet<>(bySource.keySet()))
            if (source.startsWith(prefix)) release(source);
    }

    public void releaseAll() {
        Set<Integer> keys = new java.util.TreeSet<>(counts.keySet());
        bySource.clear();
        counts.clear();
        for (int key : keys) sink.key(key, false);
    }

    public boolean isPressed(int key) { return counts.containsKey(key); }

    /** Engine-independent timed sequence executor. Adapter supplies a UI-thread
     * scheduler (or a frame-synchronized scheduler) and owns its lifecycle.
     * It must cancel on pause, profile change, device removal or exit BEFORE
     * releasing all engine input. No global input releases are done here.
     */
    public static final class TimedCombos {
        public interface Scheduler {
            void post(Runnable task,int delayMs);
            void remove(Runnable task);
        }
        private final ForjaInputState input;
        private final Scheduler scheduler;
        private final Map<String,Run> active=new HashMap<>();
        private final String owner=java.util.UUID.randomUUID().toString();
        private long serial;
        public TimedCombos(ForjaInputState input,Scheduler scheduler){
            if(input==null||scheduler==null)throw new IllegalArgumentException("Missing timed input");
            this.input=input;this.scheduler=scheduler;
        }
        private final class Run {
            final String trigger,source;
            final int[][] steps;
            final int[] holds,gaps;
            int index;
            Runnable pending;
            Run(String trigger,int[][] steps,int[] holds,int[] gaps){
                this.trigger=trigger;this.source="timed-combo:"+owner+":"+(++serial)+":";
                this.steps=steps;this.holds=holds;this.gaps=gaps;
            }
        }
        public boolean isRunning(String trigger){return active.containsKey(trigger);}
        /** A press while this trigger is already executing is ignored. */
        public boolean start(String trigger,int[][] commands,int[] holds,int[] gaps){
            if(trigger==null||trigger.isEmpty()||trigger.length()>1024||active.containsKey(trigger)||active.size()>=8||
                commands==null||holds==null||gaps==null||commands.length<1||commands.length>16||
                commands.length!=holds.length||commands.length!=gaps.length)return false;
            int[][] copy=new int[commands.length][];
            int total=0;
            for(int i=0;i<commands.length;i++){
                if(commands[i]==null||commands[i].length<1||holds[i]<16||holds[i]>2000||gaps[i]<0||gaps[i]>2000)return false;
                total+=commands[i].length;if(total>32)return false;
                Set<Integer> distinct=new HashSet<>();
                for(int key:commands[i])if(key<0||!distinct.add(key))return false;
                copy[i]=commands[i].clone();
            }
            Run run=new Run(trigger,copy,holds.clone(),gaps.clone());
            active.put(trigger,run);press(run);return true;
        }
        private boolean live(Run run){return active.get(run.trigger)==run;}
        private void later(Run run,int delay,Runnable next){
            if(!live(run))return;
            Runnable callback=()->{
                if(!live(run))return;
                run.pending=null;next.run();
            };
            run.pending=callback;
            try{scheduler.post(callback,delay);}
            catch(RuntimeException error){cancel(run.trigger);throw error;}
        }
        private void press(Run run){
            if(!live(run))return;
            try{input.replace(run.source,run.steps[run.index]);}
            catch(RuntimeException error){cancel(run.trigger);throw error;}
            later(run,run.holds[run.index],()->{
                input.release(run.source);
                if(!live(run))return;
                int gap=run.gaps[run.index];
                run.index++;
                if(run.index==run.steps.length){
                    // Even the last gap is respected before another activation.
                    if(gap==0)active.remove(run.trigger);
                    else later(run,gap,()->active.remove(run.trigger));
                }else later(run,gap,()->press(run));
            });
        }
        public void cancel(String trigger){
            Run run=active.remove(trigger);
            if(run==null)return;
            try{if(run.pending!=null)scheduler.remove(run.pending);}
            finally{run.pending=null;input.release(run.source);}
        }
        public void cancelPrefix(String prefix){
            if(prefix==null||prefix.isEmpty())throw new IllegalArgumentException("prefix");
            for(String trigger:new HashSet<>(active.keySet()))if(trigger.startsWith(prefix))cancel(trigger);
        }
        public void cancelAll(){for(String trigger:new HashSet<>(active.keySet()))cancel(trigger);}
    }

    /** Radial deadzone with rescaling and unit-circle clamping. */
    public static float[] stick(float x, float y, float deadzone) {
        if (Float.isNaN(x) || Float.isInfinite(x) || Float.isNaN(y) || Float.isInfinite(y) ||
            Float.isNaN(deadzone) || Float.isInfinite(deadzone) || deadzone < 0f || deadzone >= 1f)
            return new float[]{0f, 0f};
        double length = Math.hypot(x, y);
        if (length <= deadzone) return new float[]{0f, 0f};
        double magnitude = (Math.min(1d, length) - deadzone) / (1d - deadzone);
        return new float[]{(float)(x / length * magnitude), (float)(y / length * magnitude)};
    }
}
