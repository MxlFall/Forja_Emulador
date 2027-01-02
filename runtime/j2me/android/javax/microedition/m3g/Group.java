package javax.microedition.m3g;
import java.util.ArrayList;
public class Group extends Node {
    private final ArrayList<Node> children=new ArrayList<>();
    public void addChild(Node node){
        for(Node parent=this;parent!=null;parent=parent.parent)
            if(parent==node)throw new IllegalArgumentException();
        if(node.parent!=null||node instanceof World)throw new IllegalArgumentException();
        children.add(node);node.parent=this;
    }
    @Override void draw(Graphics3D target,float x,float y){
        for(Node child:children)child.draw(target,x*sx,y*sy);
    }
}
