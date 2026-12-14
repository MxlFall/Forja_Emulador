package com.mxlfall.forja;

import java.io.*;
import java.net.URI;
import java.net.URLDecoder;
import java.util.Locale;

/** Read-only mapping from a private synthetic HTTPS origin to one selected game. */
final class RpgWebFiles {
    final File root;
    final String host, engine;
    RpgWebFiles(File selected,String identity)throws IOException{
        if(!identity.matches("[a-f0-9]{40,64}"))throw new IOException("Identidade inválida.");
        File original=selected.getCanonicalFile();
        String direct=PcGameValidator.modern(original);
        File content=original;
        if(direct.isEmpty()){
            content=PcGameValidator.directory(original,"www");
            if(content==null)throw new IOException("Pasta MV/MZ inválida.");
            direct=PcGameValidator.modern(content);
        }
        if(direct.isEmpty())throw new IOException("Arquivos-base MV/MZ não encontrados.");
        root=content.getCanonicalFile();
        host="g"+identity.substring(0,40)+".forja.invalid";
        engine=direct.endsWith(" MZ")?"MZ":"MV";
    }
    String entry()throws IOException{
        File index=PcGameValidator.child(root,"index.html");
        if(index==null||!index.isFile())throw new IOException("index.html ausente.");
        try{return new URI("https",host,"/"+index.getName(),null).toASCIIString();}
        catch(Exception e){throw new IOException(e);}
    }
    boolean owns(URI uri){
        return uri!=null&&"https".equalsIgnoreCase(uri.getScheme())&&host.equalsIgnoreCase(uri.getHost())&&uri.getPort()==-1&&uri.getRawUserInfo()==null;
    }
    File resolve(URI uri)throws IOException{
        if(!owns(uri))throw new IOException("Origem externa bloqueada.");
        String raw=uri.getRawPath();
        if(raw==null||!raw.startsWith("/"))throw new IOException("Caminho inválido.");
        if(raw.equals("/"))raw="/index.html";
        File f=root;
        for(String segment:raw.substring(1).split("/",-1)){
            final String name;
            try{name=URLDecoder.decode(segment.replace("+","%2B"),"UTF-8");}
            catch(IllegalArgumentException e){throw new IOException("Codificação inválida.",e);}
            if(name.isEmpty()||name.equals(".")||name.equals("..")||name.indexOf('/')>=0||
                name.indexOf('\\')>=0||name.indexOf('\0')>=0)throw new IOException("Caminho inválido.");
            f=new File(f,name);
        }
        File real=f.getCanonicalFile();
        if(!real.equals(f.getAbsoluteFile())||!real.getPath().startsWith(root.getPath()+File.separator))
            throw new IOException("Arquivo fora da pasta original.");
        return real;
    }
    boolean managers(File f){
        return f.equals(new File(root,"js/"+(engine.equals("MZ")?"rmmz_managers.js":"rpg_managers.js")));
    }
    static String mime(File f){
        String n=f.getName().toLowerCase(Locale.ROOT);
        if(n.endsWith(".html")||n.endsWith(".htm"))return "text/html";
        if(n.endsWith(".js")||n.endsWith(".mjs"))return "application/javascript";
        if(n.endsWith(".json"))return "application/json";
        if(n.endsWith(".css"))return "text/css";
        if(n.endsWith(".txt"))return "text/plain";
        if(n.endsWith(".png"))return "image/png";
        if(n.endsWith(".jpg")||n.endsWith(".jpeg"))return "image/jpeg";
        if(n.endsWith(".webp"))return "image/webp";
        if(n.endsWith(".gif"))return "image/gif";
        if(n.endsWith(".svg"))return "image/svg+xml";
        if(n.endsWith(".ogg"))return "audio/ogg";
        if(n.endsWith(".m4a"))return "audio/mp4";
        if(n.endsWith(".mp3"))return "audio/mpeg";
        if(n.endsWith(".wav"))return "audio/wav";
        if(n.endsWith(".webm"))return "video/webm";
        if(n.endsWith(".mp4"))return "video/mp4";
        if(n.endsWith(".woff2"))return "font/woff2";
        if(n.endsWith(".woff"))return "font/woff";
        if(n.endsWith(".ttf"))return "font/ttf";
        if(n.endsWith(".otf"))return "font/otf";
        if(n.endsWith(".wasm"))return "application/wasm";
        return "application/octet-stream";
    }
    static final class Range {
        final long first,last;
        Range(long first,long last){this.first=first;this.last=last;}
        long length(){return last-first+1;}
        static Range parse(String value,long size)throws IOException{
            if(size<1||value==null||!value.matches("bytes=[0-9]*-[0-9]*"))throw new IOException("Range inválido.");
            String[] parts=value.substring(6).split("-",-1);
            try{
                long first,last;
                if(parts[0].isEmpty()){
                    long suffix=Long.parseLong(parts[1]);
                    if(suffix<1)throw new IOException("Range inválido.");
                    first=Math.max(0,size-suffix);last=size-1;
                }else{
                    first=Long.parseLong(parts[0]);
                    last=parts[1].isEmpty()?size-1:Math.min(size-1,Long.parseLong(parts[1]));
                }
                if(first>=size||last<first)throw new IOException("Range fora do arquivo.");
                return new Range(first,last);
            }catch(NumberFormatException e){throw new IOException("Range inválido.",e);}
        }
    }
    static InputStream stream(File file,long start,long length)throws IOException{
        final RandomAccessFile in=new RandomAccessFile(file,"r");
        try{in.seek(start);}
        catch(IOException e){in.close();throw e;}
        return new InputStream(){
            long remaining=length;
            @Override public int read()throws IOException{
                if(remaining<=0)return -1;
                int v=in.read();if(v>=0)remaining--;return v;
            }
            @Override public int read(byte[] b,int off,int len)throws IOException{
                if(len==0)return 0;
                if(remaining<=0)return -1;
                int n=in.read(b,off,(int)Math.min(len,remaining));if(n>0)remaining-=n;return n;
            }
            @Override public int available(){return (int)Math.min(Integer.MAX_VALUE,Math.max(0,remaining));}
            @Override public long skip(long n)throws IOException{
                long count=Math.min(Math.max(0,n),remaining);if(count>0){in.seek(in.getFilePointer()+count);remaining-=count;}return count;
            }
            @Override public void close()throws IOException{in.close();}
        };
    }
}
