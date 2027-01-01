package com.mxlfall.forjaemulador;
public final class SmokeProgress164Test {
    static void reject(int phase,int passed,int orientation,long deadline){
        try{SmokeProgress164.require(phase,passed,orientation,deadline,1000);}
        catch(AssertionError expected){return;}
        throw new AssertionError("Invalid smoke state accepted");
    }
    public static void main(String[] args){
        int passed=0;
        for(int i=0;i<=14;i++){
            if(i>0&&i%2==0)passed=2*passed+1;
            SmokeProgress164.require(i,passed,1,121000,1000);
            SmokeProgress164.require(i,passed,2,1001,1000);
            reject(i,passed^1,1,1001);
        }
        reject(-1,0,1,1100);reject(15,127,1,1100);reject(14,0,1,1100);
        reject(1,0,0,1100);reject(3,1,1,1000);reject(5,3,1,121001);
        System.out.println("PASS smoke progress, missing checks, phase bounds, orientation and deadline");
    }
}
