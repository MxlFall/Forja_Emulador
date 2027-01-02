package javax.microedition.lcdui;
import android.graphics.*;

/** MIDP integer coordinates. The clip can be enlarged again after setClip. */
public final class Graphics {
    public static final int HCENTER=1,VCENTER=2,LEFT=4,RIGHT=8,TOP=16,BOTTOM=32,BASELINE=64;
    private final android.graphics.Canvas c;
    private final Paint p=new Paint();
    private final Rect src=new Rect(),dst=new Rect();
    private final Path path=new Path();
    private Font font=Font.getDefaultFont();
    private int tx,ty;
    Graphics(Bitmap b){c=new android.graphics.Canvas(b);c.save();}
    public void setColor(int rgb){p.setColor(rgb|0xff000000);}
    public void setColor(int r,int g,int b){setColor(Color.rgb(r,g,b));}
    public void setARGB166(int color){p.setColor(color);}
    public void fillRoundRect(int x,int y,int w,int h,int aw,int ah){
        if(w>0&&h>0)c.drawRoundRect(x,y,x+w,y+h,Math.max(0,aw)/2f,Math.max(0,ah)/2f,p);
    }
    public void drawRoundRect(int x,int y,int w,int h,int aw,int ah){
        if(w<0||h<0)return;
        p.setStyle(Paint.Style.STROKE);
        try{c.drawRoundRect(x+.5f,y+.5f,x+w+.5f,y+h+.5f,Math.max(0,aw)/2f,Math.max(0,ah)/2f,p);}
        finally{p.setStyle(Paint.Style.FILL);}
    }
    public int getColor(){return p.getColor()&0xffffff;}
    public int getDisplayColor(int rgb){return rgb&0xffffff;}
    public void setFont(Font f){font=f==null?Font.getDefaultFont():f;}
    public Font getFont(){return font;}
    public int getTranslateX(){return tx;}
    public int getTranslateY(){return ty;}
    public void translate(int x,int y){tx+=x;ty+=y;c.translate(x,y);}
    public void setClip(int x,int y,int w,int h){
        c.restore();c.save();c.translate(tx,ty);clipRect(x,y,w,h);
    }
    public void clipRect(int x,int y,int w,int h){c.clipRect(x,y,x+w,y+h);}
    public int getClipX(){c.getClipBounds(src);return src.left;}
    public int getClipY(){c.getClipBounds(src);return src.top;}
    public int getClipWidth(){c.getClipBounds(src);return src.width();}
    public int getClipHeight(){c.getClipBounds(src);return src.height();}
    public void fillRect(int x,int y,int w,int h){if(w>0&&h>0)c.drawRect(x,y,x+w,y+h,p);}
    public void drawRect(int x,int y,int w,int h){
        p.setStyle(Paint.Style.STROKE);c.drawRect(x+.5f,y+.5f,x+w+.5f,y+h+.5f,p);p.setStyle(Paint.Style.FILL);
    }
    public void drawLine(int x,int y,int u,int v){c.drawLine(x+.5f,y+.5f,u+.5f,v+.5f,p);c.drawPoint(u,v,p);}
    public void fillTriangle(int a,int b,int d,int e,int f,int g){
        path.rewind();path.moveTo(a,b);path.lineTo(d,e);path.lineTo(f,g);path.close();c.drawPath(path,p);
    }
    public void drawArc(int x,int y,int w,int h,int start,int sweep){
        p.setStyle(Paint.Style.STROKE);c.drawArc(x,y,x+w,y+h,-start,-sweep,false,p);p.setStyle(Paint.Style.FILL);
    }
    public void fillArc(int x,int y,int w,int h,int start,int sweep){c.drawArc(x,y,x+w,y+h,-start,-sweep,true,p);}
    private int left(int x,int w,int a){return (a&RIGHT)!=0?x-w:(a&HCENTER)!=0?x-w/2:x;}
    private int top(int y,int h,int a){return (a&BOTTOM)!=0?y-h:(a&VCENTER)!=0?y-h/2:y;}
    public void drawString(String s,int x,int y,int a){
        Paint text=new Paint(font.paint);text.setColor(p.getColor());
        c.drawText(s,left(x,font.stringWidth(s),a),(a&BASELINE)!=0?y:top(y,font.getHeight(),a)+font.getBaselinePosition(),text);
    }
    public void drawChar(char ch,int x,int y,int a){drawString(String.valueOf(ch),x,y,a);}
    public void drawChars(char[] ch,int off,int len,int x,int y,int a){drawString(new String(ch,off,len),x,y,a);}
    public void drawSubstring(String s,int off,int len,int x,int y,int a){drawString(s.substring(off,off+len),x,y,a);}
    public void drawRGB(int[] data,int off,int stride,int x,int y,int w,int h,boolean alpha){
        if(w>0&&h>0)c.drawBitmap(data,off,stride,x,y,w,h,alpha,null);
    }
    // Draw a scaled orthographic overlay without allocating a viewport-sized bitmap.
    public void overlay166(int[] data,int sw,int sh,int x,int y,int w,int h,int blend){
        Paint paint=new Paint();
        if(blend==65)paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        else if(blend==66||blend==67)paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
        else if(blend==68)paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        if(sw==1&&sh==1){
            paint.setColor(data[0]);c.drawRect(x,y,x+w,y+h,paint);
        }else{
            c.save();
            try{c.translate(x,y);c.scale((float)w/sw,(float)h/sh);c.drawBitmap(data,0,sw,0,0,sw,sh,true,paint);}
            finally{c.restore();}
        }
    }
    public void drawImage(Image im,int x,int y,int a){drawRegion(im,0,0,im.getWidth(),im.getHeight(),0,x,y,a);}
    public void drawRegion(Image im,int sx,int sy,int w,int h,int t,int x,int y,int a){
        if(t<0||t>7)throw new IllegalArgumentException();
        int dw=t>=4?h:w,dh=t>=4?w:h;
        x=left(x,dw,a);y=top(y,dh,a);
        src.set(sx,sy,sx+w,sy+h);dst.set(0,0,w,h);
        c.save();
        try{
            c.translate(x+dw/2f,y+dh/2f);
            if(t==4||t==6)c.rotate(-90);
            else if(t==5||t==7)c.rotate(90);
            if(t==2||t==3||t==4||t==7)c.scale(-1,1);
            if(t==1||t==3)c.scale(1,-1);
            c.translate(-w/2f,-h/2f);
            c.drawBitmap(im.bitmap,src,dst,null);
        }finally{c.restore();}
    }
}
