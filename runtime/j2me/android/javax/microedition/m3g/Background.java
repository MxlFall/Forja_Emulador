package javax.microedition.m3g;
public class Background {
    boolean colorClear=true,depthClear=true;
    int color;
    public void setColor(int color){this.color=color;}
    public void setColorClearEnable(boolean enabled){colorClear=enabled;}
    public void setDepthClearEnable(boolean enabled){depthClear=enabled;}
}
