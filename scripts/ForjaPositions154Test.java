package com.mxlfall.forja;

import com.mxlfall.forja.ForjaPositions154.Box;
import java.util.*;

public final class ForjaPositions154Test {
    public static void main(String[] args){
        for(int[] screen:new int[][]{{640,280},{480,270},{320,568},{800,360},{1024,768}})
            for(String system:new String[]{"psp","ps1","n64","snes","gba","gb","gbc","nes","vn","rpgm"})
                test(system,screen[0],screen[1]);
        System.out.println("PASS 50 control layouts");
    }
    static void test(String system,int w,int h){
        Map<String,Box> keys=new LinkedHashMap<>();
        boolean pc=system.equals("vn")||system.equals("rpgm");
        String ids="forja capture left right up down ";
        if(pc)ids+="ok advance back menu hide";
        else{
            ids+="a b start ";
            if(!system.equals("n64"))ids+="select ";
            if(system.startsWith("ps")||system.equals("snes"))ids+="x y ";
            if(system.equals("ps1"))ids+="l2 r2 l3 r3 ";
            if(system.equals("n64"))ids+="cu cd cl cr z ";
            if(system.equals("psp")||system.equals("n64"))ids+="stick ";
            if(!Arrays.asList("gb","gbc","nes").contains(system))ids+="l r ";
        }
        for(String id:ids.split(" ")){
            boolean bar=id.matches("forja|capture|select|start|[lr][23]?|z|advance|menu|hide|back");
            int size=id.equals("stick")?87:pc?29:42;
            int x=w-54,y=h-54;
            if(id.equals("a"))x-=42;
            if(id.equals("b"))y-=42;
            if(id.equals("x")){x-=84;y-=42;}
            if(id.equals("y")){x-=42;y-=84;}
            keys.put(id,new Box(id,bar?54:size,bar?26:size,x,y,false));
        }
        new ForjaPositions154(w,h,1,keys).arrange();
        for(Box a:keys.values()){
            if(a.x<0||a.y<0||a.x+a.w>w||a.y+a.h>h)throw new AssertionError(a.id);
            for(Box b:keys.values())if(a!=b&&a.intersects(b,2))
                throw new AssertionError(system+" "+w+" "+a.id+" / "+b.id);
        }
        if(keys.get("capture").x+54>=w/2||keys.get("forja").x<=w/2||keys.get("forja").y>10)throw new AssertionError();
        if(!pc&&(keys.get("start").y<h-35||keys.containsKey("select")&&keys.get("select").x>=keys.get("start").x))throw new AssertionError();
        for(String side:new String[]{"l","r"})if(keys.containsKey(side+"2")&&keys.get(side+"2").y>=keys.get(side).y)throw new AssertionError();
    }
}
