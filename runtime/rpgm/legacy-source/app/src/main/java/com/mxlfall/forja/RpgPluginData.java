package com.mxlfall.forja;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Writable virtual /userdata, separately stored from engine saves and originals. */
final class RpgPluginData {
    static final String ROOT="/userdata";
    private final RpgWebSaves store;
    RpgPluginData(File folder)throws IOException{store=new RpgWebSaves(folder);}
    static boolean owns(String p){return ROOT.equals(p)||(p!=null&&p.startsWith(ROOT+"/"));}
    private static String rel(String p)throws IOException{
        if(!owns(p))throw new IOException("Outside plugin data");
        if(ROOT.equals(p))return "";
        String s=p.substring(ROOT.length()+1);
        if(s.isEmpty()||s.getBytes(StandardCharsets.UTF_8).length>96)throw new IOException("Invalid plugin path");
        for(String part:s.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals("..")||
            part.indexOf('\\')>=0||part.indexOf('\0')>=0)throw new IOException("Invalid plugin path");
        return s;
    }
    private static String parent(String s){int i=s.lastIndexOf('/');return i<0?"":s.substring(0,i);}
    private boolean directory(String s)throws IOException{return s.isEmpty()||store.get("d:"+s)!=null;}
    synchronized long[] stat(String p)throws IOException{
        String s=rel(p);
        if(directory(s))return new long[]{1,0,0};
        String value=store.get("f:"+s);
        if(value==null)return null;
        return new long[]{0,decode(value).length,0};
    }
    private static byte[] decode(String value)throws IOException{
        if((value.length()&1)!=0||value.length()>2*RpgDesktopFiles.MAX_READ)throw new IOException("Invalid plugin data");
        byte[] bytes=new byte[value.length()/2];
        for(int i=0;i<bytes.length;i++){
            int hi=Character.digit(value.charAt(2*i),16),lo=Character.digit(value.charAt(2*i+1),16);
            if(hi<0||lo<0)throw new IOException("Invalid plugin data");bytes[i]=(byte)(hi*16+lo);
        }
        return bytes;
    }
    synchronized byte[] read(String p)throws IOException{
        String s=rel(p);if(s.isEmpty())throw new IOException("Not a file");
        String value=store.get("f:"+s);
        if(value==null)throw new IOException("File not found");return decode(value);
    }
    synchronized String[] list(String p)throws IOException{
        String s=rel(p);if(!directory(s))throw new IOException("Not a directory");
        Set<String> names=new TreeSet<>();
        for(String key:store.keys()){
            if(!(key.startsWith("d:")||key.startsWith("f:")))continue;
            String child=key.substring(2);
            if(parent(child).equals(s))names.add(child.substring(child.lastIndexOf('/')+1));
        }
        return names.toArray(new String[0]);
    }
    synchronized void mkdir(String p,boolean recursive)throws IOException{
        String s=rel(p);
        if(directory(s)){if(recursive)return;throw new IOException("Directory exists");}
        if(store.get("f:"+s)!=null)throw new IOException("File exists");
        String up=parent(s);
        if(!directory(up)){
            if(!recursive)throw new IOException("Parent missing");
            mkdir(ROOT+"/"+up,true);
        }
        store.set("d:"+s,"1");
    }
    synchronized void write(String p,byte[] data,boolean append)throws IOException{
        String s=rel(p);
        if(s.isEmpty()||directory(s)||!directory(parent(s)))throw new IOException("Not a writable file");
        if(data.length>RpgDesktopFiles.MAX_READ)throw new IOException("Plugin data limit");
        if(append){
            String previous=store.get("f:"+s);
            if(previous!=null){
                byte[] old=decode(previous);
                if((long)old.length+data.length>RpgDesktopFiles.MAX_READ)throw new IOException("Plugin data limit");
                byte[] joined=Arrays.copyOf(old,old.length+data.length);
                System.arraycopy(data,0,joined,old.length,data.length);data=joined;
            }
        }
        char[] hex=new char[data.length*2];String digits="0123456789abcdef";
        for(int i=0;i<data.length;i++){int b=data[i]&255;hex[2*i]=digits.charAt(b>>>4);hex[2*i+1]=digits.charAt(b&15);}
        store.set("f:"+s,new String(hex));
    }
    synchronized void unlink(String p)throws IOException{
        String s=rel(p);if(s.isEmpty()||store.get("f:"+s)==null)throw new IOException("Not a file");
        store.remove("f:"+s);
    }
    synchronized void rmdir(String p)throws IOException{
        String s=rel(p);if(s.isEmpty()||!directory(s)||list(p).length!=0)throw new IOException("Directory not empty or unavailable");
        store.remove("d:"+s);
    }
}
