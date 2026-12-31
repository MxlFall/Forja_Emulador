package javax.microedition.lcdui;
import android.graphics.*;
import java.io.*;
import com.mxlfall.forjaemulador.Midp161;

public final class Image {
    final Bitmap bitmap;
    private Image(Bitmap b){if(b==null)throw new IllegalArgumentException();bitmap=b;}
    public static Image createImage(int w,int h){
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        b.eraseColor(Color.WHITE);return new Image(b);
    }
    public static Image createImage(String path)throws IOException{
        try(InputStream in=Midp161.loader.getResourceAsStream(path.startsWith("/")?path.substring(1):path)){
            if(in==null)throw new IOException("Recurso ausente");
            return createImage(in);
        }
    }
    public static Image createImage(InputStream stream)throws IOException{
        Bitmap b=BitmapFactory.decodeStream(stream);
        if(b==null)throw new IOException("Imagem inválida");
        return new Image(b);
    }
    public static Image createImage(byte[] data,int offset,int size){return new Image(BitmapFactory.decodeByteArray(data,offset,size));}
    public static Image createRGBImage(int[] rgb,int w,int h,boolean alpha){
        Bitmap b=Bitmap.createBitmap(rgb,w,h,alpha?Bitmap.Config.ARGB_8888:Bitmap.Config.RGB_565);
        return new Image(b);
    }
    public int getWidth(){return bitmap.getWidth();}
    public int getHeight(){return bitmap.getHeight();}
    public boolean isMutable(){return bitmap.isMutable();}
    public Graphics getGraphics(){if(!isMutable())throw new IllegalStateException();return new Graphics(bitmap);}
    public void getRGB(int[] out,int off,int stride,int x,int y,int w,int h){bitmap.getPixels(out,off,stride,x,y,w,h);}
}
