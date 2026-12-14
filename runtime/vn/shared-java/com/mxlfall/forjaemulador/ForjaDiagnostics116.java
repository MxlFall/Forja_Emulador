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
    private static File file(Context c,String system){
        if(!"vn".equals(system)&&!"rpgm".equals(system))throw new IllegalArgumentException();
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
    public static synchronized void begin(Context c,String system,String engine){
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
        String report="all".equals(system)?"Visual Novel\n"+read(a,"vn")+"\nRPG Maker\n"+read(a,"rpgm"):read(a,system);
        if(report.trim().isEmpty())report="Nenhum diagnóstico registrado.";
        final String value=report;
        new AlertDialog.Builder(a).setTitle("Diagnóstico — última sessão").setMessage(value+"\n\nRevise o texto antes de compartilhar.")
            .setNegativeButton("Fechar",null).setPositiveButton("Copiar diagnóstico",(d,w)->{
                ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
                if(clipboard!=null)clipboard.setPrimaryClip(ClipData.newPlainText("Forja diagnóstico",value));
            }).show();
    }
}
