package com.nokia.mid.ui;
import javax.microedition.lcdui.Graphics;

public final class DirectUtils {
    private DirectUtils(){}
    public static DirectGraphics getDirectGraphics(Graphics g){return new NokiaGraphics(g);}
    private static final class NokiaGraphics implements DirectGraphics {
        private final Graphics graphics;
        private int[] argb=new int[0];
        NokiaGraphics(Graphics g){if(g==null)throw new NullPointerException();graphics=g;}
        public void setARGBColor(int color){graphics.setARGB166(color);}
        public void drawPixels(short[] pixels,boolean alpha,int offset,int scan,int x,int y,
                               int w,int h,int transform,int format){
            if(w==0||h==0)return;
            int rot=transform&~(FLIP_HORIZONTAL|FLIP_VERTICAL);
            if(rot%90!=0||rot<0||rot>270||w<0||h<0||(long)w*h>4194304||
                (format!=4444&&format!=565&&format!=444))throw new IllegalArgumentException();
            int dw=rot%180==0?w:h,dh=rot%180==0?h:w;
            if(argb.length<w*h)argb=new int[w*h];
            for(int j=0;j<h;j++)for(int i=0;i<w;i++){
                int value=pixels[offset+j*scan+i]&65535;
                int color;
                if(format==565){
                    int r=value>>11,b=value&31,g=(value>>5)&63;
                    color=0xff000000|(r*255/31<<16)|(g*255/63<<8)|b*255/31;
                }else{
                    int a=alpha&&format==4444?value>>12:15;
                    color=(a<<24|((value>>8)&15)<<16|((value>>4)&15)<<8|value&15)*17;
                }
                int u=(transform&FLIP_HORIZONTAL)==0?i:w-1-i;
                int v=(transform&FLIP_VERTICAL)==0?j:h-1-j;
                int dest=rot==0?v*w+u:rot==90?(w-1-u)*h+v:rot==180?(h-1-v)*w+w-1-u:u*h+h-1-v;
                argb[dest]=color;
            }
            graphics.drawRGB(argb,0,dw,x,y,dw,dh,alpha&&format==4444);
        }
    }
}
