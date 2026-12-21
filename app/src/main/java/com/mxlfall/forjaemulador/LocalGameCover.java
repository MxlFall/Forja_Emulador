package com.mxlfall.forjaemulador;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.*;
import java.util.Arrays;

/** Read a small preview from conventional cover names only, without modifying game files. */
final class LocalGameCover {
    private static final String[] EXT={".png",".jpg",".jpeg",".webp"};
    static String named(File dir,String base){
        if(dir==null||base.isEmpty()||base.contains("/")||base.contains("\\")||base.indexOf(0)>=0)return "";
        CoverNames names=new CoverNames(dir);
        for(String ext:EXT){
            File file=names.find(base+ext);
            if(file!=null){
                String image=thumbnail(file);
                if(!image.isEmpty())return image;
            }
        }
        return "";
    }
    static String find(File root,String system)throws IOException{
        boolean vn="vn".equals(system);
        File game=vn?VnLaunchSource.gameDirectory(root):root;
        if(game==null||!vn&&(!"rpgm".equals(system)||PcGameValidator.rpg(root).isEmpty()))return "";
        File content=vn?game:PcGameValidator.modern(root).isEmpty()?PcGameValidator.directory(root,"www"):root;
        File secondary=content==root?null:content;
        CoverNames primaryNames=new CoverNames(root), secondaryNames=new CoverNames(secondary);
        for(String name:new String[]{"cover","capa","poster","folder","boxart"}){
            for(CoverNames dir:new CoverNames[]{primaryNames,secondaryNames}){
                for(String ext:EXT){
                    File file=dir.find(name+ext);
                    String image=file==null?"":thumbnail(file);
                    if(!image.isEmpty())return image;
                }
            }
        }
        if(vn){
            String image=named(PcGameValidator.directory(game,"gui"),"main_menu");
            if(!image.isEmpty())return image;
        }else if(content!=null){
            File img=PcGameValidator.directory(content,"img");
            String image=named(PcGameValidator.directory(img,"titles1"),RpgMetadata.titleImage(content));
            if(!image.isEmpty())return image;
        }
        for(String name:new String[]{"icon","window_icon"}){
            for(File dir:new File[]{root,secondary}){
                String image=named(dir,name);
                if(!image.isEmpty())return image;
            }
        }
        if(content!=null)for(String relative:vn?new String[]{"gui/window_icon.png","gui/icon.png"}:
                new String[]{"icon/icon.png","img/system/Icon.png"}){
            String[] parts=relative.split("/");
            File dir=content;
            for(int p=0;p<parts.length-1&&dir!=null;p++){
                File next=new CoverNames(dir).find(parts[p]);
                dir=next!=null&&next.isDirectory()?next:null;
            }
            File file=new CoverNames(dir).find(parts[parts.length-1]);
            String image=file==null?"":thumbnail(file);
            if(!image.isEmpty())return image;
        }
        return "";
    }
    // Exact conventional name wins. Case-insensitive fallback is bounded and
    // rejects ambiguous case variants instead of depending on directory order.
    private static final class CoverNames {
        final File root;
        java.util.Map<String,File> names;
        CoverNames(File root){this.root=root;}
        File find(String name){
            if(root==null||!root.isDirectory()||!PcGameValidator.safe(root))return null;
            File exact=new File(root,name);
            if(exact.exists()&&PcGameValidator.safe(exact))return exact;
            if(names==null){
                names=new java.util.HashMap<>();
                java.util.Set<String> ambiguous=new java.util.HashSet<>();
                int count=0;
                try(java.nio.file.DirectoryStream<java.nio.file.Path> children=java.nio.file.Files.newDirectoryStream(root.toPath())){
                    for(java.nio.file.Path child:children){
                        if(++count>4096){names.clear();break;}
                        File f=child.toFile();
                        if(!PcGameValidator.safe(f))continue;
                        String key=f.getName().toLowerCase(java.util.Locale.ROOT);
                        if(ambiguous.contains(key))continue;
                        if(names.containsKey(key)){names.remove(key);ambiguous.add(key);}
                        else names.put(key,f);
                    }
                }catch(IOException|RuntimeException e){names.clear();}
            }
            return names.get(name.toLowerCase(java.util.Locale.ROOT));
        }
    }
    static void storeOriginal(File covers,String encoded)throws IOException{
        File file=GameTree106.child(covers,"forja-original.webp");
        if(file.exists()||encoded.length()>131072)return;
        byte[] bytes=Base64.decode(encoded,Base64.NO_WRAP);
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(!"image/webp".equals(bounds.outMimeType)||bounds.outWidth<1||bounds.outHeight<1||
            bounds.outWidth>240||bounds.outHeight>240)return;
        File temp=File.createTempFile(".forja-cover-",".part",covers);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
            GameTree106.publish(temp,file,false);
        }finally{temp.delete();}
    }
    static String thumbnail(File file){
        if(!file.isFile()||file.length()>20*1024*1024||!PcGameValidator.safe(file))return "";
        Bitmap bitmap=null;
        try(FileInputStream input=new FileInputStream(file)){
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inJustDecodeBounds=true;
            BitmapFactory.decodeStream(input,null,options);
            if(options.outWidth<1||options.outHeight<1||options.outWidth>8192||options.outHeight>8192||
                    !Arrays.asList("image/png","image/jpeg","image/webp").contains(options.outMimeType))return "";
            options.inJustDecodeBounds=false;options.inSampleSize=1;
            while(Math.max(options.outWidth,options.outHeight)>240*options.inSampleSize)options.inSampleSize*=2;
            input.getChannel().position(0);
            bitmap=BitmapFactory.decodeStream(input,null,options);
            if(bitmap==null)return "";
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(!bitmap.compress(Bitmap.CompressFormat.WEBP,85,out)||out.size()>96*1024)return "";
            return "data:image/webp;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
        }catch(IOException|RuntimeException ignored){return "";}
        finally{if(bitmap!=null)bitmap.recycle();}
    }
}
