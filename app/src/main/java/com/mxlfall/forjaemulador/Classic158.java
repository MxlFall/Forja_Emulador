package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Stable frontend IDs. Keep in sync with frontend.cpp and classics158.json. */
public final class Classic158 {
    private static final String[] IDS="sg1000 ms md gg cd 32x atari 2600 7800 lynx pce pcecd neo ngp ws coleco intv mini x68".split(" ");
    private static final String[] LIBS="genesis genesis genesis genesis genesis pico atari stella prosystem lynx pce pce neo ngp ws coleco intv mini x68".split(" ");
    private static final String[] BRANDS="SEGA SEGA SEGA SEGA SEGA SEGA Atari Atari Atari Atari NEC NEC SNK SNK Bandai Coleco Mattel Nintendo Sharp".split(" ");
    private static final String[] FORMATS="sg,sg1000 sms md,gen,smd gg cue,chd,iso,m3u 32x atr,xex,atx a26 a78 lnx pce cue,chd,m3u neo ngp,ngc ws,wsc col,bin,rom int,rom min dim,xdf,m3u".split(" ");
    public static int number(String system){return Arrays.asList(IDS).indexOf(system)+6;}
    public static boolean supports(String s){return number(s)>=6;}
    public static boolean disc(String s){return "cd".equals(s)||"pcecd".equals(s);}
    public static String core(String s){return LIBS[number(s)-6];}
    public static String brand(String s){return supports(s)?BRANDS[number(s)-6]:("psp".equals(s)||"ps1".equals(s)?"Sony":"Nintendo");}
    public static boolean accepts(String s,String filename){
        int dot=filename.lastIndexOf('.');
        return supports(s)&&dot>0&&Arrays.asList(FORMATS[number(s)-6].split(",")).contains(filename.substring(dot+1).toLowerCase(Locale.ROOT));
    }
    public static int limit(String s){return ("neo".equals(s)?128:"md".equals(s)?16:8)*1024*1024;}
    private static boolean magic(RandomAccessFile f,long pos,String target)throws IOException{
        if(pos<0||pos+target.length()>f.length())return false;
        byte[] value=new byte[target.length()];f.seek(pos);f.readFully(value);
        return target.equals(new String(value,StandardCharsets.ISO_8859_1));
    }
    private static int sms(RandomAccessFile f)throws IOException{
        for(int pos:new int[]{32752,16368,8176})if(magic(f,pos,"TMR SEGA")&&f.length()>=pos+16){
            f.seek(pos+15);return f.readUnsignedByte()>>>4;
        }
        return 0;
    }
    public static boolean disc(String s,File f){
        return disc(s)||("x68".equals(s)&&f.getName().toLowerCase(Locale.ROOT).endsWith(".m3u"));
    }
    // Check every disc before using the first one to select the engine.
    // CHD is a container, so require an explicit system for a CHD-only list.
    private static String playlist(File list,String expected)throws IOException{
        if(!list.isFile()||list.length()>65536)throw new IOException("Lista de discos inválida");
        File base=list.getCanonicalFile().getParentFile();
        int count=0;
        String detected="";
        for(String line:java.nio.file.Files.readAllLines(list.toPath(),StandardCharsets.UTF_8)){
            line=line.replace("\ufeff","").trim();
            if(line.isEmpty()||line.startsWith("#"))continue;
            if(++count>8)throw new IOException("Máximo de oito discos por lista");
            line=line.replace('\\','/');
            if(line.contains("..")||line.startsWith("/")||line.contains(":")||line.indexOf(0)>=0)
                throw new IOException("Caminho de disco inválido");
            File part=new File(base,line).getCanonicalFile();
            if(!part.getPath().startsWith(base.getPath()+File.separator)||!part.isFile())
                throw new IOException("Disco ausente ou fora da pasta");
            String name=part.getName().toLowerCase(Locale.ROOT);
            if(name.endsWith(".m3u"))throw new IOException("Lista de discos aninhada");
            if(!expected.isEmpty()){
                inspect(expected,part);
            }else if(!name.endsWith(".chd")){
                String hint=accepts("x68",name)?"x68":discHint(part);
                if(!hint.isEmpty()){
                    if(!detected.isEmpty()&&!detected.equals(hint))throw new IOException("Lista com consoles diferentes");
                    detected=hint;
                }
            }
        }
        if(count==0)throw new IOException("Lista sem discos");
        return detected;
    }
    public static String discHint(File file)throws IOException{
        if(file.getName().toLowerCase(Locale.ROOT).endsWith(".m3u"))return playlist(file,"");
        String name=file.getName().toLowerCase(Locale.ROOT);
        if(name.endsWith(".cue")){
            if(file.length()>65536)return "";
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(file),StandardCharsets.UTF_8))){
                String line;File track=null;
                while((line=reader.readLine())!=null){
                    line=line.replace("\ufeff","").trim();
                    java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)^FILE\\s+(?:\"([^\"]+)\"|(\\S+))\\s+BINARY$").matcher(line);
                    if(m.matches()){
                        String path=m.group(1)!=null?m.group(1):m.group(2);
                        if(path.contains("..")||path.contains(":")||path.startsWith("/"))return "";
                        File dir=file.getCanonicalFile().getParentFile();
                        track=new File(dir,path.replace('\\','/')).getCanonicalFile();
                        if(!track.getPath().startsWith(dir.getPath()+File.separator)||!track.isFile())return "";
                    }else if(line.matches("(?i)TRACK\\s+\\d+\\s+MODE[12]/\\d+")){
                        if(track==null)return "";
                        file=track;break;
                    }
                }
            }
        }
        if(!file.isFile())return "";
        try(RandomAccessFile f=new RandomAccessFile(file,"r")){
            if(magic(f,0,"SEGADISCSYSTEM")||magic(f,16,"SEGADISCSYSTEM"))return "cd";
            for(int offset:new int[]{32768,37648,37656})if(magic(f,offset+8,"PLAYSTATION"))return "ps1";
            byte[] buf=new byte[(int)Math.min(65536,f.length())];f.seek(0);f.readFully(buf);
            if(new String(buf,StandardCharsets.ISO_8859_1).contains("PC Engine CD-ROM SYSTEM"))return "pcecd";
        }
        return "";
    }
    public static void inspect(String s,File file)throws IOException{
        String name=file.getName().toLowerCase(Locale.ROOT);
        if(!accepts(s,name)||file.length()==0)throw new IOException("Formato incompatível com "+s);
        if(name.endsWith(".m3u")){playlist(file,s);return;}
        try(RandomAccessFile f=new RandomAccessFile(file,"r")){
            long n=f.length();
            if(disc(s)){
                if(name.endsWith(".chd")){
                    if(n>=124&&magic(f,0,"MComprHD"))return;
                }else if(s.equals(discHint(file)))return;
                throw new IOException("Disco sem identificação de "+s);
            }
            if(n>limit(s)||n<256||magic(f,0,"PK\003\004")||magic(f,0,"NES\032")||magic(f,0,"MComprHD"))
                throw new IOException("Tamanho ou conteúdo incompatível com "+s);
            f.seek(0);int first=f.readUnsignedByte(),second=f.readUnsignedByte();
            boolean ok=false;
            switch(s){
                case "sg1000":ok=n%1024==0&&n<=131072&&sms(f)==0&&(first==0xf3||first==0xc3||first==0x31||first==0x21);break;
                case "ms":case "gg":
                    int code=sms(f);
                    ok=s.equals("gg")?code>=5&&code<=7:code==3||code==4;break;
                case "md":case "32x":
                    boolean mars=magic(f,0x100,"SEGA 32X")||magic(f,0x100,"SEGA MARS")||magic(f,0x3c0,"MARS");
                    ok=n>=1024&&magic(f,256,"SEGA")&&mars==s.equals("32x");
                    if(name.endsWith(".smd"))ok=n%16384==512&&magic(f,640,"EA")&&magic(f,8832,"SG");
                    break;
                case "atari":
                    if(name.endsWith(".atr"))ok=first==0x96&&second==2&&n>=144&&(n-16)%128==0;
                    if(name.endsWith(".atx"))ok=magic(f,0,"AT8X");
                    if(name.endsWith(".xex"))ok=first==255&&second==255;
                    break;
                case "2600":
                    f.seek(n-4);f.read();ok=n>=2048&&n%1024==0&&n<=524288&&(f.read()&16)!=0&&!magic(f,256,"SEGA")&&sms(f)==0;break;
                case "7800":
                    if(magic(f,1,"ATARI7800")&&n>128){
                        f.seek(49);ok=Integer.toUnsignedLong(f.readInt())==n-128;
                    }
                    break;
                case "lynx":
                    if(magic(f,6,"BS93")){
                        f.seek(2);
                        int address=f.readUnsignedShort(),size=f.readUnsignedShort();
                        ok=address>=10&&size>=11&&size<=n&&address-10+size<=65536;
                    }else ok=magic(f,0,"LYNX")&&n>=1088;
                    break;
                case "pce":ok=n>=8192&&(n%8192==0||n%8192==512)&&sms(f)==0&&!magic(f,256,"SEGA")&&!magic(f,0,"LYNX");break;
                case "neo":
                    if(n>4096&&magic(f,0,"NEO\001")){
                        long total=4096;boolean valid=true;
                        for(int i=0;i<6;i++){
                            long length=Integer.toUnsignedLong(Integer.reverseBytes(f.readInt()));
                            if((i==0||i==2||i==5)&&length==0)valid=false;
                            total+=length;
                        }
                        ok=valid&&total==n;
                    }
                    break;
                case "ngp":ok=n>=32768&&(magic(f,0,"COPYRIGHT BY SNK")||magic(f,0," LICENSED BY SNK"));break;
                case "ws":
                    int sum=0;byte[] block=new byte[8192];f.seek(0);
                    for(long left=n-2;left>0;){int len=(int)Math.min(block.length,left);f.readFully(block,0,len);
                        for(int i=0;i<len;i++)sum+=block[i]&255;left-=len;}
                    ok=n>=65536&&n%65536==0&&(sum&65535)==(f.read()|f.read()<<8);break;
                case "coleco":ok=n>=1024&&n%1024==0&&((first==0x55&&second==0xaa)||(first==0xaa&&second==0x55));break;
                case "intv":
                    if(first==0xa8)ok=second>0&&f.read()==(second^255);
                    else ok=!name.endsWith(".rom")&&n%1024==0&&n>=2048&&first<4&&sms(f)==0&&!magic(f,256,"SEGA");break;
                case "mini":ok=magic(f,0x2100,"MN");break;
                case "x68":ok=n==(name.endsWith(".dim")?1261824L:1261568L);break;
            }
            if(!ok)throw new IOException("Cabeçalho ou estrutura incompatível com "+s);
        }
    }
    public static String firmware(String system,int mode){
        switch(system){
            case "cd":return "bios_CD_U.bin, bios_CD_E.bin ou bios_CD_J.bin, conforme a região";
            case "pcecd":return "syscard3.pce";
            case "neo":return mode==0?"neogeo.zip (MVS)":"aes.zip ou neogeo.zip com BIOS AES";
            case "coleco":return "colecovision.rom, coleco.rom ou os7.u2 (8192 bytes)";
            case "intv":return "exec.bin e grom.bin";
            case "x68":return "keropi/iplrom.dat e keropi/cgrom.dat";
            default:return "";
        }
    }
    private Classic158(){}
}
