package com.mxlfall.forjaemulador;

/** Layout invariants in host pixels across orientations and saved keypad sizes. */
public final class Layout166Test {
    public static void main(String[] args){
        int count=0;
        for(int[] display:new int[][]{{320,456},{360,720},{360,800},{411,891},{540,540},{600,900},{720,1184}})
        for(int[] game:new int[][]{{240,320},{320,240},{176,220},{128,160},{360,640},{640,360}})
        for(float density:new float[]{1f,1.5f,2f,2.625f,3f,4f})
        for(int size=60;size<=120;size+=5)
        for(int rot=0;rot<2;rot++){
            int w=Math.round(density*display[rot]),h=Math.round(density*display[1-rot]);
            MidpLayout166 l=new MidpLayout166(w,h,density,size,game[0],game[1]);
            if(l.left<0||l.left+l.padWidth>l.right||l.right+l.padWidth>w||
               l.padY<l.top||l.padY+l.padHeight>h||l.screenX<0||l.screenY<l.top||
               l.screenX+l.screenWidth>w||l.screenY+l.screenHeight>h||
               l.screenWidth<=0||l.screenHeight<=0||l.top<=0||
               Math.abs(l.screenWidth*game[1]-l.screenHeight*game[0])>Math.max(game[0],game[1])||
               (l.padY<l.screenY+l.screenHeight&&(l.left+l.padWidth>l.screenX||l.screenX+l.screenWidth>l.right)))
                throw new AssertionError(w+"x"+h+" @"+density+" / "+size);
            count++;
        }
        System.out.println("PASS "+count+" layouts");
    }
}
