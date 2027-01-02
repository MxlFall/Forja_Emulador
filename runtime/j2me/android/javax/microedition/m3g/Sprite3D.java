package javax.microedition.m3g;
public class Sprite3D extends Node {
    private final boolean scaled;
    private final Image2D image;
    private final Appearance appearance;
    public Sprite3D(boolean scaled,Image2D image,Appearance appearance){
        if(image==null)throw new NullPointerException();
        this.scaled=scaled;this.image=image;this.appearance=appearance;
    }
    @Override void draw(Graphics3D target,float x,float y){
        if(appearance!=null)target.sprite(image,appearance.mode,scaled,x*sx,y*sy);
    }
}
