package com.mxlfall.forjaemulador;
import com.mxlfall.forja.Cartridges;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

public final class CartridgeTest {
    private static RomCatalog108 catalog(String rows)throws IOException{
        return RomCatalog108.read(new ByteArrayInputStream(("forja-rom-catalog-v1\n"+rows).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    private static void catalog108()throws Exception{
        String a="a".repeat(64), b="b".repeat(64);
        String first="nes\t"+a+"\tTítulo original\t1.0\n";
        String other="snes\t"+a+"\tOutro jogo\t\n";
        RomCatalog108 exact=catalog(first+first+other);
        if(!"Título original".equals(exact.find("nes",a).title)||
           !"1.0".equals(exact.find("nes",a).version)||
           !"Outro jogo".equals(exact.find("snes",a).title)||
           exact.find("n64",a)!=null||exact.find("nes",b)!=null)
            throw new AssertionError("catalog exact system/hash and identical duplicate");
        RomCatalog108 conflict=catalog(first+"nes\t"+a+"\tConflito\t2.0\n"+first+other);
        if(conflict.find("nes",a)!=null||conflict.find("snes",a)==null)
            throw new AssertionError("catalog conflicts stay excluded");
        for(String invalid:new String[]{"nes\t"+a+"\t\t1.0", "nes\tbad\tTitle\t", "psp\t"+a+"\tTitle\t", "nes\t"+a+"\t"+"x".repeat(257)+"\t", "nes\t"+a+"\t Title\t"}){
            try{catalog(invalid);throw new AssertionError("catalog invalid row accepted");}
            catch(IOException expected){}
        }
        byte[] badComment=("forja-rom-catalog-v1\n#").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ByteArrayOutputStream malformed=new ByteArrayOutputStream();
        malformed.write(badComment);malformed.write(0xc3);malformed.write(0x28);
        try{RomCatalog108.read(new ByteArrayInputStream(malformed.toByteArray()));throw new AssertionError("catalog malformed UTF-8");}
        catch(IOException expected){}
        if(RomCatalog108.empty().find("nes",a)!=null)throw new AssertionError("catalog fallback");
        System.out.println("ROM catalog: exact matches, duplicates, conflicts, invalid records and UTF-8 passed");
    }
    public static void main(String[] args)throws Exception{
        catalog108();
        try(InputStream in=new FileInputStream("app/src/main/assets/metadata/rom-catalog-v1.tsv")){
            RomCatalog108 index=RomCatalog108.read(in);
            String key="abe01e4aeb033b6c0836819f549c791b26cfde83";
            if(!"GoldenEye 007".equals(index.lookup("n64","",key).title)||index.lookup("gb","",key)!=null)
                throw new AssertionError("typed title lookup");
        }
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
        // Original synthetic handheld headers, no game content.
        byte[] gb=new byte[32768];
        byte[] signature=java.util.HexFormat.of().parseHex("ceed6666cc0d000b03730083000c000d0008111f8889000edccc6ee6ddddd999bbbb67636e0eecccdddc999fbbb9333e".replace(" ",""));
        System.arraycopy(signature,0,gb,0x104,48);
        System.arraycopy("FORJA TEST".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,gb,0x134,10);
        gb[0x143]=(byte)0xc0;gb[0x14c]=3;
        Cartridge105 color=Cartridge105.prepare(root,new ByteArrayInputStream(gb),"gbc","fixture.gbc");
        if(!"FORJA TEST".equals(color.title)||!"3".equals(Cartridge105.handheld(color.file,false)[1]))throw new AssertionError("CGB title/revision");
        Cartridge105.prepare(root,new ByteArrayInputStream(gb),"gb","fixture.gb");
        try{Cartridge105.prepare(root,new ByteArrayInputStream(Arrays.copyOf(gb,512)),"gb","truncated.gb");throw new AssertionError("GB truncated");}
        catch(Cartridge105.Invalid expected){}
        byte[] gba=new byte[32768];
        gba[3]=(byte)0xea;
        System.arraycopy(java.util.HexFormat.of().parseHex("24ffae51699aa2213d84820a84e409ad"),0,gba,4,16);
        System.arraycopy("FORJA GBA".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,gba,0xa0,9);
        gba[0xbc]=7;
        gba[0xb2]=(byte)0x96;
        gba[0]=0x2e;
        gba[0xbd]=(byte)238; // Independently computed header complement
        Cartridge105 advance=Cartridge105.prepare(root,new ByteArrayInputStream(gba),"gba","fixture.gba");
        if(!"FORJA GBA".equals(advance.title)||!"7".equals(Cartridge105.handheld(advance.file,true)[1]))throw new AssertionError("GBA title/revision");
        gba[0xbc]=8;
        Cartridge105.prepare(root,new ByteArrayInputStream(gba),"gba","patch.AGB");
        gba[4]=0;
        try{Cartridge105.prepare(root,new ByteArrayInputStream(gba),"gba","bad.gba");throw new AssertionError("broken header");}
        catch(Cartridge105.Invalid expected){}
        gba[0xbd]--;
        Cartridge105.prepare(root,new ByteArrayInputStream(gba),"gba","homebrew.GBA");
        for(byte[] bad:new byte[][]{Arrays.copyOf(gba,192),new byte[32768]}){
            try{Cartridge105.prepare(root,new ByteArrayInputStream(bad),"gba","bad.gba");throw new AssertionError("invalid GBA");}
            catch(Cartridge105.Invalid expected){}
        }
        for(File file:root.listFiles())file.delete();root.delete();
        System.out.println("Cartridge import: NES 2.0, SNES, copier, invalid and truncated passed");
    }
}
