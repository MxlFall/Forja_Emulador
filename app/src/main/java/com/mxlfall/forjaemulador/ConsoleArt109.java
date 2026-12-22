package com.mxlfall.forjaemulador;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** One worker. Only an ordinal into the bundled public list can select a remote path. */
final class ConsoleArt109 {
    private final Map<String,List<String>> names=new HashMap<>();
    private static String repository(String system){
        switch(system){
            case "ps1":case "ps1-alt":return "PlayStation";
            case "psp":return "PlayStation_Portable";
            case "gb":return "Game_Boy";
            case "gbc":return "Game_Boy_Color";
            case "gba":return "Game_Boy_Advance";
            case "n64":return "Nintendo_64";
            case "nes":return "Nintendo_Entertainment_System";
            case "snes":return "Super_Nintendo_Entertainment_System";
            default:throw new IllegalArgumentException();
        }
    }
    static String adjacent(File rom,String system){
        if(rom==null||!rom.isFile()||!PcGameValidator.safe(rom)||!Cartridge105.accepts(system,rom.getName()))return "";
        String base=rom.getName().replaceFirst("\\.[^.]+$","");
        File parent=rom.getParentFile();
        for(File dir:new File[]{parent,PcGameValidator.directory(parent,"Capas"),PcGameValidator.directory(parent,"Covers")}){
            String image=LocalGameCover.named(dir,base);
            if(!image.isEmpty())return image;
        }
        return "";
    }
    String preview(Context context,String system,int index,boolean online,boolean refresh)throws Exception{
        if(index<0)return "";
        String repo=repository(system);
        List<String> list=names.get(system);
        if(list==null){
            list=new ArrayList<>();
            try(BufferedReader in=new BufferedReader(new InputStreamReader(context.getAssets().open("covers-"+system+".txt"),StandardCharsets.UTF_8))){
                String line;while((line=in.readLine())!=null)list.add(line);
            }
            names.put(system,list);
        }
        String name=list.get(index);
        String address;
        if("ps1-alt".equals(system)){
            String code=name.substring(name.lastIndexOf('\t')+1);
            if(!code.matches("[A-Z0-9]+-[0-9]+"))return "";
            address="https://raw.githubusercontent.com/xlenore/psx-covers/main/covers/default/"+code+".jpg";
        }else{
            String vendor=Arrays.asList("ps1","psp").contains(system)?"Sony":"Nintendo";
            address="https://raw.githubusercontent.com/libretro-thumbnails/"+vendor+"_-_"+repo+"/master/Named_Boxarts/"+Uri.encode(name+".png");
        }
        File dir=new File(context.getCacheDir(),"console-art");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        File cache=new File(dir,hex(digest().digest(address.getBytes(StandardCharsets.UTF_8)))+".webp");
        String old=LocalGameCover.thumbnail(cache);
        if(!online||(!refresh&&!old.isEmpty()))return old;
        HttpURLConnection conn=(HttpURLConnection)new URL(address).openConnection();
        conn.setConnectTimeout(4000);conn.setReadTimeout(6000);conn.setInstanceFollowRedirects(false);
        File tmp=File.createTempFile("cover",".tmp",dir);
        try{
            int status=conn.getResponseCode();
            if(status==404)return old;
            if(status==429)throw new IOException("Limite de requisições");
            if(status!=200)throw new IOException("HTTP "+status);
            if(conn.getContentLengthLong()>4194304)throw new IOException("Imagem acima do limite");
            try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[16384];int n,total=0;
                while((n=in.read(buf))!=-1){
                    if((total+=n)>4194304||Thread.currentThread().isInterrupted())throw new IOException();
                    out.write(buf,0,n);
                }
            }
            String result=LocalGameCover.thumbnail(tmp);
            if(result.isEmpty())throw new IOException();
            atomic(cache,android.util.Base64.decode(result.substring(result.indexOf(',')+1),android.util.Base64.DEFAULT));
            if(++writes%32==1)trim(dir);
            return result;
        }finally{conn.disconnect();tmp.delete();}
    }
    private int writes;
    private static void trim(File dir){
        File[] all=dir.listFiles((d,n)->n.endsWith(".webp"));
        if(all==null||all.length<=512)return;
        Arrays.sort(all,Comparator.comparingLong(File::lastModified));
        for(int i=0;i<all.length-512;i++)all[i].delete();
    }
}
