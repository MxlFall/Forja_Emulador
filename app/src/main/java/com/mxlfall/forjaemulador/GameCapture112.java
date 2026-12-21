package com.mxlfall.forjaemulador;

import android.graphics.Bitmap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;

/** Flat, per-title sequence in the selected library. Never replace an existing PNG. */
public final class GameCapture112 {
    private GameCapture112(){}
    static String stem(String title){
        String name=title==null?"":title.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();
        while(name.startsWith("."))name=name.substring(1).trim();
        if(name.isEmpty())name="Jogo";
        if(name.length()>180)name=name.substring(0,name.offsetByCodePoints(0,Math.min(160,name.codePointCount(0,name.length()))));
        while(name.getBytes(StandardCharsets.UTF_8).length>180)name=name.substring(0,name.offsetByCodePoints(name.length(),-1));
        return name+" - captura";
    }
    public static File write(File dir,String title,Bitmap bitmap)throws IOException{
        if(dir==null||!"- Capturas de Tela".equalsIgnoreCase(dir.getName())||
            !dir.isDirectory()||!dir.equals(dir.getCanonicalFile())||!dir.canWrite())
            throw new IOException("Autorize a pasta de capturas do Forja.");
        if(bitmap==null||bitmap.isRecycled())throw new IOException("Tela indisponível.");
        String base=stem(title);
        int next=1;
        try(DirectoryStream<Path> entries=Files.newDirectoryStream(dir.toPath())){
            for(Path path:entries){
                String name=path.getFileName().toString();
                if(!name.startsWith(base)||!name.endsWith(".png")||name.length()<=base.length()+4)continue;
                String suffix=name.substring(base.length(),name.length()-4);
                if(suffix.matches("[0-9]{3,8}"))next=Math.max(next,Integer.parseInt(suffix)+1);
            }
        }
        for(;next<=99999999;next++){
            File target=new File(dir,base+String.format(Locale.ROOT,"%03d.png",next));
            OutputStream created;
            try{created=Files.newOutputStream(target.toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);}
            catch(FileAlreadyExistsException taken){continue;}
            boolean success=false;
            try{
                try(OutputStream out=new BufferedOutputStream(created)){
                    if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Falha ao salvar a imagem.");
                }
                if(target.length()==0)throw new IOException("Imagem vazia.");
                success=true;
                return target;
            }finally{
                if(!success)Files.deleteIfExists(target.toPath());
            }
        }
        throw new IOException("Limite de capturas atingido.");
    }
}
