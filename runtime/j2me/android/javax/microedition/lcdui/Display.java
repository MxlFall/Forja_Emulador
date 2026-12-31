package javax.microedition.lcdui;
import com.mxlfall.forjaemulador.Midp161;
import javax.microedition.midlet.MIDlet;

public final class Display {
    private static final Display instance=new Display();
    private volatile Canvas current;
    public static Display getDisplay(MIDlet app){return instance;}
    public Displayable getCurrent(){return current;}
    public void setCurrent(Displayable item){
        Canvas previous=current;
        if(previous==item)return;
        if(previous!=null)previous.hideNotify();
        current=(Canvas)item;
        if(current!=null){current.showNotify();current.repaint();}
    }
    public boolean vibrate(int ms){return Midp161.vibrate(ms);}
    public void callSerially(Runnable action){Midp161.loop.post(action);}
    public void redraw161(){Canvas c=current;if(c!=null)c.repaint();}
    public void key161(int key,boolean down){
        Canvas c=current;
        if(c==null||!c.isShown())return;
        int i=key==-6?0:key==-7?1:-1;
        if(!c.full&&i>=0&&i<c.commands.size()&&c.listener!=null){
            if(down)c.listener.commandAction(c.commands.get(i),c);return;
        }
        if(down)c.keyPressed(key);else c.keyReleased(key);
    }
    public void pointer161(int action,int x,int y){
        Canvas c=current;
        if(c==null||!c.isShown())return;
        if(action==0)c.pointerPressed(x,y);else if(action==2)c.pointerDragged(x,y);else c.pointerReleased(x,y);
    }
}
