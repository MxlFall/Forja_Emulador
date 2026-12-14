package com.mxlfall.forja;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Per-game, per-engine save strings. No path, file API, or arbitrary command exposed to JS. */
final class RpgWebSaves {
    static final int MAX_VALUE=8*1024*1024, MAX_FILES=128;
    static final long MAX_TOTAL=128L*1024*1024;
    private final File root;
    RpgWebSaves(File folder)throws IOException{
        root=folder.getCanonicalFile();
        if(!folder.getAbsoluteFile().equals(root)||!root.isDirectory())throw new IOException("Pasta de saves inválida.");
    }
    static String encodeKey(String key)throws IOException{
        if(key==null||key.isEmpty()||key.indexOf('\0')>=0)throw new IOException("Chave inválida.");
        byte[] bytes=key.getBytes(StandardCharsets.UTF_8);
        // 100 bytes -> 200 hex chars + extension, below common 255 byte filename limits.
        if(bytes.length>100)throw new IOException("Chave de save muito longa.");
        StringBuilder out=new StringBuilder();
        for(byte b:bytes){int n=b&255;out.append("0123456789abcdef".charAt(n>>>4)).append("0123456789abcdef".charAt(n&15));}
        return out.toString()+".save";
    }
    static String decodeKey(String name)throws IOException{
        if(!name.matches("(?:[0-9a-f]{2}){1,100}\\.save"))throw new IOException("Nome inválido.");
        String h=name.substring(0,name.length()-5);
        byte[] b=new byte[h.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(h.substring(i*2,i*2+2),16);
        String key=new String(b,StandardCharsets.UTF_8);
        if(!encodeKey(key).equals(name))throw new IOException("Chave inválida.");
        return key;
    }
    private File file(String key)throws IOException{
        File f=new File(root,encodeKey(key));
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile())||!root.equals(f.getCanonicalFile().getParentFile()))
            throw new IOException("Caminho de save inválido.");
        return f;
    }
    private File[] saved()throws IOException{
        File[] list=root.listFiles(f->f.getName().matches("(?:[0-9a-f]{2}){1,100}\\.save"));
        if(list==null)throw new IOException("Saves inacessíveis.");
        if(list.length>MAX_FILES)throw new IOException("Limite de saves excedido.");
        for(File f:list)if(!f.isFile()||!f.getAbsoluteFile().equals(f.getCanonicalFile())||f.length()>MAX_VALUE)
            throw new IOException("Save inválido.");
        return list;
    }
    synchronized String get(String key)throws IOException{
        File f=file(key);
        if(!f.exists())return null;
        if(!f.isFile()||f.length()>MAX_VALUE)throw new IOException("Save inválido.");
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1){if(out.size()+n>MAX_VALUE)throw new IOException("Save excede limite.");out.write(buffer,0,n);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    synchronized void set(String key,String value)throws IOException{
        if(value==null||value.length()>MAX_VALUE)throw new IOException("Save excede limite.");
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX_VALUE)throw new IOException("Save excede limite.");
        File dest=file(key);
        File[] list=saved();long total=bytes.length;
        for(File f:list)if(!f.equals(dest))total+=f.length();
        if((!dest.exists()&&list.length>=MAX_FILES)||total>MAX_TOTAL)throw new IOException("Limite de armazenamento do jogo.");
        File temp=File.createTempFile(".forja-save-",".tmp",root);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
            if(!temp.renameTo(dest))throw new IOException("Não foi possível gravar o save.");
        }finally{temp.delete();}
    }
    synchronized void preview(String key,byte[] png)throws IOException{
        File save=file(key);
        File dest=new File(root,save.getName().substring(0,save.getName().length()-5)+".png");
        if(!dest.getAbsoluteFile().equals(dest.getCanonicalFile()))throw new IOException("Miniatura inválida.");
        if(png==null){if(dest.isFile()&&!dest.delete())throw new IOException("Miniatura não removida.");return;}
        if(!save.isFile()||png.length<8||png.length>90000)throw new IOException("Miniatura inválida.");
        byte[] signature={(byte)137,80,78,71,13,10,26,10};
        for(int i=0;i<8;i++)if(png[i]!=signature[i])throw new IOException("PNG inválido.");
        if(dest.isFile()&&dest.length()==png.length&&java.util.Arrays.equals(java.nio.file.Files.readAllBytes(dest.toPath()),png))return;
        File temp=File.createTempFile(".forja-preview-",".tmp",root);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(png);out.getFD().sync();}
            if(!temp.renameTo(dest))throw new IOException("Não foi possível gravar miniatura.");
        }finally{temp.delete();}
    }
    synchronized void remove(String key)throws IOException{
        File f=file(key);
        if(f.exists()&&(!f.isFile()||!f.delete()))throw new IOException("Não foi possível excluir o save.");
    }
    synchronized String[] keys()throws IOException{
        ArrayList<String> keys=new ArrayList<>();
        for(File f:saved())keys.add(decodeKey(f.getName()));
        Collections.sort(keys);return keys.toArray(new String[0]);
    }
}
