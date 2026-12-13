package com.mxlfall.forjaemulador;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;
import com.github.junrar.Archive;
import com.github.junrar.rarfile.FileHeader;
import com.github.junrar.rarfile.HostSystem;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;
import org.apache.commons.compress.archivers.sevenz.SevenZFileOptions;

/** Readers adapted from Forja forja-rebuild. RAR4, RAR5 and 7z; no links or filesystem metadata restored. */
final class AdditionalArchives86 {
    static String format(String name){String n=name.toLowerCase(Locale.ROOT);return n.endsWith(".zip")?"zip":n.endsWith(".rar")?"rar":n.endsWith(".7z")?"7z":"";}
    static void check(BooleanSupplier stop)throws IOException{if(stop.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");}
    private static final byte[] SIGNATURE={0x52,0x61,0x72,0x21,0x1a,0x07,0x00};
    private static void checkInterrupted()throws IOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Importação cancelada.");
    }
    private static int u16(RandomAccessFile in)throws IOException{return in.readUnsignedByte()|(in.readUnsignedByte()<<8);}
    private static long u32(RandomAccessFile in)throws IOException{return (long)u16(in)|((long)u16(in)<<16);}
    // Reject unsupported or excessive headers before the third-party parser
    // constructs its list. Allow normal RAR4 file headers and non-file records.
    static void preflight(File source,BooleanSupplier cancelled)throws IOException{
        if(!source.isFile()||!source.getAbsolutePath().equals(source.getCanonicalPath()))throw new IOException("RAR inválido ou grande demais.");
        try(RandomAccessFile in=new RandomAccessFile(source,"r")){
            byte[] magic=new byte[7];in.readFully(magic);
            if(magic[0]==0x52&&magic[1]==0x61&&magic[2]==0x72&&magic[3]==0x21&&magic[4]==0x1a&&magic[5]==0x07&&magic[6]==1)throw new IOException("RAR5 ainda não suportado. Extraia o arquivo antes de importar.");
            if(!Arrays.equals(magic,SIGNATURE))throw new IOException("Assinatura RAR4 inválida.");
            int count=0;boolean main=false,end=false;long metadata=0;
            while(in.getFilePointer()<in.length()){
                check(cancelled);
                long start=in.getFilePointer();if(++count>ZipExtraction.MAX_ENTRIES+100)throw new IOException("RAR com registros demais.");
                int expected=u16(in);int type=in.readUnsignedByte(),flags=u16(in),size=u16(in);
                if(size<7||size>in.length()-start)throw new IOException("Cabeçalho RAR inválido.");
                metadata+=size;if(metadata>16L*1024*1024)throw new IOException("Metadados RAR excedem o limite.");
                byte[] header=new byte[size-2];in.seek(start+2);in.readFully(header);
                CRC32 crc=new CRC32();crc.update(header);
                if((crc.getValue()&0xffff)!=expected)throw new IOException("CRC do cabeçalho RAR4 inválido.");
                in.seek(start+7);
                if(!main&&type!=0x73)throw new IOException("Cabeçalho principal RAR ausente.");
                if(type==0x73){
                    if(main||size<13||(flags&0x0001)!=0)throw new IOException("RAR4 multipartes ou inválido.");
                    if((flags&0x0080)!=0)throw new IOException("RAR4 com cabeçalhos criptografados não suportado.");
                    main=true;
                }
                long packed=0;
                if((flags&0x8000)!=0||type==0x74||type==0x7a){
                    if(size<11)throw new IOException("Registro RAR incompleto.");
                    packed=u32(in);
                }
                if(type==0x74||type==0x7a){
                    if(size<32||(flags&0x0003)!=0)throw new IOException("Entrada RAR dividida não suportada.");
                    if((flags&0x0100)!=0){if(size<40)throw new IOException("Cabeçalho grande inválido");in.seek(start+32);long high=u32(in);u32(in);if(high>0x7fffffffL)throw new IOException("Tamanho inválido");packed|=high<<32;}
                }
                if(packed<0||packed>in.length()-start-size)throw new IOException("Tamanho inválido");long next=start+size+packed;
                if(next<=start||next>in.length())throw new IOException("Tamanho RAR inválido.");
                in.seek(next);
                if(type==0x7b){end=true;break;}
            }
            if(!main||!end)throw new IOException("RAR incompleto ou sem final válido.");
        }
    }

    static final class Entry{
        final String path;final boolean directory;final long size,crc;final byte[] blake97,mac99;
        Entry(String p,boolean d,long s,long c)throws IOException{this(p,d,s,c,null);}
        Entry(String p,boolean d,long s,long c,byte[] blake)throws IOException{this(p,d,s,c,blake,null);}
        Entry(String p,boolean d,long s,long c,byte[] blake,byte[] mac)throws IOException{path=ZipExtraction.path(p,d);directory=d;size=s;crc=c;blake97=blake==null?null:blake.clone();mac99=mac==null?null:mac.clone();if(s<0||d&&s!=0||blake!=null&&blake.length!=32||mac!=null&&mac.length!=32)throw new IOException("Tamanho inválido");}
    }
    static Entry entry(FileHeader h)throws IOException{
        if(h.isSplitBefore()||h.isSplitAfter())throw new IOException("RAR dividido");
        if(h.getHostOS()==HostSystem.unix){int k=h.getFileAttr()&0170000;if(k!=0&&k!=0100000&&k!=0040000)throw new IOException("Tipo especial");}
        return new Entry(h.getFileName().replace('\\','/'),h.isDirectory(),h.getFullUnpackSize(),Integer.toUnsignedLong(h.getFileCRC()));
    }
    static Entry entry(SevenZArchiveEntry e)throws IOException{
        if(e.isAntiItem())throw new IOException("Entrada de remoção");
        if(e.getHasWindowsAttributes()){int a=e.getWindowsAttributes(),k=(a>>>16)&0170000;if((a&0x400)!=0||k!=0&&k!=0100000&&k!=0040000)throw new IOException("Tipo especial");}
        return new Entry(e.getName(),e.isDirectory(),e.getSize(),e.getHasCrc()?e.getCrcValue():-1);
    }
    static long validate(List<Entry> entries,String member)throws IOException{
        if(entries.isEmpty()||entries.size()>ZipExtraction.MAX_ENTRIES)throw new IOException("Limite de entradas");
        Set<String> seen=new HashSet<>();Map<String,String> spelling=new HashMap<>();Map<String,Boolean> types=new HashMap<>();long total=0;boolean found=member==null;
        for(Entry e:entries){
            if(!seen.add(e.path.toLowerCase(Locale.ROOT)))throw new IOException("Entrada duplicada");
            String[] parts=e.path.split("/");String prefix="";
            for(int i=0;i<parts.length;i++){
                prefix+=(i==0?"":"/")+parts[i];String key=prefix.toLowerCase(Locale.ROOT);boolean dir=i<parts.length-1||e.directory;
                String prior=spelling.putIfAbsent(key,prefix);Boolean type=types.putIfAbsent(key,dir);
                if(types.size()>ZipExtraction.MAX_ENTRIES*4)throw new IOException("Limite de diretórios implícitos");
                if(prior!=null&&!prior.equals(prefix)||type!=null&&type!=dir)throw new IOException("Conflito de caminhos");
            }
            if(e.size>Long.MAX_VALUE-total)throw new IOException("Tamanho inválido");
            total+=e.size;if(!e.directory&&e.path.equals(member))found=true;
        }
        if(!found)throw new IOException("Entrada do jogo não encontrada");return total;
    }
    static List<Entry> entries(Archive ar,BooleanSupplier stop)throws Exception{
        if(ar.getMainHeader()==null||ar.getMainHeader().isMultiVolume()||ar.isEncrypted())throw new IOException("RAR com cabeçalhos criptografados ou dividido");
        List<Entry> out=new ArrayList<>();for(FileHeader h:ar.getFileHeaders()){check(stop);if(out.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Limite de entradas");out.add(entry(h));}return out;
    }
    static List<Entry> entries(SevenZFile ar,BooleanSupplier stop)throws Exception{
        List<Entry> out=new ArrayList<>();for(SevenZArchiveEntry e:ar.getEntries()){check(stop);if(out.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Limite de entradas");out.add(entry(e));}return out;
    }
    static SevenZFile seven(File f,char[] password)throws IOException{
        SevenZFileOptions opts=SevenZFileOptions.builder().withMaxMemoryLimitInKb(64*1024).build();
        return password==null||password.length==0?new SevenZFile(f,opts):new SevenZFile(f,password,opts);
    }
    static Archive rar(File f,char[] password)throws Exception{return password==null||password.length==0?new Archive(f):new Archive(f,new String(password));}
    static net.lingala.zip4j.ZipFile zip(File f,char[] password)throws IOException{ZipMetadata88.check(f);return password==null||password.length==0?new net.lingala.zip4j.ZipFile(f):new net.lingala.zip4j.ZipFile(f,password);}
    static List<Entry> zipEntries(net.lingala.zip4j.ZipFile zip,BooleanSupplier stop)throws Exception{
        if(zip.isSplitArchive())throw new IOException("ZIP multipartes não suportado");
        List<Entry> out=new ArrayList<>();
        for(net.lingala.zip4j.model.FileHeader h:zip.getFileHeaders()){
            check(stop);if(out.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Limite de entradas");
            byte[] attr=h.getExternalFileAttributes();
            if(attr!=null&&attr.length>=4){int kind=((attr[3]&255)<<8|(attr[2]&255))&0170000;if(kind!=0&&kind!=0100000&&kind!=0040000)throw new IOException("Tipo especial");}
            long crc=h.getCrc();
            if(h.getAesExtraDataRecord()!=null&&crc==0)crc=-1; // AE-2 integrity is verified by Zip4j.
            out.add(new Entry(h.getFileName(),h.isDirectory(),h.getUncompressedSize(),crc));
        }
        return out;
    }
    static List<Entry> inspect(File f,String format,char[] password,BooleanSupplier stop)throws Exception{
        List<Entry> out;
        if("rar".equals(format)){if(ForjaRar5Import.matches(f)){try(Rar5Protection99.Prepared prepared=Rar5Protection99.prepare(f,password,stop)){out=new ArrayList<>();for(Entry e:prepared.plan)out.add(new Entry(e.path,e.directory,e.size,e.crc,e.blake97));}}else{try(Rar4Headers98.Prepared prepared=Rar4Headers98.prepare(f,password,stop)){preflight(prepared.file.getCanonicalFile(),stop);try(Archive ar=rar(prepared.file,password)){out=entries(ar,stop);}}}}
        else if("7z".equals(format)){try(SevenZFile ar=seven(f,password)){out=entries(ar,stop);}}
        else if("zip".equals(format)){try(net.lingala.zip4j.ZipFile ar=zip(f,password)){out=zipEntries(ar,stop);}}
        else throw new IOException("Formato inválido");
        validate(out,null);return out;
    }
    interface Writer{void write(OutputStream out)throws Exception;}
    static long write(Entry e,ZipExtraction.PublicSink85 sink,Writer writer,BooleanSupplier stop,ZipExtraction.Progress progress,long before,long total)throws Exception{
        check(stop);if(e.directory){sink.directory(e.path);return 0;}
        CRC32 crc=new CRC32();java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");long[] count={0};Blake2sp97 blake=e.blake97==null?null:new Blake2sp97();
        try(OutputStream target=sink.open(e.path)){
            if(target==null)throw new IOException("Destino indisponível");
            writer.write(new OutputStream(){
                @Override public void write(int b)throws IOException{write(new byte[]{(byte)b},0,1);}
                @Override public void write(byte[] b,int off,int len)throws IOException{
                    check(stop);if(len<0||len>e.size-count[0])throw new IOException("Tamanho extraído inválido");
                    target.write(b,off,len);count[0]+=len;crc.update(b,off,len);hash.update(b,off,len);if(blake!=null)blake.update(b,off,len);progress.update(before+count[0],total);
                }
            });
        }
        long actualCrc=e.mac99==null?crc.getValue():Rar5Protection99.keyedCrc(crc.getValue(),e.mac99);
        byte[] actualHash=blake==null?null:blake.finish();
        if(actualHash!=null&&e.mac99!=null)actualHash=Rar5Protection99.hmac(e.mac99,actualHash);
        if(count[0]!=e.size||e.crc>=0&&actualCrc!=e.crc||actualHash!=null&&!java.security.MessageDigest.isEqual(actualHash,e.blake97))throw new IOException("Integridade inválida");
        try(InputStream in=sink.read(e.path)){if(in==null||!ZipExtraction.hex83(hash.digest()).equals(ZipExtraction.digest83(in,stop)))throw new IOException("Gravação incompleta");}
        return count[0];
    }
    static ZipExtraction.Result extract(File f,String format,String member,char[] password,BooleanSupplier stop,ZipExtraction.Progress progress,ZipExtraction.PublicSink85 sink)throws Exception{
        long written=0;int files=0;
        if("zip".equals(format)){
            try(net.lingala.zip4j.ZipFile ar=zip(f,password)){
                List<Entry> plan=zipEntries(ar,stop);long total=validate(plan,member);progress.update(0,total);int i=0;byte[] buffer=new byte[65536];
                for(net.lingala.zip4j.model.FileHeader h:ar.getFileHeaders()){
                    Entry e=plan.get(i++);if(h.isEncrypted()&&(password==null||password.length==0))throw new IOException("Senha necessária");
                    written+=write(e,sink,out->{try(InputStream in=ar.getInputStream(h)){int n;while((n=in.read(buffer))!=-1){check(stop);if(n>0)out.write(buffer,0,n);}}},stop,progress,written,total);
                    if(!e.directory)files++;
                }
            }
        }else if("rar".equals(format)&&ForjaRar5Import.matches(f)){
            try(Rar5Protection99.Prepared prepared=Rar5Protection99.prepare(f,password,stop)){
            List<Entry> plan=prepared.plan;long total=validate(plan,member);progress.update(0,total);
            try(ForjaRar5Import ar=new ForjaRar5Import(prepared.file)){
                byte[] buffer=new byte[65536];int i=0;Entry e;
                while((e=ar.next(stop))!=null){
                    if(i>=plan.size())throw new IOException("Índice alterado");
                    Entry prior=plan.get(i++);
                    if(!e.path.equals(prior.path)||e.size!=prior.size||e.directory!=prior.directory)throw new IOException("Índice alterado");
                    if(e.directory){ar.readTo(new OutputStream(){public void write(int v)throws IOException{throw new IOException("Pasta com conteúdo");}},buffer,stop);sink.directory(e.path);}
                    else{written+=write(prior,sink,out->ar.readTo(out,buffer,stop),stop,progress,written,total);files++;}
                }
                if(i!=plan.size())throw new IOException("Índice incompleto");
            }
            }
        }else if("rar".equals(format)){
            try(Rar4Headers98.Prepared prepared=Rar4Headers98.prepare(f,password,stop)){
            preflight(prepared.file.getCanonicalFile(),stop);try(Archive ar=rar(prepared.file,password)){
                List<Entry> plan=entries(ar,stop);long total=validate(plan,member);progress.update(0,total);int i=0;
                for(FileHeader h:ar.getFileHeaders()){Entry e=plan.get(i++);if(h.isEncrypted()&&(password==null||password.length==0))throw new IOException("Senha necessária");written+=write(e,sink,out->ar.extractFile(h,out),stop,progress,written,total);if(!e.directory)files++;}
            }
            }
        }else if("7z".equals(format)){
            try(SevenZFile ar=seven(f,password)){
                List<Entry> plan=entries(ar,stop);long total=validate(plan,member);progress.update(0,total);int i=0;byte[] buffer=new byte[65536];SevenZArchiveEntry current;
                while((current=ar.getNextEntry())!=null){check(stop);if(i>=plan.size())throw new IOException("Índice alterado");
                    Entry e=entry(current),p=plan.get(i++);if(!e.path.equals(p.path)||e.size!=p.size||e.directory!=p.directory)throw new IOException("Índice alterado");
                    written+=write(e,sink,out->{int n;while((n=ar.read(buffer))!=-1){check(stop);if(n>0)out.write(buffer,0,n);}},stop,progress,written,total);if(!e.directory)files++;
                }
                if(i!=plan.size())throw new IOException("Índice incompleto");
            }
        }else throw new IOException("Formato inválido");
        check(stop);return new ZipExtraction.Result(written,files);
    }
    static ZipExtraction.Result extractPrivate(File f,String format,File root,String member,char[] password,BooleanSupplier stop,ZipExtraction.Progress progress)throws Exception{
        if(root.exists()||!root.mkdir())throw new IOException("Destino existente");
        boolean success=false;
        try{
            File canonical=root.getCanonicalFile();
            ZipExtraction.PublicSink85 sink=new ZipExtraction.PublicSink85(){
                File checked(String path)throws IOException{File f=new File(canonical,path);if(!f.getCanonicalFile().equals(f.getAbsoluteFile())||!f.getPath().startsWith(canonical.getPath()+File.separator))throw new IOException("Destino inválido");return f;}
                public void directory(String path)throws Exception{File f=checked(path);if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Pasta indisponível");}
                public OutputStream open(String path)throws Exception{
                    File f=checked(path),parent=f.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs()||!f.createNewFile())throw new IOException("Destino indisponível");
                    return new FilterOutputStream(new FileOutputStream(f)){
                        @Override public void write(byte[] b,int off,int len)throws IOException{if(!ZipExtraction.fits(root.getUsableSpace(),len))throw new IOException("Espaço insuficiente");out.write(b,off,len);}
                    };
                }
                public InputStream read(String path)throws Exception{return new FileInputStream(checked(path));}
            };
            ZipExtraction.Result r=extract(f,format,member,password,stop,(done,total)->{if(done==0&&!ZipExtraction.fits(root.getUsableSpace(),total))throw new IllegalStateException("Espaço insuficiente");progress.update(done,total);},sink);
            success=true;return r;
        }finally{if(!success)ZipExtraction.remove(root);}
    }
}
