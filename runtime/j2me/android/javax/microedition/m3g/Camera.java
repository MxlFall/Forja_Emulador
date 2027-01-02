package javax.microedition.m3g;
public class Camera extends Node {
    float height=2,ratio=1,near=-1,far=1;
    public void setParallel(float height,float aspectRatio,float near,float far){
        if(height<=0||aspectRatio<=0||near==far)throw new IllegalArgumentException();
        this.height=height;ratio=aspectRatio;this.near=near;this.far=far;
    }
    @Override void draw(Graphics3D target,float x,float y){ /* A camera has no geometry. */ }
}
