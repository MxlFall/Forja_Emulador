package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Bounded PSP-specific validation before a disc or EBOOT can reach native code.
 * ISO and CSO share the same ISO9660 reader; PS1 PBP is deliberately rejected.
 * No game data is modified or extracted. */
final class PspImage140 {
    static final int SECTOR=2048, MAX_DIRECTORY=4*1024*1024, MAX_SFO=256*1024;
    static final long MAX_IMAGE=4L*1024*1024*1024;
    static final class Info {
        final String title,id,version,format;
        Info(Map<String,String> sfo,String format){
            title=sfo.getOrDefault("TITLE","");id=sfo.getOrDefault("DISC_ID","");version=sfo.getOrDefault("DISC_VERSION",sfo.getOrDefault("APP_VER",""));this.format=format;
        }
    }
    private PspImage140(){}
    private static IOException bad(String reason){return new IOException("Imagem PSP inválida: "+reason);}
    private static long u32(byte[] b,int at){return Integer.toUnsignedLong(ByteBuffer.wrap(b,at,4).order(ByteOrder.LITTLE_ENDIAN).getInt());}
    private static long b32(byte[] b,int at){return Integer.toUnsignedLong(ByteBuffer.wrap(b,at,4).order(ByteOrder.BIG_ENDIAN).getInt());}
    private static int u16(byte[] b,int at){return (b[at]&255)|((b[at+1]&255)<<8);}
    private static boolean magic(byte[] b,int at,String value){
        if(at<0||value.length()>b.length-at)return false;
        for(int i=0;i<value.length();i++)if((b[at+i]&255)!=value.charAt(i))return false;
        return true;
    }
    private static void range(long off,long n,long len)throws IOException{
        if(off<0||n<0||off>len||n>len-off)throw bad("posição fora do arquivo");
    }
    private static byte[] take(RandomAccessFile f,long off,int n)throws IOException{
        range(off,n,f.length());byte[] b=new byte[n];f.seek(off);f.readFully(b);return b;
    }
    private interface Image {long length();byte[] read(long off,int count)throws IOException;}
    private static final class Iso implements Image{
        final RandomAccessFile f;final long len;
        Iso(RandomAccessFile f)throws IOException{this.f=f;len=f.length();}
        public long length(){return len;}
        public byte[] read(long off,int count)throws IOException{return take(f,off,count);}
    }
    private static final class Cso implements Image{
        final RandomAccessFile f;final long len,tableEnd,header;final int shift,block;final long blocks;
        Cso(RandomAccessFile f)throws IOException{
            this.f=f;byte[] h=take(f,0,24);
            if(!magic(h,0,"CISO"))throw bad("assinatura CSO");
            // PPSSPP reads v0/v1 indexes directly after the 24-byte header:
            // several standard CSO writers leave header_size zero.
            header=24;len=ByteBuffer.wrap(h,8,8).order(ByteOrder.LITTLE_ENDIAN).getLong();
            long b=u32(h,16);shift=h[21]&255;
            // CSO v1 uses raw deflate or plain blocks. v2 has a different
            // compression contract; don't advertise support until tested.
            if((h[20]&255)>1||b<SECTOR||b>1024*1024||(b&(b-1))!=0||shift>11||len<17L*SECTOR||len>MAX_IMAGE||len%SECTOR!=0)
                throw bad("CSO v0/v1 com blocos compatíveis necessário");
            block=(int)b;blocks=(len+block-1)/block;long count=blocks+1;
            tableEnd=header+4*count;range(header,4*count,f.length());
            // Validate the entire index in bounded chunks without retaining
            // multi-megabyte arrays while scanning a large phone library.
            long fileSize=f.length();
            f.seek(header);byte[] chunk=new byte[4096];long pos=0,last=0,previous=0;
            while(pos<count){
                int n=(int)Math.min(count-pos,chunk.length/4);f.readFully(chunk,0,n*4);
                for(int i=0;i<n;i++,pos++){
                    long value=u32(chunk,i*4),next=offset(value);
                    if(pos==0){if(next<tableEnd||next>fileSize)throw bad("início CSO fora do conteúdo");}
                    else if(next<=last||next>fileSize||next-last>block+(1L<<shift)+64||((previous&0x80000000L)!=0&&next-last<Math.min((long)block,len-(pos-1)*block)))
                        throw bad("índice CSO fora do conteúdo");
                    last=next;previous=value;
                }
            }
        }
        private long offset(long v){return (v&0x7fffffffL)<<shift;}
        public long length(){return len;}
        private byte[] sector(int i)throws IOException{
            byte[] pair=take(f,header+4L*i,8);long first=u32(pair,0),a=offset(first),b=offset(u32(pair,4));
            if(b<=a||a<tableEnd||b>f.length()||b-a>block+(1L<<shift)+64)throw bad("índice CSO alterado");
            if((first&0x80000000L)!=0){
                int needed=(int)Math.min(block,len-(long)i*block);
                if(b-a<needed)throw bad("bloco CSO truncado");
                return Arrays.copyOf(take(f,a,needed),block);
            }
            byte[] encoded=take(f,a,(int)(b-a)),out=new byte[block];
            Inflater inflate=new Inflater(true);
            try{
                inflate.setInput(encoded);
                int pos=0;
                while(pos<out.length){int n=inflate.inflate(out,pos,out.length-pos);if(n==0)break;pos+=n;}
                if(pos!=out.length)throw bad("bloco deflate inválido");
                if(!inflate.finished()&&(inflate.inflate(new byte[1])!=0||!inflate.finished()))throw bad("bloco deflate excede setor");
                return out;
            }catch(DataFormatException e){throw bad("bloco deflate corrompido");}
            finally{inflate.end();}
        }
        public byte[] read(long off,int count)throws IOException{
            range(off,count,len);byte[] out=new byte[count];int pos=0;
            while(pos<count){int i=(int)(off/block),within=(int)(off%block),take=Math.min(count-pos,block-within);
                byte[] s=sector(i);System.arraycopy(s,within,out,pos,take);off+=take;pos+=take;}
            return out;
        }
    }
    private static final class Entry{
        final long offset,len;final boolean dir;
        Entry(long off,long len,boolean dir){this.offset=off;this.len=len;this.dir=dir;}
    }
    private static Entry record(Image image,byte[] b,int pos,int end)throws IOException{
        int n=b[pos]&255;if(n<34||n>end-pos)throw bad("registro ISO9660");
        int nameLen=b[pos+32]&255;if(nameLen==0||33+nameLen>n)throw bad("nome ISO9660");
        long extent=u32(b,pos+2),size=u32(b,pos+10);
        if(extent!=b32(b,pos+6)||size!=b32(b,pos+14))throw bad("campo ISO9660 inconsistente");
        if(b[pos+1]!=0||(b[pos+25]&0x80)!=0||b[pos+26]!=0||b[pos+27]!=0)throw bad("extent ISO9660 não suportado");
        long off=extent*SECTOR;range(off,size,image.length());
        return new Entry(off,size,(b[pos+25]&2)!=0);
    }
    private static Entry findOptional(Image image,Entry dir,String name,boolean wantDirectory)throws IOException{
        if(!dir.dir||dir.len<34||dir.len>MAX_DIRECTORY)throw bad("diretório ISO9660");
        byte[] data=image.read(dir.offset,(int)dir.len);Entry found=null;
        for(int i=0;i<data.length;){
            int n=data[i]&255;if(n==0){i=(i/SECTOR+1)*SECTOR;continue;}
            if(n>SECTOR-i%SECTOR)throw bad("registro cruza setor");
            // A directory can contain unrelated split/multi-extent files.
            // Only validate the full extent of the entry we will actually read.
            if(n<34||n>data.length-i)throw bad("registro ISO9660");
            int len=data[i+32]&255;
            if(len==0||33+len>n)throw bad("nome ISO9660");
            String got=new String(data,i+33,len,StandardCharsets.US_ASCII);
            int semi=got.indexOf(';');if(semi>=0)got=got.substring(0,semi);
            if(got.equalsIgnoreCase(name)){
                Entry entry=record(image,data,i,data.length);
                if(found!=null||entry.dir!=wantDirectory)throw bad("entrada PSP ambígua");
                found=entry;
            }
            i+=n;
        }
        return found;
    }
    private static Entry find(Image image,Entry dir,String name,boolean wantDirectory)throws IOException{
        Entry found=findOptional(image,dir,name,wantDirectory);
        if(found==null)throw bad("ausência de "+name);
        return found;
    }
    private static Map<String,String> sfo(byte[] data)throws IOException{
        if(data.length<20||data.length>MAX_SFO||!magic(data,0,"\0PSF"))throw bad("PARAM.SFO");
        long keys=u32(data,8),values=u32(data,12),count=u32(data,16);
        if(count>256||keys<20+16*count||values<keys||values>data.length)throw bad("índice PARAM.SFO");
        Map<String,String> result=new HashMap<>();
        for(int i=0;i<count;i++){
            int p=20+16*i;long k=keys+u16(data,p),v=values+u32(data,p+12),n=u32(data,p+4),max=u32(data,p+8);
            // Reserved capacity may exceed the bytes physically present at
            // the end of older SFOs. Read only the bounded used bytes.
            if(k>=values||n>max||v>data.length||n>data.length-v)throw bad("campo PARAM.SFO");
            int end=(int)k;while(end<values&&data[end]!=0)end++;
            if(end==values)throw bad("chave PARAM.SFO");
            String key=new String(data,(int)k,end-(int)k,StandardCharsets.US_ASCII);
            // Vendor and localized entries are optional. Never interpret their
            // contents as required metadata or reject a game over an unknown key.
            if(!Arrays.asList("TITLE","CATEGORY","DISC_ID","DISC_VERSION","APP_VER").contains(key))continue;
            if(u16(data,p+2)==0x0204){
                if(n==0)continue;
                int stop=(int)v,limit=(int)(v+n);
                while(stop<limit&&data[stop]!=0)stop++;
                String str=new String(data,(int)v,stop-(int)v,StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}]"," ").trim();
                if(str.length()>512||result.put(key,str)!=null)throw bad("texto PARAM.SFO ambíguo");
            }
        }
        return result;
    }
    private static boolean executable(byte[] h){
        // Native PSP ELF is 32-bit, little endian, MIPS (EM_MIPS=8).
        return magic(h,0,"~PSP")||magic(h,0,"~SCE")||
            (h.length>=20&&magic(h,0,"\u007fELF")&&h[4]==1&&h[5]==1&&u16(h,18)==8);
    }
    private static Info disc(Image image,String kind)throws IOException{
        if(image.length()<17L*SECTOR||image.length()>MAX_IMAGE||image.length()%SECTOR!=0)throw bad("tamanho ISO");
        Entry root=null;boolean standardPsp=false;
        for(int sector=16;sector<80&&(sector+1L)*SECTOR<=image.length();sector++){
            byte[] v=image.read((long)sector*SECTOR,SECTOR);
            if(!magic(v,1,"CD001")||v[6]!=1)throw bad("descritor ISO9660");
            if((v[0]&255)==255)break;
            if(v[0]==1){
                if(u16(v,128)!=SECTOR||((v[130]&255)<<8|(v[131]&255))!=SECTOR)throw bad("setor ISO9660");
                String system=new String(v,8,32,StandardCharsets.US_ASCII).trim();
                standardPsp=system.startsWith("PSP GAME")||system.startsWith("\"PSP GAME\"");
                if(system.startsWith("PLAYSTATION")||system.startsWith("PS3"))throw bad("disco não é PSP");
                root=record(image,v,156,SECTOR);break;
            }
        }
        if(root==null)throw bad("volume ISO9660");
        Entry game=find(image,root,"PSP_GAME",true);
        Entry metadata=findOptional(image,game,"PARAM.SFO",false);
        Map<String,String> fields=Collections.emptyMap();
        if(metadata!=null){
            if(metadata.len<20||metadata.len>MAX_SFO)throw bad("PARAM.SFO tamanho");
            fields=sfo(image.read(metadata.offset,(int)metadata.len));
        }else if(!standardPsp)throw bad("ausência de PARAM.SFO");
        // Some homebrew discs have no title metadata. The PSP system ID,
        // PSP_GAME directory and a native executable are still required.
        // Real PPSSPP identifies a disc from the system ID or PSP_GAME.
        // Keep metadata and executable checks for discovery, accepting a
        // valid alternative BOOT.BIN used by patched/homebrew disc images.
        if("ME".equals(fields.get("CATEGORY")))throw bad("categoria não é jogo UMD PSP");
        Entry sys=find(image,game,"SYSDIR",true),boot=findOptional(image,sys,"EBOOT.BIN",false);
        boolean valid=boot!=null&&boot.len>=20&&executable(image.read(boot.offset,20));
        if(!valid){
            boot=findOptional(image,sys,"BOOT.BIN",false);
            valid=boot!=null&&boot.len>=20&&executable(image.read(boot.offset,20));
        }
        if(!valid)throw bad("executável PSP ausente");
        if(!standardPsp&&!"UG".equals(fields.get("CATEGORY")))throw bad("categoria não é jogo UMD PSP");
        return new Info(fields,kind);
    }
    private static Info pbp(RandomAccessFile f)throws IOException{
        byte[] h=take(f,0,40);
        if(!magic(h,0,"\0PBP"))throw bad("assinatura PBP");
        long[] offsets=new long[8];long before=40;
        for(int i=0;i<8;i++){long at=u32(h,8+4*i);if(at<before||at>f.length())throw bad("índice PBP");offsets[i]=at;before=at;}
        long sfoLen=offsets[1]-offsets[0],exeLen=offsets[7]-offsets[6];
        if(sfoLen<20||sfoLen>MAX_SFO||exeLen<20)throw bad("PARAM.SFO ou DATA.PSP ausente");
        Map<String,String> fields=sfo(take(f,offsets[0],(int)sfoLen));
        String category=fields.get("CATEGORY");
        if(!"MG".equals(category)&&!"EG".equals(category))throw bad("categoria PBP não é PSP (PS1 não suportado aqui)");
        if(!executable(take(f,offsets[6],20)))throw bad("DATA.PSP");
        long rest=f.length()-offsets[7];if(rest>=10){
            byte[] psar=take(f,offsets[7],10);
            if(magic(psar,0,"PSISOIMG")||magic(psar,0,"PSTITLEIMG"))throw bad("PS1 EBOOT");
        }
        return new Info(fields,"pbp");
    }
    static Info inspect(File source)throws IOException{
        File file=source.getCanonicalFile();
        if(!file.isFile()||file.length()<40||file.length()>MAX_IMAGE)throw bad("arquivo ausente ou tamanho");
        String name=file.getName().toLowerCase(Locale.ROOT);
        try(RandomAccessFile f=new RandomAccessFile(file,"r")){
            if(name.endsWith(".iso"))return disc(new Iso(f),"iso");
            if(name.endsWith(".cso"))return disc(new Cso(f),"cso");
            if(name.endsWith(".pbp"))return pbp(f);
            throw bad("formato não validado");
        }
    }
}
