package com.mxlfall.forja;

import java.io.*;
import java.util.*;

/** Six named copies and one independent quick copy of existing native saves, never a live memory snapshot.
 * Recovery directories are independent play-throughs, not active-save overwrites.
 */
final class RpgClassicSlots {
    private final File active,copies,recoveries,index;
    private final int version;
    static final int NORMAL_COUNT=6, QUICK=7;
    private static String prefix(int n){return n==QUICK?"quick.":n+"."; }
    static final class Slot {
        final int number;final String revision,copy,name;final long time;
        Slot(int n,String r,String c,String name,long t){number=n;revision=r;copy=c;this.name=name;time=t;}
        boolean occupied(){return !copy.isEmpty();}
    }
    private static File safe(File f)throws IOException{
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Caminho inválido.");
        return f;
    }
    private static File dir(File p,String name)throws IOException{
        File f=safe(new File(safe(p),name));if(!f.isDirectory()&&!f.mkdir())throw new IOException("Pasta indisponível: "+name);return f;
    }
    private static File root(File slots,int v)throws IOException{
        if(v<1||v>3)throw new IOException("Motor RGSS inválido.");
        if(!safe(slots).isDirectory())throw new IOException("Pasta Slots inválida.");
        return dir(slots,"RGSS"+v);
    }
    static File recoveryFolder(File slots,int v,String name)throws IOException{
        if(name==null||!name.matches("recuperacao-[0-9a-f-]{36}"))throw new IOException("Recuperação inválida.");
        File f=safe(new File(dir(root(slots,v),"Recuperacoes"),name));
        if(!f.isDirectory())throw new IOException("Recuperação inexistente.");
        return f;
    }
    static File[] recoveries(File slots,int v)throws IOException{
        File parent=dir(root(slots,v),"Recuperacoes");
        File[] all=parent.listFiles();if(all==null)throw new IOException("Recuperações inacessíveis.");
        ArrayList<File> result=new ArrayList<>();
        for(File f:all)try{result.add(recoveryFolder(slots,v,f.getName()));}catch(IOException ignored){}
        result.sort(Comparator.comparingLong(File::lastModified).reversed());return result.toArray(new File[0]);
    }
    RpgClassicSlots(File active,File slots,int v)throws IOException{
        this.active=safe(active);version=v;
        File r=root(slots,v);copies=dir(r,"Copias");recoveries=dir(r,"Recuperacoes");index=safe(new File(r,"slots.properties"));
        if(!active.isDirectory()||active.equals(copies)||active.getPath().startsWith(copies.getPath()+File.separator)||copies.getPath().startsWith(active.getPath()+File.separator))
            throw new IOException("Saves e cópias precisam ficar separados.");
    }
    private Properties read()throws IOException{
        Properties p=new Properties();
        safe(index);
        if(index.exists()){
            if(!index.isFile()||index.length()>32768)throw new IOException("Índice inválido.");
            try(InputStream in=new FileInputStream(index)){p.load(in);}catch(IllegalArgumentException e){throw new IOException("Índice inválido.",e);}
        }
        return p;
    }
    private void write(Properties p)throws IOException{
        safe(index);
        File temp=File.createTempFile(".slots-",".tmp",index.getParentFile());
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){p.store(out,"Forja RGSS slots");out.getFD().sync();}
            if(!temp.renameTo(index))throw new IOException("Não foi possível gravar os slots.");
        }finally{temp.delete();}
    }
    private Slot get(Properties p,int n)throws IOException{
        if(n<1||n>QUICK)throw new IOException("Slot inválido.");
        String prefix=prefix(n),copy=p.getProperty(prefix+"copy","");
        if(copy.isEmpty())return new Slot(n,"-","","",0);
        if(!copy.matches("slot-[0-9a-f-]{36}")||!safe(new File(copies,copy)).isDirectory())throw new IOException("Cópia de slot inexistente ou inválida.");
        String rev=p.getProperty(prefix+"revision",""),name=n==QUICK?"":p.getProperty(prefix+"name","");
        if(!rev.matches("[0-9a-f-]{36}")||name.length()>48)throw new IOException("Metadados inválidos.");
        try{return new Slot(n,rev,copy,name,Long.parseLong(p.getProperty(prefix+"time","0")));}
        catch(NumberFormatException e){throw new IOException("Data inválida.",e);}
    }
    private Slot check(Properties p,int n,String rev)throws IOException{
        Slot s=get(p,n);if(!s.revision.equals(rev))throw new IOException("O slot mudou. Selecione novamente.");return s;
    }
    private void set(Properties p,Slot s){
        String k=prefix(s.number);p.setProperty(k+"copy",s.copy);p.setProperty(k+"revision",s.revision);p.setProperty(k+"name",s.name);p.setProperty(k+"time",Long.toString(s.time));
    }
    private String revision(){return UUID.randomUUID().toString();}
    synchronized Slot[] list()throws IOException{
        Properties p=read();Slot[] result=new Slot[QUICK];for(int i=1;i<=QUICK;i++)result[i-1]=get(p,i);return result;
    }
    private void discardUnreferenced(Properties p,String copy){
        if(copy.isEmpty())return;
        for(int n=1;n<=QUICK;n++)if(copy.equals(p.getProperty(prefix(n)+"copy")))return;
        // If verification/cleanup fails, retain the old bytes; never risk active saves.
        try{RpgSaveCopies.discard(copies,copy,version);File png=safe(new File(copies,copy+".png"));if(png.isFile())png.delete();}catch(IOException ignored){}
    }
    synchronized Slot save(int n,String revision)throws IOException{return save(n,revision,null);}
    synchronized Slot save(int n,String revision,byte[] png)throws IOException{
        Properties p=read();Slot old=check(p,n,revision);
        File snapshot=RpgSaveCopies.create(active,copies,version);
        Slot next=new Slot(n,revision(),snapshot.getName(),old.name,System.currentTimeMillis());
        writePreview(next,png);
        set(p,next);
        try{write(p);}catch(IOException e){discardUnreferenced(read(),snapshot.getName());throw e;}
        discardUnreferenced(p,old.copy);return next;
    }
    synchronized Slot saveQuick()throws IOException{return saveQuick(null);}
    synchronized Slot saveQuick(byte[] png)throws IOException{return save(QUICK,get(read(),QUICK).revision,png);}
    File preview(Slot s)throws IOException{
        if(!s.occupied()||!s.copy.matches("slot-[0-9a-f-]{36}"))return null;
        File file=safe(new File(copies,s.copy+".png"));
        return file.isFile()&&file.length()<=1024*1024?file:null;
    }
    private void writePreview(Slot s,byte[] png){
        if(png==null||png.length<8||png.length>1024*1024)return;
        byte[] magic={(byte)137,80,78,71,13,10,26,10};
        for(int i=0;i<8;i++)if(png[i]!=magic[i])return;
        File temp=null;
        try{
            File target=safe(new File(copies,s.copy+".png"));
            if(target.exists())return;
            temp=File.createTempFile(".preview-",".tmp",copies);
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(png);out.getFD().sync();}
            if(!temp.renameTo(target))throw new IOException("Miniatura indisponível");
        }catch(IOException ignored){}finally{if(temp!=null)temp.delete();}
    }
    synchronized void rename(int n,String revision,String name)throws IOException{
        if(n==QUICK)throw new IOException("O slot rápido não pode ser renomeado.");
        Properties p=read();Slot s=check(p,n,revision);
        if(!s.occupied()||name==null||name.length()>48||name.indexOf('\0')>=0)throw new IOException("Nome inválido.");
        set(p,new Slot(n,revision(),s.copy,name.trim(),s.time));write(p);
    }
    synchronized void delete(int n,String revision)throws IOException{
        Properties p=read();Slot old=check(p,n,revision);
        if(!old.occupied())throw new IOException("Slot vazio.");
        for(String k:new String[]{"copy","revision","name","time"})p.remove(prefix(n)+k);
        write(p);discardUnreferenced(p,old.copy);
    }
    synchronized File recover(int n,String revision)throws IOException{
        Properties p=read();Slot s=check(p,n,revision);
        if(!s.occupied())throw new IOException("Slot vazio.");
        return RpgSaveCopies.recoverTo(copies,s.copy,version,recoveries);
    }
}
