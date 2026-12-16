package com.mxlfall.forja;

import android.graphics.Bitmap;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.UUID;

/** Worker-only. An immutable state/image pair becomes visible with a single pointer swap. */
final class RetroSaves {
    final File root;
    final String rom,format;
    private final byte[][] last=new byte[2][];
    RetroSaves(File root,String rom,String version)throws IOException{
        this.root=root;this.rom=rom;format="state-v1/"+version;
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Sem acesso aos saves");
    }
    interface Writer {void write(DataOutputStream out)throws Exception;}
    static void atomic(File dest,Writer writer)throws Exception{
        File temp=File.createTempFile("tmp-",".partial",dest.getParentFile());
        try{
            try(FileOutputStream f=new FileOutputStream(temp);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(f))){
                writer.write(out);out.flush();f.getFD().sync();
            }
            Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{temp.delete();}
    }
    private void write(File file,String type,byte[] data)throws Exception{
        if(data==null||data.length==0)throw new IOException("Sem dados do núcleo");
        atomic(file,out->{
            out.writeUTF(type);out.writeUTF(rom);out.writeInt(data.length);
            out.write(MessageDigest.getInstance("SHA-256").digest(data));out.write(data);
        });
    }
    private byte[] read(File file,String type)throws Exception{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            if(!type.equals(in.readUTF())||!rom.equals(in.readUTF()))throw new IOException("Jogo ou versão incompatível");
            int size=in.readInt();
            if(size<1||size>24*1024*1024)throw new IOException("Tamanho inválido");
            byte[] digest=new byte[32],data=new byte[size];in.readFully(digest);in.readFully(data);
            if(in.read()!=-1||!MessageDigest.isEqual(digest,MessageDigest.getInstance("SHA-256").digest(data)))
                throw new IOException("Save corrompido");
            return data;
        }
    }
    void battery(boolean restore)throws Exception{
        for(int id=0;id<2;id++){
            String type=id==0?"sram":"rtc";
            File file=new File(root,"cart."+type);
            if(restore){
                if(file.exists()){
                    last[id]=read(file,type);
                    if(!RetroNative.put(id,last[id]))throw new IOException("Memória incompatível");
                }
            }else{
                byte[] value=RetroNative.get(id);
                if(value!=null&&!Arrays.equals(last[id],value)){write(file,type,value);last[id]=value;}
            }
        }
    }
    static final class Pair {
        final File state,image;
        Pair(File root,String base){state=new File(root,base+".state");image=new File(root,base+".png");}
        void remove(){state.delete();image.delete();}
    }
    private File pointer(int slot){return new File(root,"slot-"+slot+".current");}
    Pair current(int slot)throws IOException{
        File p=pointer(slot);
        if(!p.exists())return null;
        try(DataInputStream in=new DataInputStream(new FileInputStream(p))){
            String base=in.readUTF();
            if(!base.matches("slot-"+slot+"-[a-f0-9-]{36}"))throw new IOException("Índice inválido");
            return new Pair(root,base);
        }
    }
    void save(int slot,Bitmap frame)throws Exception{
        Pair old=current(slot);
        String base="slot-"+slot+"-"+UUID.randomUUID();
        Pair pair=new Pair(root,base);
        try{
            write(pair.state,format,RetroNative.get(2));
            Bitmap preview=Bitmap.createScaledBitmap(frame,160,Math.max(1,160*frame.getHeight()/frame.getWidth()),true);
            atomic(pair.image,out->{if(!preview.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();});
            atomic(pointer(slot),out->out.writeUTF(base));
        }catch(Exception e){pair.remove();throw e;}
        if(old!=null)old.remove();
    }
    void load(int slot)throws Exception{
        Pair pair=current(slot);
        if(pair==null)throw new IOException("Slot vazio");
        byte[] data=read(pair.state,format),previous=RetroNative.get(2);
        if(!RetroNative.put(2,data)){
            if(previous!=null)RetroNative.put(2,previous);
            throw new IOException("Estado rejeitado");
        }
    }
    private File resumeFile(){return new File(root,"continue.state");}
    void checkpoint()throws Exception{write(resumeFile(),format,RetroNative.get(2));}
    void abandon()throws IOException{
        File f=resumeFile();
        if(f.exists())Files.move(f.toPath(),new File(root,"previous.state").toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    boolean resume()throws Exception{
        if(!resumeFile().isFile())return false;
        byte[] state=read(resumeFile(),format),initial=RetroNative.get(2);
        if(initial==null)throw new IOException("Motor ainda não está pronto");
        if(!RetroNative.put(2,state)){
            if(!RetroNative.put(2,initial))throw new IllegalStateException("Falha ao recuperar estado inicial");
            throw new IOException("Estado rejeitado");
        }
        return true;
    }
    void delete(int slot)throws IOException{
        Pair old=current(slot);
        if(old!=null){Files.delete(pointer(slot).toPath());old.remove();}
    }
}
