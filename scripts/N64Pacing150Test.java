package com.mxlfall.forja;

public final class N64Pacing150Test {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        for(long period:new long[]{16666667,20000000}){
            long now=period*100,due=0,last=0;
            check(N64Pacing150.presentDirect(now,now-period*2/5,now-1,period));
            check(!N64Pacing150.presentDirect(now,now-period,now-1,period));
            check(N64Pacing150.presentDirect(now,now-period,now-period,period));
            int copies=0;
            for(int i=0;i<180;i++){
                long start=now;
                boolean read=N64Pacing150.readVideo(start,due,last,period);
                if(i<60||i>122)check(read);
                now+=period/3;
                if(read){
                    now+=i>=60&&i<120?period:period/3;
                    last=now;
                    if(i>=60&&i<120)copies++;
                }
                due=N64Pacing150.next(start,now,due,period);
                now=Math.max(now,due);
            }
            check(copies>=30&&copies<60);
            long stalled=now+period*90;
            check(N64Pacing150.next(now,stalled,due,period)==stalled-period);
            check(N64Pacing150.readVideo(stalled,0,last,period));
        }
        System.out.println("PASS N64 presentation under load, recovery, pause and long stalls");
    }
}
