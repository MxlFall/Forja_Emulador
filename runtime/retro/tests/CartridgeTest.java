package com.mxlfall.forjaemulador;
import com.mxlfall.forja.Cartridges;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

public final class CartridgeTest {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("cart").toFile();
        for(String sys:new String[]{"nes","snes"}){
            boolean snes=sys.equals("snes");String name=snes?"test.sfc":"test.nes";
            byte[] bytes=snes?Cartridges.snes():Cartridges.nes();
            if(snes){
                byte[] header=new byte[bytes.length+512];
                System.arraycopy(bytes,0,header,512,bytes.length);
                Cartridge105 c=Cartridge105.prepare(root,new ByteArrayInputStream(header),sys,"copy.smc");
                if(!"FORJA INPUT TEST".equals(c.title))throw new AssertionError();
            }else bytes[7]=8; // NES 2.0
            Cartridge105 c=Cartridge105.prepare(root,new ByteArrayInputStream(bytes),sys,name);
            if(c.hash.length()!=64||Cartridge105.accepts(sys,"game.bin"))throw new AssertionError();
            for(byte[] bad:new byte[][]{new byte[0],new byte[bytes.length],Arrays.copyOf(bytes,bytes.length/2)}){
                try{Cartridge105.prepare(root,new ByteArrayInputStream(bad),sys,name);throw new AssertionError();}
                catch(Cartridge105.Invalid expected){}
            }
        }
        for(String ext:new String[]{"fds","unf","unif"}){
            byte[] bytes=ext.equals("fds")?com.mxlfall.forja.Formats.disk():com.mxlfall.forja.Formats.unif();
            Cartridge105.prepare(root,new ByteArrayInputStream(bytes),"nes","probe."+ext);
            try{Cartridge105.prepare(root,new ByteArrayInputStream(bytes,0,bytes.length-1),"nes","probe."+ext);throw new AssertionError();}
            catch(Cartridge105.Invalid expected){}
        }
        // Scan original files, not just prepared lowercase temporary names.
        for(String ext:new String[]{"FDS","UNF","UNIF"}){
            byte[] bytes=ext.equals("FDS")?com.mxlfall.forja.Formats.disk():com.mxlfall.forja.Formats.unif();
            File original=new File(root,"probe."+ext);
            Files.write(original.toPath(),bytes);
            Cartridge105.inspect(original,true);
        }
        byte[] base=com.mxlfall.forja.Formats.unif();
        File named=new File(root,"named.UNIF");
        byte[] title="FORJA UNIF TEST\0".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        buffer.write(base);
        DataOutputStream chunks=new DataOutputStream(buffer);
        chunks.writeInt(0x4e414d45);chunks.writeInt(Integer.reverseBytes(title.length));chunks.write(title);
        Files.write(named.toPath(),buffer.toByteArray());
        if(!"FORJA UNIF TEST".equals(Cartridge105.inspect(named,true)))throw new AssertionError("UNIF name");
        chunks.writeInt(0x4e414d45);chunks.writeInt(Integer.reverseBytes(5));chunks.writeBytes("OTHER");
        Files.write(named.toPath(),buffer.toByteArray());
        if(!Cartridge105.inspect(named,true).isEmpty())throw new AssertionError("ambiguous name");
        byte[] z=com.mxlfall.forja.N64Probe.image();
        String canonical=null;
        for(int flip:new int[]{0,1,3}){
            byte[] copy=new byte[z.length];
            for(int i=0;i<z.length;i++)copy[i]=z[i^flip];
            String ext=flip==0?"z64":flip==1?"v64":"n64";
            Cartridge105 c=Cartridge105.prepare(root,new ByteArrayInputStream(copy),"n64","test."+ext);
            if(canonical==null)canonical=c.hash;
            if(!c.hash.equals(canonical)||!c.title.equals("FORJA VI AND SI TEST")||!Arrays.equals(z,Files.readAllBytes(c.file.toPath())))throw new AssertionError("byte order");
            if(!"NTSC".equals(Cartridge105.header64(c.file)[1]))throw new AssertionError("region");
            copy[0]^=1;
            try{Cartridge105.prepare(root,new ByteArrayInputStream(copy),"n64","test."+ext);throw new AssertionError();}
            catch(Cartridge105.Invalid expected){}
        }
        for(File file:root.listFiles())file.delete();root.delete();
        System.out.println("Cartridge import: NES 2.0, SNES, copier, invalid and truncated passed");
    }
}
