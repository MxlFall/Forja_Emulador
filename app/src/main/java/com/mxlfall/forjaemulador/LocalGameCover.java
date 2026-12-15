package com.mxlfall.forjaemulador;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.*;
import java.util.Arrays;

/** Read a small preview from conventional cover names only, without modifying game files. */
final class LocalGameCover {
    private static final String[] EXT={".png",".jpg",".jpeg",".webp"};
    static String find(File root,String system)throws IOException{
        boolean vn="vn".equals(system);
        File game=vn?VnLaunchSource.gameDirectory(root):root;
        if(game==null||!vn&&(!"rpgm".equals(system)||PcGameValidator.rpg(root).isEmpty()))return "";
        File content=vn?game:PcGameValidator.modern(root).isEmpty()?PcGameValidator.directory(root,"www"):root;
        for(String name:new String[]{"cover","capa","poster","folder","boxart","icon","window_icon"}){
            for(File dir:new File[]{root,content==root?null:content}){
                if(dir==null)continue;
                for(String ext:EXT){
                    String image=thumbnail(new File(dir,name+ext));
                    if(!image.isEmpty())return image;
                }
            }
        }
        if(content!=null)for(String relative:vn?new String[]{"gui/window_icon.png","gui/icon.png"}:
                new String[]{"icon/icon.png","img/system/Icon.png"}){
            String image=thumbnail(new File(content,relative));
            if(!image.isEmpty())return image;
        }
        return "";
    }
    private static String thumbnail(File file){
        if(!file.isFile()||file.length()>6*1024*1024||!PcGameValidator.safe(file))return "";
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
