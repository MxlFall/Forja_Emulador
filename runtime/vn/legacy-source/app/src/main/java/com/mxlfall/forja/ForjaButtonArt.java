package com.mxlfall.forja;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Button artwork only. Selecting artwork never changes the bound command. */
final class ForjaButtonArt {
    private static final String PACK="forja-art/Forja_Botoes.zip";
    private final Context context;
    private static volatile Map<String,String> aliases;
    private static synchronized Map<String,String> aliases(Context c){
        if(aliases!=null)return aliases;
        Map<String,String> map=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(c.getAssets().open(PACK))){
            ZipEntry e;while((e=zip.getNextEntry())!=null)if("migracao_v4.json".equals(e.getName())){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                while((n=zip.read(buf))!=-1){if(out.size()+n>1024*1024)return Collections.emptyMap();out.write(buf,0,n);}
                org.json.JSONObject json=new org.json.JSONObject(new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                if(json.length()>2048)return Collections.emptyMap();
                Iterator<String> keys=json.keys();while(keys.hasNext()){String key=keys.next(),value=json.optString(key,"");if(selectable(value))map.put(key,value);}break;
            }
        }catch(Exception ignored){return Collections.emptyMap();}
        aliases=Collections.unmodifiableMap(map);return aliases;
    }
    private final SortedSet<String> entries=new TreeSet<>();
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(4*1024*1024){
        @Override protected int sizeOf(String key,Bitmap b){return b.getAllocationByteCount();}
    };
    ForjaButtonArt(Context c){context=c.getApplicationContext();}
    static boolean selectable(String path){
        return path!=null&&path.matches("(?:0[2-9]|1[0-7])_[a-z_]+/(?:[a-z0-9_]+/)*[a-z0-9_]+\\.png");
    }
    private void index(){
        if(!entries.isEmpty())return;
        try{
            File root=ForjaButtonFiles.current(context);
            if(root!=null)scan(root,root,0);
        }catch(IOException ignored){}
        if(entries.isEmpty())try(ZipInputStream zip=new ZipInputStream(context.getAssets().open(PACK))){
            ZipEntry e;while((e=zip.getNextEntry())!=null)if(!e.isDirectory()&&selectable(e.getName()))entries.add(e.getName());
        }catch(IOException ignored){}
    }
    private void scan(File root,File dir,int depth)throws IOException{
        if(depth>5||entries.size()>1000)return;
        File[] children=dir.listFiles();if(children==null)return;
        String prefix=root.getCanonicalPath()+File.separator;
        for(File f:children){
            String canonical=f.getCanonicalPath();
            if(!canonical.startsWith(prefix)||!canonical.equals(f.getAbsolutePath()))continue;
            if(f.isDirectory())scan(root,f,depth+1);
            else{
                String path=canonical.substring(prefix.length()).replace(File.separatorChar,'/');
                if(selectable(path))entries.add(path);
            }
        }
    }
    List<String> categories(){
        index();TreeSet<String> result=new TreeSet<>();
        for(String path:entries)result.add(path.substring(0,path.indexOf('/')));
        return new ArrayList<>(result);
    }
    List<String> inCategory(String category){
        index();List<String> result=new ArrayList<>();
        for(String path:entries)if(path.startsWith(category+"/"))result.add(path);
        return result;
    }
    Bitmap load(String path){
        if(path==null)return null;
        if(!selectable(path)){
            if(!path.matches("[a-z0-9_]+(/[a-z0-9_]+)*[.]png"))return null;
            String next=aliases(context).get(path);if(next!=null)return load(next);
            return null;
        }
        Bitmap b=cache.get(path);if(b!=null)return b;
        try{
            File root=ForjaButtonFiles.current(context);
            if(root!=null){
                File f=new File(root,path);
                if(f.isFile()&&f.getCanonicalPath().equals(f.getAbsolutePath())&&f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator)){
                    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);
                    if(o.outWidth>0&&o.outHeight>0&&o.outWidth<=4096&&o.outHeight<=4096){
                        o.inSampleSize=sample(o);o.inJustDecodeBounds=false;b=BitmapFactory.decodeFile(f.getPath(),o);
                    }
                }
            }
            if(b==null)try(ZipInputStream zip=new ZipInputStream(context.getAssets().open(PACK))){
                ZipEntry e;while((e=zip.getNextEntry())!=null)if(path.equals(e.getName())){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
                    while((n=zip.read(buffer))!=-1){if(bytes.size()+n>4*1024*1024)return null;bytes.write(buffer,0,n);}
                    byte[] data=bytes.toByteArray();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(data,0,data.length,o);
                    if(o.outWidth>0&&o.outHeight>0&&o.outWidth<=4096&&o.outHeight<=4096){o.inSampleSize=sample(o);o.inJustDecodeBounds=false;b=BitmapFactory.decodeByteArray(data,0,data.length,o);}break;
                }
            }
        }catch(IOException|RuntimeException ignored){}
        if(b!=null)cache.put(path,b);return b;
    }
    private static int sample(BitmapFactory.Options o){
        int n=1;while(Math.max(o.outWidth,o.outHeight)/n>512)n*=2;return n;
    }
}
