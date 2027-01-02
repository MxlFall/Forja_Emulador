package javax.microedition.m3g;
public abstract class Node extends Transformable {
    Group parent;
    abstract void draw(Graphics3D target,float sx,float sy);
}
