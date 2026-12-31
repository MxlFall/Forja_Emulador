package com.mxlfall.forja;

import android.graphics.Bitmap;
import java.io.*;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.UUID;

/** Worker-only. An immutable state/image pair becomes visible with a single pointer swap. */
final class RetroSaves {
    final File root,slots;
    private final File recovery;
    final String rom,format;
    private final byte[][] last=new byte[2][];
    RetroSaves(File root,String rom,String version)throws IOException{
        this(root,root,rom,version);
    }
    RetroSaves(File root,File recovery,String rom,String version)throws IOException{
        this.root=root;this.recovery=recovery;this.rom=rom;format="state-v1/"+version;
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Sem acesso aos saves");
        File parent=root.getParentFile();
        slots=parent!=null&&"Saves".equals(parent.getName())&&"Retro".equals(root.getName())&&new File(parent,".forja-159").isFile()
            ?new File(parent.getParentFile(),"Slots"):root;
        if(!slots.equals(slots.getCanonicalFile())||!slots.isDirectory())throw new IOException("Pasta de slots indisponível");
        if(!recovery.isDirectory()&&!recovery.mkdirs())throw new IOException("Sem acesso à continuidade");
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
    private File pointer(int slot){return new File(slots,"slot-"+slot+".current");}
    Pair current(int slot)throws IOException{
        String base=RetroSlotIndex127.resolve(slots,slot);
        return base==null?null:new Pair(slots,base);
    }
    // An image may be missing or damaged without invalidating the state.
    Bitmap preview127(Pair pair){
        try{
            byte[] bytes=RetroSlotIndex127.preview(slots,pair.image);
            if(bytes==null)return null;
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
            bounds.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
            if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>1024||bounds.outHeight>1024||
                (long)bounds.outWidth*bounds.outHeight>262144)return null;
            return android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length);
        }catch(IOException|RuntimeException invalid){return null;}
    }

    private void writeState(File dest)throws Exception{
        if(!format.contains("mupen64plus-libretro-nx")){write(dest,format,RetroNative.get(2));return;}
        try{
            ByteBuffer buffer=RetroNative.stateBuffer(true);
            if(buffer==null)throw new IOException("Falha ao capturar o estado");
            MessageDigest md=MessageDigest.getInstance("SHA-256");md.update(buffer.duplicate());
            atomic(dest,out->{
                out.writeUTF(format);out.writeUTF(rom);out.writeInt(buffer.remaining());out.write(md.digest());
                byte[] chunk=new byte[65536];
                while(buffer.hasRemaining()){
                    int n=Math.min(buffer.remaining(),chunk.length);
                    buffer.get(chunk,0,n);out.write(chunk,0,n);
                }
            });
        }finally{RetroNative.releaseState();}
    }
    private void restoreState(File file)throws Exception{
        if(!format.contains("mupen64plus-libretro-nx")){
            byte[] data=read(file,format),previous=RetroNative.get(2);
            if(previous==null)throw new IOException("Motor ainda não está pronto");
            if(!RetroNative.put(2,data)){
                if(!RetroNative.put(2,previous))throw new IllegalStateException("Falha ao recuperar estado inicial");
                throw new IOException("Estado rejeitado");
            }
            return;
        }
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            if(!format.equals(in.readUTF())||!rom.equals(in.readUTF()))throw new IOException("Jogo ou versão incompatível");
            int size=in.readInt();
            ByteBuffer buffer=RetroNative.stateBuffer(false);
            if(buffer==null||size!=buffer.capacity())throw new IOException("Tamanho incompatível");
            byte[] expected=new byte[32],chunk=new byte[65536];in.readFully(expected);
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            while(buffer.hasRemaining()){
                int n=Math.min(buffer.remaining(),chunk.length);
                in.readFully(chunk,0,n);md.update(chunk,0,n);buffer.put(chunk,0,n);
            }
            if(in.read()!=-1||!MessageDigest.isEqual(md.digest(),expected))throw new IOException("Estado danificado");
            RetroNative.applyState();
        }finally{RetroNative.releaseState();}
    }
    // Read a portable Forja state without trusting its filename or touching a slot.
    PortableState109 portable109(){return new PortableState109(format,rom);}
    void inspect109(File file)throws Exception{
        int size=portable109().verify(file);
        try{
            ByteBuffer buffer=RetroNative.stateBuffer(false);
            if(buffer==null||size!=buffer.capacity())throw new IOException("Tamanho incompatível");
        }finally{RetroNative.releaseState();}
    }
    // Publish the original bytes with a neutral thumbnail. No game is loaded for a copy.
    void copyImported109(File file,int slot,byte[] thumbnail)throws Exception{
        if(slot<1||slot>6||thumbnail.length==0||current(slot)!=null)throw new IOException("Slot indisponível");
        String base="slot-"+slot+"-"+UUID.randomUUID();
        Pair pair=new Pair(slots,base);
        try{
            atomic(pair.state,out->Files.copy(file.toPath(),out));
            inspect109(pair.state);
            atomic(pair.image,out->out.write(thumbnail));
            if(current(slot)!=null)throw new IOException("Slot ocupado");
            atomic(pointer(slot),out->out.writeUTF(base));
        }catch(Exception failure){pair.remove();throw failure;}
    }
    void loadImported109(File file)throws Exception{
        inspect109(file);
        restoreState(file);
    }
    void save(int slot,Bitmap frame)throws Exception{
        Pair old=current(slot);
        String base="slot-"+slot+"-"+UUID.randomUUID();
        Pair pair=new Pair(slots,base);
        try{
            writeState(pair.state);
            Bitmap preview=Bitmap.createScaledBitmap(frame,160,Math.max(1,160*frame.getHeight()/frame.getWidth()),true);
            try{atomic(pair.image,out->{if(!preview.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();});}
            finally{if(preview!=frame)preview.recycle();}
            atomic(pointer(slot),out->out.writeUTF(base));
        }catch(Exception e){pair.remove();throw e;}
        if(old!=null)old.remove();
    }
    void load(int slot)throws Exception{
        Pair pair=current(slot);
        if(pair==null)throw new IOException("Slot vazio");
        restoreState(pair.state);
    }
    // Package visibility permits the instrumentation to verify the actual checkpoint path.
    File resumeFile(){
        int tag=format.indexOf("/bios-");
        return new File(recovery,tag<0?"continue.state":"continue-"+format.substring(tag+6)+".state");
    }
    void checkpoint()throws Exception{writeState(resumeFile());}
    void abandon()throws IOException{
        File f=resumeFile();
        if(f.exists())Files.move(f.toPath(),new File(recovery,"previous.state").toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        if(!root.equals(recovery))try{atomic(new File(recovery,f.getName()+".retired"),out->out.writeByte(1));}
        catch(Exception e){if(e instanceof IOException)throw (IOException)e;throw new IOException(e);}
    }
    boolean resume()throws Exception{
        File f=resumeFile();
        if(!f.isFile()&&!root.equals(recovery)&&!new File(recovery,f.getName()+".retired").isFile())f=new File(root,f.getName());
        if(!f.isFile())return false;
        restoreState(f);
        return true;
    }
    void delete(int slot)throws IOException{
        Pair old=current(slot);
        if(old!=null){Files.delete(pointer(slot).toPath());old.remove();}
    }
}
