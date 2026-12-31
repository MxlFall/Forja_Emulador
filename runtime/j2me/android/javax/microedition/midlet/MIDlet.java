package javax.microedition.midlet;

import com.mxlfall.forjaemulador.Midp161;
import java.util.Locale;

public abstract class MIDlet {
    protected abstract void startApp() throws MIDletStateChangeException;
    protected abstract void pauseApp();
    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;
    public final void start161() throws MIDletStateChangeException {startApp();}
    public final void pause161(){pauseApp();}
    public final void close161() throws MIDletStateChangeException {destroyApp(true);}
    public final String getAppProperty(String key){return Midp161.properties.get(key.toLowerCase(Locale.ROOT));}
    public final void notifyDestroyed(){Midp161.exit();}
    public final void notifyPaused(){Midp161.paused=true;}
    public final void resumeRequest(){Midp161.resume();}
    public final boolean platformRequest(String url) throws javax.microedition.io.ConnectionNotFoundException {
        throw new javax.microedition.io.ConnectionNotFoundException();
    }
    public final int checkPermission(String permission){return 0;}
}
