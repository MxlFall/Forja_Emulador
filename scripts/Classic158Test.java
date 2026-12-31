package com.mxlfall.forjaemulador;

import com.mxlfall.forja.ClassicProbe158;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** File routing only. Minimal structures below are not evidence of boot. */
public final class Classic158Test {
    static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    static void put(byte[] data,int offset,String text){
        byte[] bytes=text.getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(bytes,0,data,offset,bytes.length);
    }
    static File create(File root,String name,byte[] bytes)throws Exception{
        File out=new File(root,name);
        Files.write(out.toPath(),bytes);return out;
    }
    static void reject(String sys,File file)throws Exception{
        try{Classic158.inspect(sys,file);throw new AssertionError("accepted "+file);}
        catch(IOException expected){}
    }
    static File example(int id,File root,String suffix)throws Exception{
        byte[] bytes=new byte[65536];
        switch(id){
            case 10:case 17:
                put(bytes,16,id==10?"SEGADISCSYSTEM":"PC Engine CD-ROM SYSTEM");
                create(root,id+" data.bin",bytes);
                create(root,id+" audio.bin",new byte[4704]);
                bytes=("FILE \""+id+" data.bin\" BINARY\n TRACK 01 MODE1/2352\n INDEX 01 00:00:00\n"+
                        "FILE \""+id+" audio.bin\" BINARY\n TRACK 02 AUDIO\n INDEX 01 00:00:00\n").getBytes(StandardCharsets.UTF_8);
                break;
            case 18:
                put(bytes,0,"NEO\001");
                java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                        .putInt(4,32768).putInt(12,4096).putInt(24,24576);
                break;
            case 21:put(bytes,0,"\125\252");break;
            case 22:put(bytes,0,"\250\001\376");break;
            case 24:bytes=new byte[1261568];break;
            default:bytes=ClassicProbe158.rom(id);
        }
        return create(root,"sample"+id+"."+suffix,bytes);
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("classic158").toRealPath().toFile();
        try{
            String[] ids="sg1000 ms md gg cd 32x atari 2600 7800 lynx pce pcecd neo ngp ws coleco intv mini x68".split(" ");
            String[] ext="sg sms md gg cue 32x xex a26 a78 lnx pce cue neo ngc wsc col rom min xdf".split(" ");
            Map<String,Set<String>> extensions=new HashMap<>();
            for(int i=0;i<ids.length;i++)extensions.put(ids[i],Set.of(ext[i]));
            extensions.put("ps1",Set.of("cue","iso","bin","m3u"));
            for(String system:List.of("cd","pcecd","x68"))
                extensions.put(system,Set.of("m3u",system.equals("x68")?"xdf":"cue"));
            for(int i=0;i<ids.length;i++){
                String s=ids[i];
                check(Classic158.number(s)==6+i,"core "+s);
                File f=example(6+i,dir,ext[i]);
                Classic158.inspect(s,f);
                LocalGameDiscovery121.Game auto=LocalGameDiscovery121.rom(f,extensions,Map.of(),"",false);
                LocalGameDiscovery121.Game manual=LocalGameDiscovery121.manualSelection149(f,dir,extensions,Map.of(),s);
                check(auto!=null&&s.equals(auto.system)&&manual!=null&&s.equals(manual.system),s);
                String hash=new GameTree106(f,()->false).identity(s);
                Cartridge105 cart;
                if(Classic158.disc(s)){
                    reject(s.equals("cd")?"pcecd":"cd",f);
                    cart=Cartridge105.disc(dir,f,()->false,s);
                    check(cart.file.getName().endsWith(".cue"),"cue");
                }else try(InputStream in=new FileInputStream(f)){
                    cart=Cartridge105.prepare(dir,in,s,f.getName());
                }
                check(cart.hash.equals(hash),"hash "+s);
                File stage=cart.file.getParentFile();cart.discard();
                check(f.isFile()&&!stage.exists(),"cleanup "+s);
                reject(s,create(dir,"bad."+ext[i],new byte[]{1,2,3}));
                System.out.println("PASS format, auto, manual, hash and stage "+s);
            }
            extensions.put("coleco",Set.of("col","rom","bin"));
            extensions.put("intv",Set.of("int","rom"));
            for(String ext160:new String[]{"bin","rom"}){
                File cart=example(21,dir,ext160);
                check("coleco".equals(LocalGameDiscovery121.classify(cart,extensions,Map.of(),"")),"Coleco "+ext160);
                reject("intv",cart);
            }
            File intellicart=example(22,dir,"int");
            Classic158.inspect("intv",intellicart);
            check("intv".equals(LocalGameDiscovery121.classify(example(22,dir,"rom"),extensions,Map.of(),"coleco")),"Intellicart header");
            check(LocalGameDiscovery121.classify(create(dir,"unknown.bin",new byte[8192]),extensions,Map.of(),"").isEmpty(),"Unknown BIN");
            System.out.println("PASS Coleco ROM/BIN, Intellicart INT, disambiguation");
            for(int id:new int[]{10,17,24}){
                String system=ids[id-6];
                String first="sample"+id+"."+ext[id-6],second="second"+id+"."+ext[id-6];
                Files.copy(new File(dir,first).toPath(),new File(dir,second).toPath());
                File playlist=create(dir,id+".m3u",("#EXTM3U\n"+first+"\n"+second+"\n").getBytes(StandardCharsets.UTF_8));
                Classic158.inspect(system,playlist);
                check(system.equals(LocalGameDiscovery121.rom(playlist,extensions,Map.of(),"",false).system),"list route");
                Cartridge105 staged=Cartridge105.disc(dir,playlist,()->false,system);
                try{
                    check(staged.hash.equals(new GameTree106(playlist,()->false).identity(system)),"list digest");
                    var refs=Files.readAllLines(staged.file.toPath());
                    check(refs.size()==2,"playlist");
                    for(String ref:refs){
                        File media=new File(staged.file.getParentFile(),ref);
                        check(media.isFile()&&!Files.isSymbolicLink(media.toPath()),"private media");
                    }
                }finally{staged.discard();}
                System.out.println("PASS M3U "+system);
            }
            reject("cd",create(dir,"mixed.m3u","sample10.cue\nsample17.cue".getBytes(StandardCharsets.UTF_8)));
            reject("cd",create(dir,"nested.m3u","10.m3u".getBytes(StandardCharsets.UTF_8)));
            reject("x68",create(dir,"unsafe.m3u","../sample24.xdf".getBytes(StandardCharsets.UTF_8)));
            reject("gg",create(dir,"wrong.gg",ClassicProbe158.rom(7)));
            reject("md",create(dir,"wrong.md",ClassicProbe158.rom(11)));
            reject("cd",create(dir,"escape.cue","FILE \"../track.bin\" BINARY".getBytes(StandardCharsets.UTF_8)));
            for(String forbidden:"saturn dc nds 3ds gc wii ps2 3do ps1 psp n64 j2me".split(" "))
                check(!Classic158.supports(forbidden),"unexpected "+forbidden);
        }finally{
            for(File file:Objects.requireNonNull(dir.listFiles()))Files.deleteIfExists(file.toPath());
            Files.deleteIfExists(dir.toPath());
        }
    }
}
