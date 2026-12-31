import java.io.File;
import org.recompile.mobile.Mobile;
import org.recompile.mobile.MobilePlatform;

/** Desktop FreeJ2ME compatibility probe. Only run the local test MIDlet. */
public final class Host158 {
    public static void main(String[] args)throws Exception{
        Mobile.setPlatform(new MobilePlatform(args[0].equals("jar")?240:320,args[0].equals("jar")?320:240),()->{});
        MobilePlatform runtime=Mobile.getPlatform();
        runtime.isLibretro=true;
        runtime.dataPath=new File(".Forja/Celular/Java ME/- Dados dos Jogos/Probe158/Saves").getCanonicalPath()+"/";
        runtime.setPainter(()->{});
        Mobile.config.loadSystemSettings();
        if(!runtime.load(new File("Probe158."+args[0]).toURI().toString()))throw new Exception("load");
        Mobile.config.init("Probe158");
        Mobile.sound=false;
        runtime.runJar();
        Thread.sleep(600);
        MobilePlatform.keyPressed(53);
        Thread.sleep(150);
        MobilePlatform.keyReleased(53);
        Thread.sleep(150);
        System.exit(0);
    }
}
