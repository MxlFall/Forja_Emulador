package com.mxlfall.forja;

import java.io.*;
import java.nio.file.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Structural slot lookup. The state is required; its preview is not a save. */
final class RetroSlotIndex127 {
    private RetroSlotIndex127(){}
    static String resolve(File root,int slot)throws IOException{
        if(slot<1||slot>7)throw new IOException("Slot inválido");
        if(!root.isDirectory())throw new IOException("Pasta de estados indisponível");
        File pointer=new File(root,"slot-"+slot+".current");
        // Only a positively absent pointer is an empty slot; a broken link,
        // inaccessible entry or malformed pointer must never allow replacement.
        if(Files.notExists(pointer.toPath(),NOFOLLOW_LINKS))return null;
        if(!directFile(root,pointer)||pointer.length()<=2||pointer.length()>128)
            throw new IOException("Índice de slot inválido");
        try(DataInputStream in=new DataInputStream(Files.newInputStream(pointer.toPath(),NOFOLLOW_LINKS))){
            String base=in.readUTF();
            if(!base.matches("slot-"+slot+"-[a-f0-9-]{36}")||in.read()!=-1)
                throw new IOException("Índice de slot inválido");
            File state=new File(root,base+".state");
            if(!directFile(root,state)||state.length()==0)
                throw new IOException("Estado do slot indisponível");
            return base;
        }
    }
    static boolean directFile(File root,File file)throws IOException{
        return Files.isRegularFile(file.toPath(),NOFOLLOW_LINKS)&&
            file.getCanonicalFile().equals(new File(root.getCanonicalFile(),file.getName()));
    }
    // Ignore missing, oversized or redirected previews. Limit bytes while
    // reading too, since an external file may change after the size check.
    static byte[] preview(File root,File image)throws IOException{
        if(!directFile(root,image)||image.length()<8||image.length()>1024*1024)return null;
        try(InputStream in=Files.newInputStream(image.toPath(),NOFOLLOW_LINKS);
            ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n,total=0;
            while((n=in.read(buf))!=-1){
                if((total+=n)>1024*1024)return null;
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
}
