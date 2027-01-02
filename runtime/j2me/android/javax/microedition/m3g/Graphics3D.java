package javax.microedition.m3g;
import javax.microedition.lcdui.Graphics;

/** Orthographic sprite subset of JSR-184 for 2D overlays. No mesh or 3D depth buffer. */
public final class Graphics3D {
    private static final Graphics3D instance=new Graphics3D();
    private Graphics dest;
    private Camera camera;
    private int x,y,width,height;
    private Graphics3D(){}
    public static Graphics3D getInstance(){return instance;}
    public void bindTarget(Object target){
        if(dest!=null)throw new IllegalStateException();
        dest=(Graphics)target;
        setViewport(dest.getClipX(),dest.getClipY(),dest.getClipWidth(),dest.getClipHeight());
    }
    public void setViewport(int x,int y,int w,int h){
        if(w<0||h<0)throw new IllegalArgumentException();
        this.x=x;this.y=y;width=w;height=h;
    }
    public void releaseTarget(){dest=null;camera=null;}
    public void render(World world){
        if(dest==null||world.camera==null)throw new IllegalStateException();
        if(width==0||height==0)return;
        camera=world.camera;
        int l=dest.getClipX(),t=dest.getClipY(),w=dest.getClipWidth(),h=dest.getClipHeight();
        try{
            dest.clipRect(x,y,width,height);
            if(world.background!=null&&world.background.colorClear)
                dest.overlay166(new int[]{world.background.color},1,1,x,y,width,height,CompositingMode.REPLACE);
            world.draw(this,1,1);
        }finally{dest.setClip(l,t,w,h);}
    }
    void sprite(Image2D img,CompositingMode mode,boolean scaled,float sx,float sy){
        if((mode==null||mode.test)&&camera.near*camera.far>0)return;
        int w=scaled?Math.round(width*Math.abs(sx)/(camera.height*camera.ratio)):img.width;
        int h=scaled?Math.round(height*Math.abs(sy)/camera.height):img.height;
        if(w>0&&h>0)dest.overlay166(img.pixels,img.width,img.height,x+(width-w)/2,y+(height-h)/2,w,h,
                mode==null?CompositingMode.REPLACE:mode.blend);
    }
}
