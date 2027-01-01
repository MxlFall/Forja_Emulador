package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.UUID;

/** Atomically publishes a PSP state and its slot pointer; a broken pointer
 * is neither an empty slot nor permission to overwrite a save. */
final class PspStates146 {
    final File root;
    final PspSlot142 codec;
    PspStates146(File root,String core,String game){this.root=root;codec=new PspSlot142(core,game);}
    private File pointer(int slot)throws IOException{
        if(slot<1||slot>7||!root.equals(root.getCanonicalFile())||!root.isDirectory())throw new IOException("Slot PSP inválido");
        File f=new File(root,"slot-"+slot+".current");
        if(!f.equals(f.getCanonicalFile())||Files.isSymbolicLink(f.toPath()))throw new IOException("Índice PSP redirecionado");
        return f;
    }
    String state(int slot)throws IOException{
        File p=pointer(slot);
        if(Files.notExists(p.toPath(),LinkOption.NOFOLLOW_LINKS))return null;
        if(!p.isFile()||p.length()<3||p.length()>128)throw new IOException("Índice PSP inválido");
        try(DataInputStream in=new DataInputStream(Files.newInputStream(p.toPath(),LinkOption.NOFOLLOW_LINKS))){
            String base=in.readUTF();
            if(!base.matches("slot-"+slot+"-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||in.read()!=-1)throw new IOException("Índice PSP inválido");
            codec.verify(root,base+".state");
            return base+".state";
        }
    }
    void write(int slot,ByteBuffer data,boolean replace)throws IOException{
        String previous=state(slot);
        if(previous!=null&&!replace)throw new IOException("Slot ocupado");
        // Keep the published pointer stable. The codec verifies the existing
        // slot above and commits via fsync + atomic replacement, so an
        // interrupted overwrite still leaves the previous state readable.
        if(previous!=null){
            codec.write(root,previous,data);
            return;
        }
        String base="slot-"+slot+"-"+UUID.randomUUID();
        codec.write(root,base+".state",data);
        Path temp=Files.createTempFile(root.toPath(),".forja-index-",".tmp");
        try{
            try(FileOutputStream f=new FileOutputStream(temp.toFile());DataOutputStream out=new DataOutputStream(f)){
                out.writeUTF(base);out.flush();f.getFD().sync();
            }
            File p=pointer(slot);
            if(!java.util.Objects.equals(previous,state(slot)))throw new IOException("Slot alterado externamente");
            Files.move(temp,p.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
    }
    ByteBuffer read(int slot)throws IOException{
        return read(slot,ByteBuffer::allocateDirect);
    }
    ByteBuffer read(int slot,PspSlot142.Allocator allocator)throws IOException{
        String name=state(slot);
        if(name==null)throw new IOException("Slot vazio");
        return codec.read(root,name,allocator);
    }
}
