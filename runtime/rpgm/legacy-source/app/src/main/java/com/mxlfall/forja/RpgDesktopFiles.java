package com.mxlfall.forja;

import java.io.*;
import java.net.URI;
import java.util.*;

/** Virtual read-only filesystem for plugins. No physical path or OS capability crosses the bridge. */
final class RpgDesktopFiles {
    static final String ROOT="/game";
    static final int MAX_READ=4*1024*1024, MAX_ENTRIES=20000;
    private final RpgWebFiles files;
    RpgDesktopFiles(RpgWebFiles files){this.files=files;}
    File resolve(String path)throws Exception{
        if(path==null||path.length()>2048||path.indexOf('\\')>=0||path.indexOf('\0')>=0)
            throw new IOException("Invalid virtual path");
        if(path.equals(ROOT)||path.equals(ROOT+"/"))return files.root;
        if(!path.startsWith(ROOT+"/"))throw new IOException("Outside virtual game");
        String rel=path.substring(ROOT.length());
        if(rel.endsWith("/"))rel=rel.substring(0,rel.length()-1);
        return files.resolve(new URI("https",files.host,rel,null));
    }
    String[] list(String path)throws Exception{
        File dir=resolve(path);
        if(!dir.isDirectory())throw new IOException("Not a directory");
        File[] entries=dir.listFiles();
        if(entries==null||entries.length>MAX_ENTRIES)throw new IOException("Directory unavailable");
        ArrayList<String> out=new ArrayList<>();
        for(File f:entries)
            if(f.getCanonicalFile().equals(f.getAbsoluteFile())&&(f.isFile()||f.isDirectory()))out.add(f.getName());
        Collections.sort(out);return out.toArray(new String[0]);
    }
    long[] stat(String path)throws Exception{
        File f=resolve(path);
        if(!f.exists())return null;
        if(!f.isDirectory()&&!f.isFile())throw new IOException("Unsupported file type");
        return new long[]{f.isDirectory()?1:0,f.isFile()?f.length():0,f.lastModified()};
    }
    byte[] read(String path)throws Exception{
        File f=resolve(path);
        if(!f.isFile()||f.length()>MAX_READ)throw new IOException("File unavailable or exceeds 4 MiB");
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1){if(out.size()+n>MAX_READ)throw new IOException("File exceeds 4 MiB");out.write(b,0,n);}
            return out.toByteArray();
        }
    }
    // Keep the same basename, origin and directory. Never substitute another language.
    String media(String source,String kind,boolean encrypted)throws Exception{return media(source,kind,encrypted,kind.equals("audio")?"ogg":"webm");}
    String media(String source,String kind,boolean encrypted,String preference)throws Exception{
        URI uri=URI.create(source);
        File f=files.resolve(uri);String path=uri.getPath();
        String[] suffixes;
        if(kind.equals("video")&&path.startsWith("/movies/"))suffixes=new String[]{".webm",".mp4"};
        else if(kind.equals("audio")&&path.startsWith("/audio/"))suffixes=new String[]{".ogg",".m4a"};
        else return "";
        String ext=suffixes[0],other=suffixes[1];
        if(!path.endsWith(ext)&&!path.endsWith(other))return "";
        String stem=path.substring(0,path.lastIndexOf('.'));
        if(("original".equals(preference)&&path.endsWith(other))||other.equals("."+preference))suffixes=new String[]{other,ext};
        for(String suffix:suffixes){
            String actual=suffix;
            if(encrypted&&kind.equals("audio"))actual=files.engine.equals("MV")?(suffix.equals(".ogg")?".rpgmvo":".rpgmvm"):suffix+"_";
            URI candidate=new URI("https",files.host,stem+actual,null);
            File target=files.resolve(candidate);
            if(target.isFile()&&target.canRead()&&target.length()>0)
                return new URI("https",files.host,stem+suffix,null).toASCIIString();
        }
        return "";
    }
}
