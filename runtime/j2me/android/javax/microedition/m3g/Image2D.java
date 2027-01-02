package javax.microedition.m3g;
/** Mutable MIDP sprite texture. Keep ARGB converted between frames. */
public class Image2D {
    public static final int ALPHA=96,LUMINANCE=97,LUMINANCE_ALPHA=98,RGB=99,RGBA=100;
    final int width,height,format;
    final int[] pixels;
    public Image2D(int format,int w,int h){
        if(format<ALPHA||format>RGBA||w<=0||h<=0||(long)w*h>4194304)throw new IllegalArgumentException();
        this.format=format;width=w;height=h;pixels=new int[w*h];
    }
    public void set(int x,int y,int w,int h,byte[] data){
        if(x<0||y<0||w<=0||h<=0||x>width-w||y>height-h)throw new IllegalArgumentException();
        int bpp=Math.max(1,format-96);
        if(data.length<w*h*bpp)throw new IllegalArgumentException();
        int at=0;
        for(int row=y;row<y+h;row++)for(int col=x;col<x+w;col++){
            int a=255,r=255,g=255,b=255;
            if(format>=RGB){r=data[at++]&255;g=data[at++]&255;b=data[at++]&255;}
            else if(format!=ALPHA)r=g=b=data[at++]&255;
            if(format==ALPHA||format==LUMINANCE_ALPHA||format==RGBA)a=data[at++]&255;
            pixels[row*width+col]=a<<24|r<<16|g<<8|b;
        }
    }
}
