package javax.microedition.m3g;
public class CompositingMode {
    public static final int ALPHA=64,ALPHA_ADD=65,MODULATE=66,MODULATE_X2=67,REPLACE=68;
    int blend=REPLACE;
    boolean test=true,write=true;
    public void setBlending(int mode){
        if(mode<ALPHA||mode>REPLACE)throw new IllegalArgumentException();
        blend=mode;
    }
    public void setDepthTestEnable(boolean enabled){test=enabled;}
    public void setDepthWriteEnable(boolean enabled){write=enabled;}
}
