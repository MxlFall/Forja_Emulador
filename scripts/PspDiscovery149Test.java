package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.Deflater;

/** Synthetic ISO/CSO metadata written directly; no proprietary game data. */
public final class PspDiscovery149Test {
    static final int S=2048;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void le(byte[] b,int i,int v){ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putInt(i,v);}
    static void be(byte[] b,int i,int v){ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).putInt(i,v);}
    static void both(byte[] b,int i,int v){le(b,i,v);be(b,i+4,v);}
    static void ascii(byte[] b,int i,String s){byte[] p=s.getBytes(StandardCharsets.US_ASCII);System.arraycopy(p,0,b,i,p.length);}
    static int entry(byte[] b,int i,String name,int sector,int size,int flags){
        byte[] n=name.getBytes(StandardCharsets.US_ASCII);int len=33+n.length+(n.length%2==0?1:0);
        b[i]=(byte)len;both(b,i+2,sector);both(b,i+10,size);b[i+25]=(byte)flags;
        b[i+28]=1;b[i+31]=1;b[i+32]=(byte)n.length;System.arraycopy(n,0,b,i+33,n.length);return i+len;
    }
    static byte[] iso(){
        byte[] b=new byte[32*S];
        b[16*S]=1;ascii(b,16*S+1,"CD001");b[16*S+6]=1;ascii(b,16*S+8,"PSP GAME");
        b[16*S+129]=8;b[16*S+130]=8;entry(b,16*S+156,"\0",20,S,2);
        b[17*S]=(byte)255;ascii(b,17*S+1,"CD001");b[17*S+6]=1;
        int p=entry(b,20*S,"UNRELATED.DAT;1",26,S,128);
        entry(b,p,"PSP_GAME",21,S,2);
        int sfo=23*S;ascii(b,sfo,"\0PSF");le(b,sfo+4,0x101);le(b,sfo+8,52);le(b,sfo+12,68);le(b,sfo+16,2);
        b[sfo+22]=4;b[sfo+23]=2;le(b,sfo+24,3);le(b,sfo+28,4);
        b[sfo+36]=9;b[sfo+38]=4;b[sfo+39]=2;le(b,sfo+40,8);le(b,sfo+44,128);le(b,sfo+48,4);
        ascii(b,sfo+52,"CATEGORY\0TITLE\0");ascii(b,sfo+68,"UG\0");ascii(b,sfo+72,"Fixture\0");
        p=entry(b,21*S,"PARAM.SFO;1",23,80,0);entry(b,p,"SYSDIR",22,S,2);
        entry(b,22*S,"BOOT.BIN;1",24,64,0);
        ascii(b,24*S,"~PSP");
        return b;
    }
    static byte[] cso(byte[] iso)throws IOException{
        // Standard writer with zero header_size and 4096-byte frames,
        // plain and deflated frames; both variants are supported by PPSSPP.
        int frame=4096,count=iso.length/frame,offset=24+4*(count+1);
        ByteArrayOutputStream body=new ByteArrayOutputStream();byte[] head=new byte[offset];
        ascii(head,0,"CISO");le(head,4,0);ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).putLong(8,iso.length);
        le(head,16,frame);head[20]=1;
        for(int i=0;i<count;i++){
            if(i%2==0){le(head,24+4*i,offset|0x80000000);body.write(iso,i*frame,frame);offset+=frame;}
            else{
                Deflater d=new Deflater(9,true);d.setInput(iso,i*frame,frame);d.finish();byte[] buf=new byte[frame+64];
                int n=d.deflate(buf);check(d.finished(),"deflate");d.end();le(head,24+4*i,offset);body.write(buf,0,n);offset+=n;
            }
        }
        le(head,24+4*count,offset);ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(head);body.writeTo(out);return out.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        if(args.length==1)Files.write(Paths.get(args[0]),iso());
        File root=Files.createTempDirectory("forja-psp-discovery").toFile().getCanonicalFile();
        try{
            File folder=new File(root,".Forja/Sony/PlayStation Portable");check(folder.mkdirs(),"folder");
            File iso=new File(folder,"valid.iso");Files.write(iso.toPath(),iso());
            check("Fixture".equals(PspImage140.inspect(iso).title),"ISO metadata despite unrelated multi-extent and padded title");
            Map<String,Set<String>> ext=Map.of("psp",Set.of("iso","cso","pbp"),"ps1",Set.of("iso","pbp"));
            Map<String,String> hints=Map.of("playstation portable","psp");
            check(LocalGameDiscovery121.manualSelection149(folder,root,ext,hints,"psp").root.equals(iso),"folder picker selects one PSP image");
            check(LocalGameDiscovery121.manualSelection149(iso,root,ext,hints,"psp").root.equals(iso),"file picker selects PSP ISO");
            check("psp".equals(LocalGameDiscovery121.classify(iso,ext,hints,"")),"automatic PSP ISO");
            check("psp".equals(LocalGameDiscovery121.manualSelection149(iso,root,ext,hints,"").system),"manual without a category");
            check("psp".equals(LocalGameDiscovery121.manualSelection149(iso,root,ext,hints,"ps1").system),"disc proof before category");
            byte[] homebrew=iso();ascii(homebrew,21*S+33,"OTHER.SFO");
            File untitled=new File(folder,"Sem título.ISO");Files.write(untitled.toPath(),homebrew);
            check("psp".equals(LocalGameDiscovery121.rom(untitled,ext,hints,"",false).system),"PSP disc without title data");
            check("psp".equals(LocalGameDiscovery121.manualSelection149(untitled,root,ext,hints,"").system),"manual ISO without metadata");
            Arrays.fill(homebrew,24*S,24*S+64,(byte)0);Files.write(untitled.toPath(),homebrew);
            boolean noExec=false;try{PspImage140.inspect(untitled);}catch(IOException expected){noExec=true;}
            check(noExec,"PSP path and volume alone are insufficient");
            Files.delete(untitled.toPath());
            File cso=new File(folder,"valid.cso");Files.write(cso.toPath(),cso(iso()));
            check("Fixture".equals(PspImage140.inspect(cso).title),"PPSSPP-compatible CSO");
            boolean ambiguous=false;try{LocalGameDiscovery121.manualSelection149(folder,root,ext,hints,"psp");}catch(IOException expected){ambiguous=true;}
            check(ambiguous,"multiple images need explicit selection");
            byte[] wrong=iso();Arrays.fill(wrong,16*S+8,16*S+40,(byte)32);ascii(wrong,16*S+8,"PLAYSTATION");
            File ps1=new File(root,"wrong.iso");Files.write(ps1.toPath(),wrong);
            boolean rejected=false;try{PspImage140.inspect(ps1);}catch(IOException expected){rejected=true;}check(rejected,"foreign console rejected");
            File volume=new File(root,"primary");check(volume.mkdir(),"volume");File hidden=new File(volume,".Forja");check(hidden.mkdir(),"library");
            File damaged=new File(root,"other");check(damaged.mkdir(),"other");Files.write(new File(damaged,"Documents").toPath(),new byte[]{1});
            Map<String,File> volumes=new LinkedHashMap<>();volumes.put("other",damaged);volumes.put("primary",volume);
            check(LocalGameDiscovery121.dataLibrary139(volumes,"",true).equals(hidden),"an unrelated mount does not invalidate accessible library");
            check(!new File(volume,"Documents").exists(),"no redundant Forja root created");
            System.out.println("PASS PSP ISO/CSO, file/folder discovery and external root recovery");
        }finally{ZipExtraction.remove(root);}
    }
}
