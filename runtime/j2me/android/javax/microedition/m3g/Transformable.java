package javax.microedition.m3g;
public abstract class Transformable {
    float sx=1,sy=1,sz=1;
    public void setScale(float x,float y,float z){sx=x;sy=y;sz=z;}
}
