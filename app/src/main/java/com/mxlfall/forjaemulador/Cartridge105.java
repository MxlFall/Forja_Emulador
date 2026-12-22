package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Bounded private copy. Never hand a content URI or an archive to native code. */
final class Cartridge105 {
    final File file;
    final String hash,title;
    boolean owned=true;
    static final int MAX=16*1024*1024;
    static class Invalid extends IOException { Invalid(String reason){super(reason);} }
    private Cartridge105(File f,String h,String t){file=f;hash=h;title=t;}
    // Native code only sees generated relative names in a private directory.
    static final class Discs {
        final File base,stage;
        final java.util.function.BooleanSupplier stop;
        final java.util.Map<File,String> names=new java.util.LinkedHashMap<>();
        final MessageDigest digest;
        boolean metadataOnly;
        long totalBytes;
        Discs(File game,File stage,java.util.function.BooleanSupplier stop)throws IOException{
            this.base=game.getCanonicalFile().getParentFile();this.stage=stage;this.stop=stop;
            try{digest=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
        }
        File resolve(File parent,String name)throws IOException{
            name=name.replace('\\','/');
            if(name.isEmpty()||name.startsWith("/")||name.contains(":")||name.contains("..")||name.contains("\0"))throw new Invalid("Referência de disco inválida.");
            File file=new File(parent,name);
            if(!file.getCanonicalPath().startsWith(base.getPath()+File.separator)||!file.isFile())
                throw new Invalid("Arquivo de disco ausente ou fora da pasta: "+name);
            return file.getCanonicalFile();
        }
        String add(File file,int level)throws IOException{
            if(stop.getAsBoolean())throw new InterruptedIOException();
            if(names.containsKey(file))return names.get(file);
            if(!file.isFile())throw new Invalid("Disco indisponível.");
            totalBytes=Math.addExact(totalBytes,file.length());
            String ext=file.getName().toLowerCase(Locale.ROOT);
            ext=ext.substring(ext.lastIndexOf('.')+1);
            boolean list=ext.equals("m3u"),cue=ext.equals("cue");
            if(!accepts("ps1",file.getName())||list&&level!=0||names.size()>=256||file.length()==0)
                throw new Invalid("Formato de disco inválido.");
            String name="d"+names.size()+"."+ext;
            names.put(file,name);
            File target=new File(stage,name);
            if(list||cue){
                if(file.length()>65536)throw new Invalid("Descritor de disco grande demais.");
                StringBuilder out=new StringBuilder();
                int count=0;
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(file),StandardCharsets.UTF_8))){
                    String line;
                    while((line=reader.readLine())!=null){
                        line=line.replace("\ufeff","").trim();
                        if(line.isEmpty()||line.startsWith("#"))continue;
                        if(list){
                            if(++count>8)throw new Invalid("Máximo de oito discos por lista.");
                            line=add(resolve(file.getParentFile(),line),1);
                        }else{
                            java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)^FILE\\s+(?:\"([^\"]+)\"|(\\S+))\\s+BINARY$").matcher(line);
                            if(m.matches()){
                                File track=resolve(file.getParentFile(),m.group(1)!=null?m.group(1):m.group(2));
                                if(!track.getName().matches("(?i).+\\.(bin|img|iso)"))throw new Invalid("Faixa CUE incompatível.");
                                line="FILE \""+add(track,2)+"\" BINARY";count++;
                            }else if(!line.matches("(?i)(TRACK|INDEX|PREGAP|POSTGAP|FLAGS)\\s+[a-zA-Z0-9 :/]+")){
                                if(line.matches("(?i)(REM|TITLE|PERFORMER|CATALOG|ISRC|SONGWRITER|CDTEXTFILE)\\b.*"))continue;
                                throw new Invalid("CUE incompatível. Use faixas BINARY.");
                            }
                        }
                        out.append(line).append('\n');
                    }
                }
                if(count==0)throw new Invalid("Nenhuma faixa ou disco.");
                byte[] data=out.toString().getBytes(StandardCharsets.UTF_8);
                digest.update(data);
                // A single cooked 2048-byte data track must be opened directly.
                if(cue&&out.toString().matches("(?i)FILE \"d[0-9]+\\.(iso|bin|img)\" BINARY\nTRACK +0?1 +MODE1/2048\nINDEX +0?1 +00:00:00\n")){
                    String cooked=out.substring(6,out.indexOf("\"",6));
                    names.put(file,cooked);return cooked;
                }
                if(stage!=null)java.nio.file.Files.write(target.toPath(),data);
            }else{
                if(file.length()<2048||file.length()>4L*1024*1024*1024)throw new Invalid("Tamanho de disco inválido.");
                if(metadataOnly){
                    digest.update((file.getPath()+"\0"+file.length()+":"+file.lastModified()+"\n").getBytes(StandardCharsets.UTF_8));
                    return name;
                }
                try(InputStream in=new FileInputStream(file)){
                    byte[] buf=new byte[262144];int n;
                    while((n=in.read(buf))!=-1){
                        if(stop.getAsBoolean())throw new InterruptedIOException();
                        digest.update(buf,0,n);
                    }
                }
                if(stage!=null)java.nio.file.Files.createSymbolicLink(target.toPath(),file.toPath());
            }
            return name;
        }
        String hash(){
            StringBuilder id=new StringBuilder();
            for(byte b:digest.digest())id.append(String.format(Locale.ROOT,"%02x",b&255));
            return id.toString();
        }
    }
    static Cartridge105 disc(File cache,File game,java.util.function.BooleanSupplier stop)throws IOException{
        File dir=java.nio.file.Files.createTempDirectory(cache.toPath(),"ps1-").toFile();
        try{
            Discs discs=new Discs(game,dir,stop);
            File entry=new File(dir,discs.add(game.getCanonicalFile(),0));
            return new Cartridge105(entry,discs.hash(),"");
        }catch(IOException|RuntimeException e){clearDisc(dir);throw e;}
    }
    private static void clearDisc(File dir){
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files)f.delete();
        dir.delete();
    }
    void discard(){if(!owned)return;
        if(file.getParentFile().getName().startsWith("ps1-"))clearDisc(file.getParentFile());
        else file.delete();
    }
    // Read the serial only from a verified ISO9660 root directory / SYSTEM.CNF.
    // No whole-disc string search, no filename guessing, and no CHD decompression.
    static String psSerial117(File game)throws IOException{
        Discs discs=new Discs(game,null,()->false);discs.metadataOnly=true;
        discs.add(game.getCanonicalFile(),0);
        for(File track:discs.names.keySet()){
            if(!track.getName().matches("(?i).+\\.(bin|img|iso)"))continue;
            try(RandomAccessFile in=new RandomAccessFile(track,"r")){
                for(int[] geometry:new int[][]{{2048,0},{2352,24},{2352,16}}){
                    try{
                        byte[] pvd=psSector117(in,16,geometry);
                        if(pvd[0]!=1||!"CD001".equals(new String(pvd,1,5,StandardCharsets.US_ASCII)))continue;
                        java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(pvd).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        byte[] root=psExtent117(in,Integer.toUnsignedLong(b.getInt(158)),b.getInt(166),geometry);
                        for(int i=0;i<root.length;){
                            int length=root[i]&255;
                            if(length==0){i=(i/2048+1)*2048;continue;}
                            if(length<34||length>root.length-i)break;
                            int n=root[i+32]&255;
                            if(n>length-33)break;
                            String entry=new String(root,i+33,n,StandardCharsets.US_ASCII);
                            if(entry.equalsIgnoreCase("SYSTEM.CNF;1")||entry.equalsIgnoreCase("SYSTEM.CNF")){
                                b=java.nio.ByteBuffer.wrap(root).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                                byte[] config=psExtent117(in,Integer.toUnsignedLong(b.getInt(i+2)),b.getInt(i+10),geometry);
                                java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?im)^\\s*BOOT\\s*=\\s*cdrom[^\\r\\n]*?([A-Z]{4})[_-]([0-9]{3})[.]?([0-9]{2})").matcher(new String(config,StandardCharsets.US_ASCII));
                                if(m.find())return (m.group(1)+"-"+m.group(2)+m.group(3)).toUpperCase(Locale.ROOT);
                            }
                            i+=length;
                        }
                    }catch(IOException|RuntimeException ignored){}
                }
            }
        }
        return "";
    }
    private static byte[] psSector117(RandomAccessFile in,long sector,int[] geometry)throws IOException{
        long at=sector*geometry[0]+geometry[1];
        if(at<0||at>in.length()-2048)throw new IOException("Setor PS1 inválido");
        byte[] data=new byte[2048];in.seek(at);in.readFully(data);return data;
    }
    private static byte[] psExtent117(RandomAccessFile in,long sector,int size,int[] geometry)throws IOException{
        if(size<=0||size>1024*1024)throw new IOException("Diretório PS1 fora do limite");
        byte[] data=new byte[size];
        for(int i=0;i<size;i+=2048)System.arraycopy(psSector117(in,sector+i/2048,geometry),0,data,i,Math.min(2048,size-i));
        return data;
    }
    static Cartridge105 psp(File file,java.util.function.BooleanSupplier stop)throws Exception{
        PspMetadata117 metadata=PspMetadata117.read(file,false);
        Cartridge105 cart=new Cartridge105(file,GameTree106.sha(file,stop),metadata.title);cart.owned=false;return cart;
    }
    static boolean accepts(String system,String name){
        String n=name.toLowerCase(Locale.ROOT);
        if("n64".equals(system))return n.endsWith(".n64")||n.endsWith(".z64")||n.endsWith(".v64");
        if("gb".equals(system)||"gbc".equals(system))return n.endsWith(".gb")||n.endsWith(".gbc")||n.endsWith(".dmg");
        if("psp".equals(system))return n.matches(".+\\.(iso|cso|pbp)");
        if("ps1".equals(system))return n.matches(".+\\.(cue|bin|img|iso|m3u|chd|pbp)");
        if("gba".equals(system))return n.endsWith(".gba")||n.endsWith(".agb");
        return "nes".equals(system)?(n.endsWith(".nes")||n.endsWith(".fds")||n.endsWith(".unf")||n.endsWith(".unif")):"snes".equals(system)&&(n.endsWith(".sfc")||n.endsWith(".smc"));
    }
    static Cartridge105 prepare(File cache,InputStream stream,String system,String name)throws Exception{
        if(!accepts(system,name))throw new Invalid("Use NES, UNIF, FDS, SFC, SMC, N64, V64, Z64, GB, GBC ou GBA.");
        boolean nes="nes".equals(system),n64="n64".equals(system),gb="gb".equals(system)||"gbc".equals(system),gba="gba".equals(system);
        File file=File.createTempFile("cart-",n64?".z64":name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT),cache);
        boolean success=false;
        try{
            try(FileOutputStream out=new FileOutputStream(file)){
                if(n64)normalize64(stream,out);else {
                byte[] buf=new byte[65536];int total=0,n;
                int maxRom=gba?32*1024*1024:gb?8*1024*1024:MAX+512;
                while((n=stream.read(buf))!=-1){
                    total+=n;
                    if(total>maxRom)throw new Invalid("ROM acima do limite para este console.");
                    out.write(buf,0,n);
                }
            }
            }
            String title=n64?header64(file)[0]:inspect(file,nes,gb,gba);
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1)hash.update(buf,0,n);
            }
            StringBuilder id=new StringBuilder();
            for(byte b:hash.digest())id.append(String.format(Locale.ROOT,"%02x",b&255));
            success=true;
            return new Cartridge105(file,id.toString(),title);
        }finally{if(!success)file.delete();}
    }
    static void normalize64(InputStream stream,OutputStream out)throws IOException{
        byte[] buf=new byte[65536];int total=0,flip=0;
        while(true){
            int n=0,len;
            while(n<buf.length&&(len=stream.read(buf,n,buf.length-n))>0)n+=len;
            if(n==0)break;
            if((n&3)!=0||total+n>64*1024*1024)throw new Invalid("Tamanho N64 inválido. Limite de 64 MiB.");
            if(total==0){
                int mark=java.nio.ByteBuffer.wrap(buf).getInt();
                if(mark==0x37804012)flip=1;
                else if(mark==0x40123780)flip=3;
                else if(mark!=0x80371240)throw new Invalid("Cabeçalho N64 inválido.");
            }
            if(flip!=0)for(int i=0;i<n;i++)if((i^flip)>i){
                byte b=buf[i];buf[i]=buf[i^flip];buf[i^flip]=b;
            }
            out.write(buf,0,n);total+=n;
        }
        if(total<65536||(total&511)!=0)throw new Invalid("Imagem N64 incompleta.");
    }
    static String[] header64(File file)throws IOException{
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            byte[] header=new byte[64];in.readFully(header);
            int mark=java.nio.ByteBuffer.wrap(header).getInt();
            int flip=mark==0x80371240?0:mark==0x37804012?1:mark==0x40123780?3:-1;
            if(flip<0||file.length()<65536||file.length()>64*1024*1024||(file.length()&511)!=0)
                throw new Invalid("Cabeçalho ou tamanho N64 inválido.");
            byte[] title=new byte[20];for(int i=0;i<20;i++)title[i]=header[(32+i)^flip];
            String text=new String(title,StandardCharsets.US_ASCII).trim();
            char region=(char)(header[62^flip]&255);
            return new String[]{text.matches("[ -~]{2,20}")?text:"",
                "DFIPSU XY".replace(" ","").indexOf(region)>=0?"PAL":"ABCEGJKLN".indexOf(region)>=0?"NTSC":"",
                Integer.toString(header[63^flip]&255)};
        }
    }
    private static long size(int low,int high,int unit){
        if(high!=15)return (low+256L*high)*unit;
        return low/4>24?MAX+1L:(1L<<(low/4))*(1+2*(low&3));
    }
    static String[] handheld(File file,boolean gba)throws IOException{
        String title=inspect(file,false,!gba,gba);
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            in.seek(gba?0xbc:0x14c);
            return new String[]{title,Integer.toString(in.readUnsignedByte())};
        }
    }
    static String inspect(File file,boolean nes)throws IOException{
        return inspect(file,nes,false,false);
    }
    static String inspect(File file,boolean nes,boolean gb,boolean gba)throws IOException{
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            long len=in.length();
            String filename=file.getName().toLowerCase(Locale.ROOT);
            if(gb){
                // Game Boy / Game Boy Color header validation
                if(len<32768||len>8L*1024*1024)throw new Invalid("ROM Game Boy incompleta ou acima de 8 MiB.");
                in.seek(0x104);
                byte[] logo=new byte[48];in.readFully(logo);
                byte[] expected={(byte)0xCE,(byte)0xED,(byte)0x66,(byte)0x66,(byte)0xCC,(byte)0x0D,(byte)0x00,(byte)0x0B,(byte)0x03,(byte)0x73,(byte)0x00,(byte)0x83,(byte)0x00,(byte)0x0C,(byte)0x00,(byte)0x0D,
                    (byte)0x00,(byte)0x08,(byte)0x11,(byte)0x1F,(byte)0x88,(byte)0x89,(byte)0x00,(byte)0x0E,(byte)0xDC,(byte)0xCC,(byte)0x6E,(byte)0xE6,(byte)0xDD,(byte)0xDD,(byte)0xD9,
                    (byte)0x99,(byte)0xBB,(byte)0xBB,(byte)0x67,(byte)0x63,(byte)0x6E,(byte)0x0E,(byte)0xEC,(byte)0xCC,(byte)0xDD,(byte)0xDC,(byte)0x99,(byte)0x9F,(byte)0xBB,(byte)0xB9,(byte)0x33,
                    (byte)0x3E};
                for(int i=0;i<48;i++)if(logo[i]!=expected[i])throw new Invalid("Cabeçalho Game Boy inválido.");
                in.seek(0x143);
                int flag=in.readUnsignedByte();
                // CGB headers reserve four manufacturer bytes and the color flag.
                in.seek(0x134);
                byte[] title=new byte[(flag&0x80)!=0?11:16];in.readFully(title);
                int end=0;while(end<title.length&&title[end]!=0)end++;
                String text=new String(title,0,end,StandardCharsets.US_ASCII).trim();
                return text.matches("[ -~]{1,16}")?text:"";
            }
            if(gba){
                // Game Boy Advance header validation
                if(len<0xC4||len>32L*1024*1024)throw new Invalid("ROM Game Boy Advance incompleta ou acima de 32 MiB.");
                // A standard cartridge has a fixed byte and a complement over A0..BC.
                // Patched games can retain the original ARM branch and logo prefix
                // even when their title or revision changed without a new complement.
                in.seek(0xb2);
                if(in.readUnsignedByte()!=0x96)throw new Invalid("Identificador de cartucho GBA inválido.");
                in.seek(0xa0);
                int complement=-0x19;
                for(int i=0xa0;i<=0xbc;i++)complement-=in.readUnsignedByte();
                if((complement&255)!=in.readUnsignedByte()){
                    in.seek(3);
                    if(in.readUnsignedByte()!=0xea||in.readLong()!=0x24ffae51699aa221L)
                        throw new Invalid("Cabeçalho GBA inconsistente.");
                }
                in.seek(0xA0);
                byte[] title=new byte[12];in.readFully(title);
                String text=new String(title,StandardCharsets.US_ASCII).trim();
                return text.matches("[ -~]{1,12}")?text:"";
            }
            if(nes&&filename.endsWith(".fds")){
                boolean header=len>=16&&in.readInt()==0x4644531a;
                int count=header?in.read():(int)(len/65500);
                int offset=header?16:0;
                if(count<1||count>8||len!=offset+65500L*count)throw new Invalid("Tamanho de disco FDS inválido.");
                for(int i=0;i<count;i++){
                    in.seek(offset+65500L*i);
                    byte[] mark=new byte[14];
                    if(in.read()!=1)throw new Invalid("Lado FDS incompleto.");
                    in.readFully(mark);
                    if(!"*NINTENDO-HVC*".equals(new String(mark,StandardCharsets.US_ASCII)))throw new Invalid("Disco FDS inválido.");
                }
                return "";
            }
            if(nes&&(filename.endsWith(".unif")||filename.endsWith(".unf"))){
                if(len<32||len>MAX||in.readInt()!=0x554e4946)throw new Invalid("Cabeçalho UNIF inválido.");
                in.seek(32);boolean mapper=false,program=false;int chunks=0;
                String title="";boolean ambiguousTitle=false;
                while(in.getFilePointer()<len){
                    if(++chunks>4096||len-in.getFilePointer()<8)throw new Invalid("Índice UNIF inválido.");
                    int type=in.readInt(),n=Integer.reverseBytes(in.readInt());
                    long end=in.getFilePointer()+n;
                    if(n<0||end>len)throw new Invalid("Bloco UNIF incompleto.");
                    if(type==0x4d415052)mapper=n>=4&&n<=256;
                    if(type==0x50524730)program=n>=8192;
                    // UNIF NAME is optional. Ignore malformed metadata rather
                    // than rejecting otherwise valid ROMs or guessing a title.
                    if(type==0x4e414d45){
                        String candidate="";
                        if(n>0&&n<=512){
                            byte[] bytes=new byte[n];in.readFully(bytes);
                            int length=0;
                            while(length<bytes.length&&bytes[length]!=0)length++;
                            boolean padding=true;
                            for(int i=length;i<bytes.length;i++)if(bytes[i]!=0){padding=false;break;}
                            String value=new String(bytes,0,length,StandardCharsets.US_ASCII).trim();
                            if(padding&&value.matches("[ -~]{2,256}"))candidate=value;
                        }
                        if(candidate.isEmpty()||!title.isEmpty()&&!title.equals(candidate))ambiguousTitle=true;
                        else title=candidate;
                    }
                    in.seek(end);
                }
                if(!mapper||!program)throw new Invalid("Placa ou programa UNIF ausente.");
                return ambiguousTitle?"":title;
            }
            if(nes){
                if(len<16||len>MAX||in.readInt()!=0x4e45531a)throw new Invalid("Cabeçalho iNES inválido.");
                int p=in.read(),c=in.read(),flags=in.read(),type=in.read();
                in.read();int high=(type&12)==8?in.read():0;
                long prg=size(p,high&15,16384),chr=size(c,high>>4,8192);
                if(prg<8192||16+((flags&4)!=0?512:0)+prg+chr>len)throw new Invalid("ROM NES vazia ou incompleta.");
                return "";
            }
            int copier=len%1024==512?512:0;
            if(len-copier>=32768&&len-copier<=MAX&&(len-copier)%1024==0){
                for(int base:new int[]{0x7fc0,0xffc0,0x40ffc0,0x407fc0}){
                    if(base+64+copier>len)continue;
                    in.seek(base+copier);
                    byte[] title=new byte[21];in.readFully(title);
                    int mode=in.read()&0xef;in.read();int exponent=in.read();
                    in.seek(base+copier+0x3d);
                    if(in.read()<128||mode<0x20||mode>0x25||exponent<5||exponent>14)continue;
                    if((len-copier)<=(512L<<exponent))continue;
                    in.seek(base+copier+28);
                    int parity=in.readUnsignedShort()^in.readUnsignedShort();
                    String text=new String(title,StandardCharsets.US_ASCII).trim();
                    return parity==65535&&text.matches("[ -~]{2,21}")?text:"";
                }
            }
            throw new Invalid("Cabeçalho SNES inválido ou ROM incompleta.");
        }
    }
}
