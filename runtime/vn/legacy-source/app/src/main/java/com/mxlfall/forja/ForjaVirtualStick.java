package com.mxlfall.forja;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** One captured pointer; the movable thumb follows the finger and springs back.
 * MV/MZ uses digital directional keys rather than analog magnitudes.
 */
final class ForjaVirtualStick extends View {
    private static final String SOURCE="virtual-stick:primary";
    private final ForjaInputState input;
    private final int left,up,right,down;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF rect=new RectF();
    private Bitmap base,thumb;
    private int model;
    private int pointer=-1,horizontal,vertical;
    private float offsetX,offsetY;

    ForjaVirtualStick(Context context,ForjaInputState input){
        this(context,input,37,38,39,40);
    }
    ForjaVirtualStick(Context context,ForjaInputState input,int left,int up,int right,int down){
        super(context);
        this.input=input;this.left=left;this.up=up;this.right=right;this.down=down;
        setContentDescription("Forja Joystick");
        setModel(1);
    }
    int model(){return model;}
    void setGold(boolean gold){paint.setColorFilter(ForjaControlPreviews.filter(gold));invalidate();}
    void setModel(int requested){
        int next=Math.max(1,Math.min(5,requested));
        if(model==next)return;
        reset();model=next;
        base=load(getContext(),next,"base");thumb=load(getContext(),next,"circulo");
        invalidate();
    }
    static Bitmap load(Context context,int model,String part){return load(context,model,part,1024);}
    static Bitmap load(Context context,int model,String part,int limit){
        String modern="01_joysticks/joystick_"+model+"_"+part+".png";
        String legacy="07_joysticks/joystick_"+model+"_"+part+".png";
        try{
            File current=ForjaButtonFiles.current(context);
            if(current!=null)for(String name:new String[]{modern,legacy}){
                File file=new File(current,name);
                if(file.isFile()&&file.getCanonicalPath().startsWith(current.getCanonicalPath()+File.separator)){
                    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),o);
                    if(o.outWidth<=0||o.outHeight<=0||o.outWidth>4096||o.outHeight>4096)continue;
                    o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>limit)o.inSampleSize*=2;o.inJustDecodeBounds=false;
                    Bitmap b=BitmapFactory.decodeFile(file.getPath(),o);
                    if(b!=null)return b;
                }
            }
        }catch(Exception ignored){}
        for(String pack:new String[]{"Forja_Botoes.zip","virtual-buttons.zip"})try(ZipInputStream zip=new ZipInputStream(context.getAssets().open("forja-art/"+pack))){
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                if(modern.equals(entry.getName())||legacy.equals(entry.getName())){
                    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
                    while((n=zip.read(buffer))!=-1){if(bytes.size()+n>4*1024*1024)return null;bytes.write(buffer,0,n);}
                    byte[] data=bytes.toByteArray();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);
                    if(o.outWidth<=0||o.outHeight<=0||o.outWidth>4096||o.outHeight>4096)return null;
                    o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>limit)o.inSampleSize*=2;o.inJustDecodeBounds=false;
                    Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);
                    if(b!=null)return b;
                }
            }
        }catch(Exception ignored){}
        return null;
    }
    private float radius(){return Math.min(getWidth(),getHeight())*0.32f;}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float cx=getWidth()/2f,cy=getHeight()/2f,s=Math.min(getWidth(),getHeight());
        float br=s/2f,tr=s*176f/1024f;
        rect.set(cx-br,cy-br,cx+br,cy+br);
        paint.setColor(0xffffffff);
        if(base!=null)canvas.drawBitmap(base,null,rect,paint);
        else{paint.setColor(0x55444444);canvas.drawCircle(cx,cy,br,paint);paint.setColor(0xaacccccc);canvas.drawCircle(cx,cy,br*0.85f,paint);}
        float tx=cx+offsetX,ty=cy+offsetY;
        rect.set(tx-tr,ty-tr,tx+tr,ty+tr);
        paint.setColor(0xffffffff);
        if(thumb!=null)canvas.drawBitmap(thumb,null,rect,paint);
        else{paint.setColor(0xff777777);canvas.drawCircle(tx,ty,tr,paint);}
    }
    private static int direction(float v,int previous){
        return v>=0.48f?1:v<=-0.48f?-1:
            previous==1&&v>0.30f?1:previous==-1&&v<-0.30f?-1:0;
    }
    private void move(float x,float y){
        float r=radius();
        if(r<=0)return;
        float dx=(x-getWidth()/2f)/r,dy=(y-getHeight()/2f)/r;
        float len=(float)Math.hypot(dx,dy);
        float scale=Math.max(1f,len);
        offsetX=dx/scale*r;offsetY=dy/scale*r;
        float[] axes=ForjaInputState.stick(dx,dy,0.15f);
        int h=direction(axes[0],horizontal),v=direction(axes[1],vertical);
        if(h!=horizontal||v!=vertical){
            horizontal=h;vertical=v;
            if(h!=0&&v!=0)input.replace(SOURCE,h<0?left:right,v<0?up:down);
            else if(h!=0)input.replace(SOURCE,h<0?left:right);
            else if(v!=0)input.replace(SOURCE,v<0?up:down);
            else input.release(SOURCE);
        }
        invalidate();
    }
    void reset(){
        pointer=-1;horizontal=0;vertical=0;offsetX=0;offsetY=0;
        input.release(SOURCE);invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        int index=event.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN){
            pointer=event.getPointerId(index);
            move(event.getX(index),event.getY(index));
            return true;
        }
        if(action==MotionEvent.ACTION_MOVE){
            int i=event.findPointerIndex(pointer);
            if(i>=0)move(event.getX(i),event.getY(i));
            else reset();
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL){reset();return true;}
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP){
            if(event.getPointerId(index)==pointer)reset();
            return true;
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){reset();super.onDetachedFromWindow();}
}
