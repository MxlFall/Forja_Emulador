package com.mxlfall.forjaemulador;

/** Host pixels. Keep both key clusters outside the game and below the launchers. */
final class MidpLayout166 {
    final int top,padWidth,padHeight,padY,left,right,screenX,screenY,screenWidth,screenHeight;
    MidpLayout166(int w,int h,float density,int size,int gameWidth,int gameHeight){
        boolean wide=w>h;
        top=Math.min(h/5,Math.round(44*density));
        int gap=Math.min(Math.round(8*density),w/24);
        int available=h-top;
        int target=Math.round(45*density*size/100f);
        int col=Math.min(target*6/5,wide?(w-4*gap)/9:(w-3*gap)/6);
        int row=Math.min(target,wide?(available-2*gap)/4:(available*36/100-gap)/4);
        padWidth=Math.max(3,3*col);
        padHeight=Math.max(4,4*row);
        padY=h-padHeight-gap;
        int sw,sh;
        if(wide){
            left=gap;right=w-gap-padWidth;
            sw=w-2*(padWidth+2*gap);sh=available;
        }else{
            left=(w-2*padWidth-gap)/2;right=left+padWidth+gap;
            sw=w;sh=padY-top-gap;
        }
        float scale=Math.min((float)sw/gameWidth,(float)sh/gameHeight);
        screenWidth=Math.max(1,Math.round(scale*gameWidth));
        screenHeight=Math.max(1,Math.round(scale*gameHeight));
        screenX=(w-screenWidth)/2;screenY=top+(sh-screenHeight)/2;
    }
}
