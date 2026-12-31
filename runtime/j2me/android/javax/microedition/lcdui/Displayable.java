package javax.microedition.lcdui;
import com.mxlfall.forjaemulador.Midp161;
import java.util.ArrayList;
public abstract class Displayable {
    final ArrayList<Command> commands=new ArrayList<>();
    CommandListener listener;
    public int getWidth(){return Midp161.width;}
    public int getHeight(){return Midp161.height;}
    public boolean isShown(){return !Midp161.paused&&Display.getDisplay(null).getCurrent()==this;}
    public void addCommand(Command cmd){if(!commands.contains(cmd))commands.add(cmd);}
    public void removeCommand(Command cmd){commands.remove(cmd);}
    public void setCommandListener(CommandListener handler){listener=handler;}
}
