package com.mxlfall.forjaemulador;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Private bounded latest-session report. No whole-device logcat or input collection. */
public final class ForjaDiagnostics116 {
    private static final int LIMIT=24000;
    private static boolean installed;
    private ForjaDiagnostics116(){}
    // This helper also builds in the standalone RAPT project without app classes.
    private static final java.util.List<String> CLASSICS=java.util.Arrays.asList(
        "sg1000","ms","md","gg","cd","32x","atari","2600","7800","lynx",
        "pce","pcecd","neo","ngp","ws","coleco","intv","mini","x68");
    private static File file(Context c,String system){
        if(!java.util.Arrays.asList("vn","rpgm","nes","snes","n64","gb","gbc","gba","ps1","psp").contains(system)&&!CLASSICS.contains(system))throw new IllegalArgumentException();
        return new File(c.getFilesDir(),"diagnostic-"+system+".txt");
    }
    private static String clean(String value){
        if(value==null)return "";
        String line=value.substring(0,Math.min(value.length(),4096)).replaceAll("[\\r\\n\\t]"," ");
        line=line.replaceAll("(?i)(?:https?|file|content)://[^\\s]+","[endereço]");
        line=line.replaceAll("(?i)(?:/storage/|/sdcard/|/data/|/mnt/)[^\\s]+","[caminho]");
        return line.replaceAll("(?i)(password|senha|token|api[_-]?key|authorization)\\s*[:=]\\s*[^\\s]+","$1=[oculto]");
    }
    private static String read(Context c,String system){
        AtomicFile f=new AtomicFile(file(c,system));
        try(InputStream in=f.openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[4096];int count;
            while((count=in.read(buffer))!=-1){if(out.size()+count>LIMIT*4)return "";out.write(buffer,0,count);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }catch(IOException e){return "";}
    }
    private static void write(Context c,String system,String text){
        AtomicFile f=new AtomicFile(file(c,system));FileOutputStream out=null;
        try{out=f.startWrite();out.write(text.getBytes(StandardCharsets.UTF_8));f.finishWrite(out);}catch(IOException e){if(out!=null)f.failWrite(out);}
    }
    private static File vnPointer(Context c){return new File(c.getFilesDir(),"diagnostic-vn-source.txt");}
    /** Engine paths originate in the non-exported launcher. Accept only the
     * exact stable directory inside its bound game vault; reject aliases. */
    public static boolean single159(File home)throws IOException{
        if(home==null||home.getParentFile()==null||!"- Dados dos Jogos".equals(home.getParentFile().getName())||
            !home.equals(home.getCanonicalFile())||!boundHome(home))return false;
        File marker=new File(home,"Saves/.forja-159");
        return marker.isFile()&&marker.length()==64&&marker.equals(marker.getCanonicalFile());
    }
    public static boolean directData110(File root,String kind)throws IOException{
        if("RPG Maker".equals(kind)&&single159(root))return true;
        if(root==null||!root.isAbsolute()||!root.equals(root.getCanonicalFile())||
                !java.util.Arrays.asList("RenPy","RPG Maker","Retro").contains(kind)||!kind.equals(root.getName()))return false;
        File saves=root.getParentFile(),home=saves==null?null:saves.getParentFile();
        if(single159(home))return "Retro".equals(kind)&&"Saves".equals(saves.getName());
        return saves!=null&&home!=null&&home.getParentFile()!=null&&
            (new File(home,"identidade.json").isFile()?".forja-meta":"Saves").equals(saves.getName())&&
            "- Dados dos Jogos".equals(home.getParentFile().getName())&&
            boundHome(home);
    }
    private static boolean boundHome(File home)throws IOException{
        File old=new File(home,"Confs/identidade.json"),current=new File(home,".forja-meta/identidade.json");
        File primary=new File(home,"identidade.json");
        if((old.exists()?1:0)+(current.exists()?1:0)+(primary.exists()?1:0)!=1)return false;
        File identity=primary.exists()?primary:old.exists()?old:current;
        return identity.isFile()&&identity.equals(identity.getCanonicalFile());
    }
    public static boolean translationDirectory(File dir)throws IOException{
        if(dir==null||!dir.isAbsolute()||!dir.equals(dir.getCanonicalFile())||!"Ativas".equals(dir.getName()))return false;
        File parent=dir.getParentFile(),home=parent==null?null:parent.getParentFile();
        return home!=null&&home.getParentFile()!=null&&"- Dados dos Jogos".equals(home.getParentFile().getName())&&
            "Traduções".equals(parent.getName())&&(!dir.exists()||dir.isDirectory())&&boundHome(home);
    }
    public static boolean directVn110(File leaf,String engine,String name)throws IOException{
        if(leaf==null||!leaf.isAbsolute()||!leaf.equals(leaf.getCanonicalFile())||!engine.matches("RenPy[78]"))return false;
        File base=leaf.getParentFile();
        if(base!=null&&single159(base.getParentFile())){
            if(name.equals("logs"))return "Saves".equals(base.getName())&&name.equals(leaf.getName());
            return ("Saves".equals(name)||"Slots".equals(name))&&name.equals(base.getName())&&engine.equals(leaf.getName());
        }
        if(!name.equals(leaf.getName()))return false;
        return base!=null&&engine.equals(base.getName())&&directData110(base.getParentFile(),"RenPy");
    }
    private static boolean validVnLogs(Context c,File logs)throws IOException{
        File root=new File(c.getFilesDir(),"vn-data").getCanonicalFile();
        File canonical=logs.getCanonicalFile();
        if(directVn110(logs,"RenPy7","logs")||directVn110(logs,"RenPy8","logs"))return true;
        return canonical.equals(logs.getAbsoluteFile())&&canonical.getPath().startsWith(root.getPath()+File.separator)
            &&"logs".equals(canonical.getName())&&canonical.getParentFile().getName().matches("RenPy[78]")
            &&canonical.getParentFile().getParentFile().getName().matches("[0-9a-f]{64}");
    }
    public static synchronized void attachVnLogs(Context c,File logs){
        try{
            if(!validVnLogs(c,logs))return;
            // Only discard last-run report files, never user saves or game files.
            for(String name:new String[]{"startup.txt","progress.txt","traceback.txt","error.txt","log.txt"}){
                File f=new File(logs,name);
                if(f.equals(f.getCanonicalFile())&&f.isFile()&&!f.delete())record(c,"vn","Relatório antigo não removido: "+name);
            }
            AtomicFile pointer=new AtomicFile(vnPointer(c));
            FileOutputStream out=null;
            try{out=pointer.startWrite();out.write(logs.getPath().getBytes(StandardCharsets.UTF_8));pointer.finishWrite(out);}
            catch(IOException e){if(out!=null)pointer.failWrite(out);}
        }catch(IOException e){record(c,"vn","Relatórios Python indisponíveis");}
    }
    private static String vnReports(Context c){
        StringBuilder report=new StringBuilder();
        try{
            byte[] pointer=java.nio.file.Files.readAllBytes(vnPointer(c).toPath());
            if(pointer.length>2048)return "";
            File logs=new File(new String(pointer,StandardCharsets.UTF_8));
            if(!validVnLogs(c,logs))return "";
            for(String name:new String[]{"startup.txt","progress.txt","traceback.txt","error.txt","log.txt"}){
                File f=new File(logs,name);
                if(!f.isFile()||!f.equals(f.getCanonicalFile()))continue;
                try(RandomAccessFile in=new RandomAccessFile(f,"r")){
                    int length=(int)Math.min(8192L,in.length());
                    byte[] bytes=new byte[length];in.seek(in.length()-length);in.readFully(bytes);
                    report.append("\n--- ").append(name).append(" ---\n");
                    for(String line:new String(bytes,StandardCharsets.UTF_8).split("\\r?\\n"))report.append(clean(line)).append('\n');
                }catch(IOException ignored){}
            }
        }catch(IOException ignored){}
        return report.toString();
    }
    public static synchronized void begin(Context c,String system,String engine){
        if("vn".equals(system))new AtomicFile(vnPointer(c)).delete();
        write(c,system,"Forja | "+clean(engine)+"\nAndroid "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+") | "+clean(Build.MANUFACTURER+" "+Build.MODEL)+"\nRAM máxima JVM: "+Runtime.getRuntime().maxMemory()/1048576+" MiB\nInício: "+new java.util.Date()+"\n");
    }
    public static synchronized void record(Context c,String system,String event){
        String text=read(c,system)+"["+android.os.SystemClock.elapsedRealtime()+"] "+clean(event)+"\n";
        if(text.length()>LIMIT)text=text.substring(text.length()-LIMIT);
        write(c,system,text);
    }
    public static void failure(Context c,String system,Throwable e){
        if(e==null)return;
        record(c,system,e.getClass().getName()+": "+e.getMessage());
        StackTraceElement[] trace=e.getStackTrace();
        for(int i=0;i<Math.min(12,trace.length);i++)record(c,system,"  "+trace[i].getClassName()+"."+trace[i].getMethodName()+":"+trace[i].getLineNumber());
    }
    public static synchronized void install(Activity a,String system){
        if(!installed){
            installed=true;
            Context app=a.getApplicationContext();
            Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
                try{failure(app,system,error);}finally{if(previous!=null)previous.uncaughtException(thread,error);else android.os.Process.killProcess(android.os.Process.myPid());}
            });
        }
        record(a,system,"Atividade do motor iniciada");
    }
    public static void show(Activity a,String system){
        String report="all".equals(system)?"Visual Novel\n"+read(a,"vn")+vnReports(a)+"\nRPG Maker\n"+read(a,"rpgm")+"\nNES\n"+read(a,"nes")+"\nSNES\n"+read(a,"snes")+"\nNintendo 64\n"+read(a,"n64")+"\nGame Boy\n"+read(a,"gb")+"\nGame Boy Color\n"+read(a,"gbc")+"\nGame Boy Advance\n"+read(a,"gba")+"\nPlayStation\n"+read(a,"ps1")+"\nPlayStation Portable\n"+read(a,"psp"):read(a,system)+("vn".equals(system)?vnReports(a):"");
        if("all".equals(system)){
            StringBuilder history=new StringBuilder(report);
            for(String id:CLASSICS){
                String text=read(a,id);
                if(!text.isEmpty())history.append("\n").append(id).append("\n").append(text);
            }
            report=history.toString();
        }
        if(report.trim().isEmpty())report="Nenhum diagnóstico registrado.";
        final String value=report;
        new AlertDialog.Builder(a).setTitle("Diagnóstico — última sessão").setMessage(value+"\n\nRevise o texto antes de compartilhar.")
            .setNegativeButton("Fechar",null).setPositiveButton("Copiar diagnóstico",(d,w)->{
                ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
                if(clipboard!=null)clipboard.setPrimaryClip(ClipData.newPlainText("Forja diagnóstico",value));
            }).show();
    }
}
