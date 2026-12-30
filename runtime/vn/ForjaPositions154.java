package com.mxlfall.forja;

import java.util.*;

/** Coordinates in pixels relative to the usable area. Explicit edits take precedence. */
final class ForjaPositions154 {
    static final class Box {
        final String id;
        final int w,h;
        final boolean edited;
        int x,y;
        Box(String id,int w,int h,int x,int y,boolean edited){
            this.id=id;this.w=w;this.h=h;this.x=x;this.y=y;this.edited=edited;
        }
        boolean intersects(Box b,int gap){
            return x<b.x+b.w+gap && b.x<x+w+gap && y<b.y+b.h+gap && b.y<y+h+gap;
        }
        int priority(){
            if(edited)return 0;
            switch(id){
                case "forja":case "capture":case "start":case "select":return 1;
                case "l2":case "r2":case "l":case "r":return 2;
                case "left":case "up":case "right":case "down":
                case "a":case "b":case "x":case "y":case "cu":case "cd":case "cl":case "cr":return 3;
                case "stick":return 4;
                default:return 5;
            }
        }
    }
    private final int width,height,gap,edge;
    private final Map<String,Box> keys;
    private final List<Box> placed=new ArrayList<>();
    ForjaPositions154(int width,int height,float density,Map<String,Box> keys){
        this.width=width;this.height=height;this.keys=keys;
        gap=Math.max(1,Math.round(3*density));edge=Math.round(8*density);
    }
    void arrange(){
        List<Box> order=new ArrayList<>(keys.values());
        order.sort(Comparator.comparingInt(Box::priority));
        for(Box b:order){
            if(!b.edited)anchor(b);
            b.x=limit(b.x,width-b.w);b.y=limit(b.y,height-b.h);
            if(!b.edited&&!clear(b))nearest(b);
            placed.add(b);
        }
    }
    private void anchor(Box b){
        int step=b.w+gap, bottom=height-edge-b.h;
        switch(b.id){
            case "forja":case "capture":
                b.x=width/2+(b.id.equals("forja")?gap:-gap-b.w);b.y=edge;break;
            case "start":case "select":
                b.x=keys.containsKey("start")&&keys.containsKey("select")
                    ?width/2+(b.id.equals("start")?gap:-gap-b.w):(width-b.w)/2;
                b.y=bottom;break;
            case "l":case "r":case "l2":case "r2":case "z":
                boolean right=b.id.startsWith("r");
                b.x=right?width-edge-b.w:edge;b.y=edge;
                Box upper=keys.get(b.id.equals("z")?"l":b.id+"2");
                if(upper!=null)b.y+=upper.h+gap;
                break;
            case "left":case "right":case "up":case "down":
                b.x=edge+(b.id.equals("left")?0:b.id.equals("right")?2:1)*step;
                b.y=bottom-(b.id.equals("up")?2:b.id.equals("down")?0:1)*step;break;
            case "stick":
                b.x=edge;b.y=bottom;
                Box pad=keys.get("right");
                if(pad!=null){
                    int side=edge+3*(pad.w+gap);
                    if(side+b.w<=width/2-gap){b.x=side;b.y-=pad.h/2;}
                    else b.y-=3*(pad.h+gap);
                }
                break;
            case "ok":b.x=width-edge-b.w;b.y=bottom;break;
            case "advance":case "back":case "menu":case "hide":
                int row=b.id.equals("advance")?0:b.id.equals("back")?1:b.id.equals("menu")?2:3;
                b.x=width-edge-b.w-(keys.containsKey("ok")?keys.get("ok").w+gap:0);
                b.y=bottom-row*(b.h+gap);break;
            // Cartridge face buttons already carry system-specific offsets.
            case "a":case "b":case "x":case "y":case "cu":case "cd":case "cl":case "cr":
                if(keys.containsKey("cu")){
                    int col=b.id.equals("cl")?2:b.id.equals("cr")||b.id.equals("a")?0:1;
                    int line=b.id.equals("cu")?3:b.id.equals("cd")?1:b.id.startsWith("c")?2:0;
                    b.x=width-edge-b.w-col*step;b.y=bottom-line*step;
                }
                break;
        }
    }
    private static int limit(int n,int max){return Math.max(0,Math.min(n,max));}
    private boolean clear(Box b){
        for(Box other:placed)if(b.intersects(other,gap))return false;
        return true;
    }
    // The nearest free rectangle starts on an edge or the preferred coordinate.
    private void nearest(Box b){
        int ox=b.x,oy=b.y,bx=ox,by=oy;
        int[] xs=new int[3+placed.size()*2],ys=new int[xs.length];
        xs[0]=ox;ys[0]=oy;xs[1]=width-b.w;ys[1]=height-b.h;
        int n=3;
        for(Box o:placed){
            xs[n]=o.x-b.w-gap;ys[n++]=o.y-b.h-gap;
            xs[n]=o.x+o.w+gap;ys[n++]=o.y+o.h+gap;
        }
        long best=Long.MAX_VALUE;
        for(int x:xs)for(int y:ys){
            if(x<0||y<0||x+b.w>width||y+b.h>height)continue;
            long dx=x-ox,dy=y-oy,d=dx*dx+dy*dy;
            if(d>=best)continue;
            b.x=x;b.y=y;
            if(clear(b)){best=d;bx=x;by=y;}
        }
        b.x=bx;b.y=by;
    }
}
