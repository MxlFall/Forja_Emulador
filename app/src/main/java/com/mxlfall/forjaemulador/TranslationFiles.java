package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.charset.StandardCharsets;
final class TranslationFiles {
    static File safeChild(File parent,String name)throws IOException{
        if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\")||name.indexOf(0)>=0)throw new IOException("Nome inválido");
        File f=new File(parent.getCanonicalFile(),name);if(!f.equals(f.getCanonicalFile()))throw new IOException("Caminho inválido");return f;
    }
    static File dir(File parent,String name)throws IOException{
        File f=safeChild(parent,name);if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Pasta indisponível");return f;
    }
    static String read(File f,int limit)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(n>limit-out.size())throw new IOException("Arquivo grande demais");out.write(b,0,n);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    static void write(File f,String text)throws IOException{
        android.util.AtomicFile a=new android.util.AtomicFile(f);FileOutputStream out=null;
        try{out=a.startWrite();out.write(text.getBytes(StandardCharsets.UTF_8));a.finishWrite(out);}
        catch(IOException e){if(out!=null)a.failWrite(out);throw e;}
    }
}
