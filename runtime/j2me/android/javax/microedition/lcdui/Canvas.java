package javax.microedition.lcdui;
import com.mxlfall.forjaemulador.Midp161;
import java.util.concurrent.atomic.AtomicBoolean;

public abstract class Canvas extends Displayable {
    public static final int UP=1,LEFT=2,RIGHT=5,DOWN=6,FIRE=8,GAME_A=9,GAME_B=10,GAME_C=11,GAME_D=12;
    private final AtomicBoolean dirty=new AtomicBoolean();
    private Image screen;
    boolean full;
    protected abstract void paint(Graphics g);
    protected void keyPressed(int code){}
    protected void keyReleased(int code){}
    protected void keyRepeated(int code){}
    protected void showNotify(){}
    protected void hideNotify(){}
    protected void pointerPressed(int x,int y){}
    protected void pointerReleased(int x,int y){}
    protected void pointerDragged(int x,int y){}
    public boolean hasPointerEvents(){return true;}
    public boolean hasPointerMotionEvents(){return true;}
    public boolean hasRepeatEvents(){return false;}
    public boolean isDoubleBuffered(){return true;}
    public void setFullScreenMode(boolean mode){full=mode;}
    public int getGameAction(int key){
        switch(key){case -1:case 50:return UP;case -2:case 56:return DOWN;case -3:case 52:return LEFT;
            case -4:case 54:return RIGHT;case -5:case 53:return FIRE;default:return 0;}
    }
    public int getKeyCode(int action){
        switch(action){case UP:return -1;case DOWN:return -2;case LEFT:return -3;case RIGHT:return -4;case FIRE:return -5;default:throw new IllegalArgumentException();}
    }
    public void repaint(int x,int y,int w,int h){repaint();}
    private final Runnable pending=this::serviceRepaints;
    public void repaint(){
        if(isShown()&&dirty.compareAndSet(false,true))Midp161.loop.post(pending);
    }
    public synchronized void serviceRepaints(){
        if(!dirty.getAndSet(false)||!isShown())return;
        Midp161.loop.removeCallbacks(pending);
        if(screen==null)screen=Image.createImage(getWidth(),getHeight());
        paint(screen.getGraphics());
        Midp161.frame(screen.bitmap);
    }
}
