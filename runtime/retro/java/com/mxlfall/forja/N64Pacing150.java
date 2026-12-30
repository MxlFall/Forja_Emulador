package com.mxlfall.forja;

/** Deadlines in monotonic nanoseconds. Only presentation may be skipped. */
final class N64Pacing150 {
    static boolean readVideo(long now,long due,long lastDraw,long period){
        // At most one missed presentation at normal speed, even when the
        // emulator cannot catch up. Never suppress a first frame or resume.
        return due==0||lastDraw==0||now-due<=period/3||now-lastDraw>=period;
    }
    // Direct presentation does not stall for a GPU readback. Tolerate
    // moderate scheduling jitter, but retain frame relief on sustained lag.
    static boolean presentDirect(long now,long due,long lastDraw,long period){
        return now-due<=period/2||readVideo(now,due,lastDraw,period);
    }
    static long next(long start,long end,long due,long period){
        if(due==0)return start+period;
        // Discard accumulated delay after a stall without sleeping another
        // period. Retain one period of debt to relieve GPU pressure.
        return Math.max(due+period,end-period);
    }
}
