package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** Only known firmware destinations. Never unpack a whole collection or import its SRAM. */
public final class Firmware160 {
    private static final int MAX_PACK=128*1024*1024, MAX_NEO=16*1024*1024;
    private static final Map<String,Integer> sizes=new LinkedHashMap<>();
    static {
        for(String s:new String[]{"bios_CD_U.bin","bios_CD_E.bin","bios_CD_J.bin","iplrom.dat"})sizes.put(s,131072);
        sizes.put("cgrom.dat",786432);
        sizes.put("syscard3.pce",262144);
        sizes.put("exec.bin",8192);
        sizes.put("grom.bin",2048);
        sizes.put("colecovision.rom",8192);
        sizes.put("neogeo.zip",MAX_NEO);
        sizes.put("aes.zip",MAX_NEO);
    }
    private static String known(String name){
        String leaf=name.substring(name.lastIndexOf('/')+1);
        if(leaf.equalsIgnoreCase("coleco.rom")||leaf.equalsIgnoreCase("os7.u2")||
            leaf.equalsIgnoreCase("ColecoVision BIOS (1982).rom"))return "colecovision.rom";
        for(String allowed:sizes.keySet())if(leaf.equalsIgnoreCase(allowed))return allowed;
        return "";
    }
    private static long transfer(InputStream src,File out,long max,long expected)throws IOException{
        CRC32 crc=new CRC32();
        try(FileOutputStream dst=new FileOutputStream(out)){
            byte[] buf=new byte[65536];long total=0;
            for(int n;(n=src.read(buf))!=-1;){
                if((total+=n)>max||Thread.currentThread().isInterrupted())throw new IOException("Arquivo excede o limite ou leitura interrompida.");
                crc.update(buf,0,n);dst.write(buf,0,n);
            }
            if(total==0||expected>=0&&crc.getValue()!=expected)throw new IOException("Arquivo vazio ou danificado.");
            dst.getFD().sync();
        }
        return crc.getValue();
    }
    private static boolean member(ZipFile z,String name){
        ZipEntry e=z.getEntry(name);
        return e!=null&&e.getSize()==131072;
    }
    private static void validate(String name,File f)throws IOException{
        boolean valid;
        if(name.endsWith(".zip")){
            try(ZipFile z=new ZipFile(f)){
                valid=z.size()<=512&&member(z,"000-lo.lo")&&(name.equals("aes.zip")?
                    member(z,"neo-epo.bin"):member(z,"sp-u2.sp1")&&member(z,"sfix.sfix")&&member(z,"sm1.sm1"));
            }
        }else valid=f.length()==sizes.get(name);
        if(!valid)throw new IOException("Tamanho ou estrutura incompatível em "+name);
    }
    private static File destination(File folder,String name,boolean create)throws IOException{
        if(name.equals("iplrom.dat")||name.equals("cgrom.dat"))folder=create?directory(folder,"keropi"):child(folder,"keropi");
        return child(folder,name);
    }
    static String install(File root,File cache,String display,InputStream input)throws IOException{
        String single=known(display);
        boolean pack=single.isEmpty()&&display.toLowerCase(Locale.ROOT).endsWith(".zip");
        if(!pack&&single.isEmpty())throw new IOException("Selecione uma BIOS com nome reconhecido ou um pacote ZIP.");
        File stage=Files.createTempDirectory(cache.toPath(),"firmware-").toFile();
        Map<String,File> plan=new LinkedHashMap<>();
        try{
            File source=child(stage,"input");
            transfer(input,source,pack?MAX_PACK:sizes.get(single),-1);
            if(!pack)plan.put(single,source);
            else try(ZipFile z=new ZipFile(source)){
                if(z.size()>4096)throw new IOException("Muitas entradas no ZIP.");
                for(Enumeration<? extends ZipEntry> it=z.entries();it.hasMoreElements();){
                    ZipEntry e=it.nextElement();
                    String path=e.getName(),name=known(path);
                    if(e.isDirectory()||name.isEmpty())continue;
                    if(path.startsWith("/")||path.contains("..")||path.contains(":")||path.contains("\\"))
                        throw new IOException("Caminho de BIOS inválido.");
                    if(plan.containsKey(name))throw new IOException("Há duas versões de "+name+" no ZIP.");
                    File output=child(stage,name);
                    try(InputStream src=z.getInputStream(e)){transfer(src,output,sizes.get(name),e.getCrc());}
                    plan.put(name,output);
                }
            }
            if(plan.isEmpty())throw new IOException("O ZIP não contém BIOS reconhecidas.");
            File folder=child(root,"BIOS");
            List<String> fresh=new ArrayList<>();
            for(Map.Entry<String,File> item:plan.entrySet()){
                String name=item.getKey();
                validate(name,item.getValue());
                File target=destination(folder,name,false);
                if(!target.exists())fresh.add(name);
                else if(!target.isFile()||target.length()!=item.getValue().length()||
                    !sha(target,()->false).equals(sha(item.getValue(),()->false)))
                    throw new IOException("Já existe outra versão de "+name+". Nenhum arquivo foi substituído.");
            }
            for(String name:fresh){
                File target=destination(directory(root,"BIOS"),name,true);
                File tmp=File.createTempFile(".bios-",".part",target.getParentFile());
                try(InputStream src=new FileInputStream(plan.get(name))){
                    transfer(src,tmp,sizes.get(name),-1);
                    if(!sha(tmp,()->false).equals(sha(plan.get(name),()->false)))throw new IOException("Falha ao conferir "+name);
                    publish(tmp,target,false);
                }finally{tmp.delete();}
            }
            return "Novas BIOS em .Forja/BIOS: "+fresh.size()+"\nJá presentes: "+(plan.size()-fresh.size())+"\n\n"+String.join("\n",plan.keySet());
        }finally{
            File[] files=stage.listFiles();
            if(files!=null)for(File file:files)file.delete();
            stage.delete();
        }
    }
    public static File resolve(File console,String sys,int mode)throws IOException{
        File local=child(console,"BIOS");
        if(Classic158.firmware(sys,mode).isEmpty())return local;
        File shared=child(console.getParentFile().getParentFile(),"BIOS");
        for(File dir:new File[]{local,shared}){
            String[] files;
            switch(sys){
                case "cd":files=new String[]{"bios_CD_U.bin","bios_CD_E.bin","bios_CD_J.bin"};break;
                case "pcecd":files=new String[]{"syscard3.pce"};break;
                case "neo":files=mode==1?new String[]{"aes.zip","neogeo.zip"}:new String[]{"neogeo.zip","aes.zip"};break;
                case "coleco":files=new String[]{"colecovision.rom","coleco.rom","os7.u2"};break;
                case "intv":files=new String[]{"exec.bin","grom.bin"};break;
                case "x68":files=new String[]{"iplrom.dat","cgrom.dat"};break;
                default:return local;
            }
            int found=0;
            for(String name:files)if(destination(dir,name,false).isFile())found++;
            if(found>=((sys.equals("intv")||sys.equals("x68"))?2:1))return dir;
        }
        return local;
    }
    private Firmware160(){}
}
