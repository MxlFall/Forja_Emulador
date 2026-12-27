package com.mxlfall.forja;
import java.util.*;
public final class RetroInputMap133Test {
    private static void equal(int[] expected,int[] actual){if(!Arrays.equals(expected,actual))throw new AssertionError(Arrays.toString(expected)+" != "+Arrays.toString(actual));}
    public static void main(String[] args){
        for(String system:List.of("nes","snes","n64","gb","gbc","gba","ps1","psp")){
            ForjaProfileRules.CommandEngine engine=ForjaProfileRules.consoleEngine(system);
            String[] ids=ForjaProfileRules.commandIds(engine);int[] codes=RetroInputMap133.codes(system);
            if(ids.length!=codes.length||ForjaProfileRules.commandLabels(engine).length!=codes.length||Arrays.stream(codes).distinct().count()!=codes.length)
                throw new AssertionError("Command contract "+system);
            for(int i=0;i<ids.length;i++)equal(new int[]{codes[i]},ForjaProfileRules.gameCommandCodes(engine,ids[i],codes));
            equal(new int[]{16,128},ForjaProfileRules.gameCommandCodes(engine,"up,right",codes));
            equal(new int[0],ForjaProfileRules.gameCommandCodes(engine,"up,not_a_command",codes));
            if(system.equals("gba")){equal(new int[]{1024},ForjaProfileRules.gameCommandCodes(engine,"l",codes));equal(new int[]{2048},ForjaProfileRules.gameCommandCodes(engine,"r",codes));}
            if(system.equals("ps1")){equal(new int[]{4096,8192},ForjaProfileRules.gameCommandCodes(engine,"l2,r2",codes));equal(new int[]{16384,32768},ForjaProfileRules.gameCommandCodes(engine,"l3,r3",codes));}
            if(system.equals("psp")){equal(new int[]{1,256,2,512,1024,2048},ForjaProfileRules.gameCommandCodes(engine,"a,b,x,y,l,r",codes));equal(new int[0],ForjaProfileRules.gameCommandCodes(engine,"l2",codes));}
            if(system.equals("n64"))equal(new int[]{512,256,1024,2048},ForjaProfileRules.gameCommandCodes(engine,"cu,cd,cl,cr",codes));
            System.out.println("PASS real staged profile projection / native masks: "+system);
        }
        try{RetroInputMap133.codes("unsupported");throw new AssertionError("Unknown system accepted");}catch(IllegalArgumentException expected){}
    }
}
