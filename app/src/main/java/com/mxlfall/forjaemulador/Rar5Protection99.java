package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** RAR5 AES-256 normalization for the read-only decoder. Only private temporaries, no original writes.
 * Independently verify keyed checksums after decoding; reject unsupported encryption/volume variants.
 */
final class Rar5Protection99 {
    static final byte[] MAGIC={0x52,0x61,0x72,0x21,0x1a,0x07,1,0};
    private static final int MAX_HEADER=2*1024*1024;
    static final class Key implements AutoCloseable {
        final byte[] aes,hash,check;
        Key(byte[] aes,byte[] hash,byte[] check){this.aes=aes;this.hash=hash;this.check=check;}
        public void close(){Arrays.fill(aes,(byte)0);Arrays.fill(hash,(byte)0);Arrays.fill(check,(byte)0);}
    }
    // Bound cumulative expensive KDF operations, including headers and every file salt.
    // This does not cap extracted bytes; typical log=15 permits over 16,000 salts.
    static final class KdfBudget {
        private long remaining;
        KdfBudget(){this(1L<<29);}
        KdfBudget(long rounds){if(rounds<0)throw new IllegalArgumentException();remaining=rounds;}
        void charge(int log)throws IOException{
            if(log<0||log>20)throw new IOException("Custo de senha RAR5 inválido");
            long cost=(1L<<log)+32;
            if(cost>remaining)throw new IOException("Limite de processamento de senhas RAR5; extraia externamente");
            remaining-=cost;
        }
    }
    static Key derive(char[] password,byte[] salt,int log,BooleanSupplier stop)throws Exception{
        if(password==null||password.length==0||password.length>256||salt.length!=16||log<0||log>20)throw new IOException("Senha necessária ou custo de senha RAR5 não suportado");
        ByteBuffer encoded=StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(password));
        byte[] raw=new byte[encoded.remaining()];encoded.get(raw);
        if(encoded.hasArray())Arrays.fill(encoded.array(),(byte)0);
        byte[] u=null,next=null,acc=null,aes=null,hash=null,check=null;
        boolean success=false;
        try{
            Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(raw,"HmacSHA256"));
            mac.update(salt);u=mac.doFinal(new byte[]{0,0,0,1});next=new byte[32];acc=u.clone();
            int rounds=1<<log;
            for(int i=1;i<rounds+32;i++){
                if((i&1023)==0)AdditionalArchives86.check(stop);
                if(i==rounds)aes=acc.clone();
                if(i==rounds+16)hash=acc.clone();
                mac.update(u);mac.doFinal(next,0);byte[] swap=u;u=next;next=swap;
                for(int k=0;k<32;k++)acc[k]^=u[k];
            }
            check=new byte[8];for(int i=0;i<32;i++)check[i&7]^=acc[i];
            AdditionalArchives86.check(stop);
            success=true;return new Key(aes,hash,check);
        }finally{
            Arrays.fill(raw,(byte)0);if(u!=null)Arrays.fill(u,(byte)0);if(next!=null)Arrays.fill(next,(byte)0);if(acc!=null)Arrays.fill(acc,(byte)0);
            if(!success){if(aes!=null)Arrays.fill(aes,(byte)0);if(hash!=null)Arrays.fill(hash,(byte)0);if(check!=null)Arrays.fill(check,(byte)0);}
        }
    }
    static byte[] hmac(byte[] key,byte[] data)throws IOException{
        try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(data);}
        catch(java.security.GeneralSecurityException ex){throw new IOException("HMAC indisponível",ex);}
    }
    static long keyedCrc(long crc,byte[] key)throws IOException{
        byte[] raw={(byte)crc,(byte)(crc>>>8),(byte)(crc>>>16),(byte)(crc>>>24)};
        byte[] value=hmac(key,raw);long out=0;
        for(int i=0;i<32;i++)out^=(long)(value[i]&255)<<((i&3)*8);
        Arrays.fill(value,(byte)0);return out;
    }
    private static Cipher cipher(Key key,byte[] iv)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key.aes,"AES"),new IvParameterSpec(iv));
        return cipher;
    }
    private static long vint(DataInput in)throws IOException{
        long value=0;
        for(int i=0;i<9;i++){int b=in.readUnsignedByte();value|=(long)(b&127)<<(7*i);if((b&128)==0)return value;}
        throw new IOException("Inteiro RAR5 inválido");
    }
    private static byte[] v(long n)throws IOException{
        if(n<0)throw new IOException("Inteiro negativo");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        while(n>=128){out.write((int)(n&127)|128);n>>>=7;}out.write((int)n);return out.toByteArray();
    }
    private static long u32(DataInput in)throws IOException{
        return (long)in.readUnsignedByte()|((long)in.readUnsignedByte()<<8)|((long)in.readUnsignedByte()<<16)|((long)in.readUnsignedByte()<<24);
    }
    private static void put32(OutputStream out,long n)throws IOException{for(int i=0;i<4;i++)out.write((int)(n>>>(8*i))&255);}
    private static byte[] bytes(DataInput in,int size)throws IOException{byte[] data=new byte[size];in.readFully(data);return data;}
    private static byte[] block(RandomAccessFile in,Key key)throws Exception{
        if(key==null){
            long crc=u32(in);ByteArrayOutputStream length=new ByteArrayOutputStream();long n=0;
            for(int i=0;i<9;i++){
                int b=in.readUnsignedByte();length.write(b);n|=(long)(b&127)<<(7*i);
                if((b&128)==0)break;if(i==8)throw new IOException("Tamanho RAR5 inválido");
            }
            if(n<2||n>MAX_HEADER||n>in.length()-in.getFilePointer())throw new IOException("Cabeçalho RAR5 inválido");
            byte[] body=bytes(in,(int)n);CRC32 verify=new CRC32();verify.update(length.toByteArray());verify.update(body);
            if(verify.getValue()!=crc)throw new IOException("CRC de cabeçalho RAR5 inválido");return body;
        }
        byte[] iv=bytes(in,16),first=bytes(in,16),prefix=cipher(key,iv).doFinal(first),plain=null;
        try{
            ByteArrayInputStream head=new ByteArrayInputStream(prefix);DataInputStream h=new DataInputStream(head);
            long crc=u32(h),length=vint(h);int offset=16-head.available();
            if(length<2||length>MAX_HEADER)throw new IOException("Senha incorreta ou cabeçalho RAR5 inválido");
            int used=offset+(int)length,padded=(used+15)&~15;
            if(padded<16||padded-16>in.length()-in.getFilePointer())throw new IOException("Cabeçalho cifrado incompleto");
            byte[] encrypted=new byte[padded];System.arraycopy(first,0,encrypted,0,16);in.readFully(encrypted,16,padded-16);
            plain=cipher(key,iv).doFinal(encrypted);CRC32 verify=new CRC32();verify.update(plain,4,used-4);
            if(verify.getValue()!=crc)throw new IOException("Senha incorreta ou CRC RAR5 inválido");
            return Arrays.copyOfRange(plain,offset,used);
        }finally{Arrays.fill(prefix,(byte)0);if(plain!=null)Arrays.fill(plain,(byte)0);}
    }
    private static void emit(OutputStream out,long type,long flags,long packed,byte[] fields,byte[] extra)throws IOException{
        flags=extra.length>0?flags|1:flags&~1L;flags=packed>0?flags|2:flags&~2L;
        ByteArrayOutputStream body=new ByteArrayOutputStream();body.write(v(type));body.write(v(flags));
        if(extra.length>0)body.write(v(extra.length));if(packed>0)body.write(v(packed));body.write(fields);body.write(extra);
        byte[] raw=body.toByteArray(),length=v(raw.length);CRC32 crc=new CRC32();crc.update(length);crc.update(raw);
        put32(out,crc.getValue());out.write(length);out.write(raw);
    }
    private static final class Encryption implements AutoCloseable{
        final Key key;final byte[] iv;final boolean mac,checked;
        Encryption(Key key,byte[] iv,boolean mac,boolean checked){this.key=key;this.iv=iv;this.mac=mac;this.checked=checked;}
        public void close(){key.close();}
    }
    private static Encryption encryption(byte[] raw,boolean header,char[] password,BooleanSupplier stop,KdfBudget budget)throws Exception{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw));
        long version=vint(in),flags=vint(in);
        if(version!=0||(flags&~(header?1L:3L))!=0)throw new IOException("Variante de criptografia RAR5 não suportada");
        int log=in.readUnsignedByte();byte[] salt=bytes(in,16),iv=header?null:bytes(in,16);
        byte[] check=null;
        if((flags&1)!=0){
            check=bytes(in,8);byte[] checksum=bytes(in,4);
            if(!MessageDigest.isEqual(checksum,Arrays.copyOf(MessageDigest.getInstance("SHA-256").digest(check),4)))throw new IOException("Verificador de senha RAR5 inválido");
        }
        if(in.available()!=0)throw new IOException("Registro de criptografia RAR5 inválido");
        budget.charge(log);Key key=derive(password,salt,log,stop);
        if(check!=null&&!MessageDigest.isEqual(check,key.check)){key.close();throw new IOException("Senha RAR5 incorreta");}
        return new Encryption(key,iv,(flags&2)!=0,check!=null);
    }
    private static final class Extras implements AutoCloseable {
        Encryption crypt;byte[] hash;final ByteArrayOutputStream kept=new ByteArrayOutputStream(),withoutHash=new ByteArrayOutputStream();
        public void close(){if(crypt!=null)crypt.close();}
    }
    private static Extras extras(byte[] raw,char[] password,BooleanSupplier stop,KdfBudget budget)throws Exception{
        Extras result=new Extras();boolean success=false;
        try{
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw));int records=0;
            while(in.available()>0){
                AdditionalArchives86.check(stop);long len=vint(in);
                if(++records>1024||len<1||len>in.available())throw new IOException("Registro extra RAR5 inválido");
                byte[] record=bytes(in,(int)len);DataInputStream field=new DataInputStream(new ByteArrayInputStream(record));long type=vint(field);
                if(type==1){
                    if(result.crypt!=null)throw new IOException("Criptografia RAR5 duplicada");
                    result.crypt=encryption(bytes(field,field.available()),false,password,stop,budget);continue;
                }
                if(type==5)throw new IOException("Redirecionamento RAR5 não suportado");
                if(type==2&&vint(field)==0){
                    if(result.hash!=null||field.available()!=32)throw new IOException("Hash RAR5 inválido");
                    result.hash=bytes(field,32);
                    result.kept.write(v(len));result.kept.write(record);continue;
                }
                result.kept.write(v(len));result.kept.write(record);result.withoutHash.write(v(len));result.withoutHash.write(record);
            }
            success=true;return result;
        }finally{if(!success)result.close();}
    }
    private static void transfer(RandomAccessFile in,OutputStream out,long packed,long output,Encryption crypt,BooleanSupplier stop)throws Exception{
        if(packed<0||output<0||output>packed||packed>in.length()-in.getFilePointer())throw new IOException("Tamanho RAR5 inválido");
        if(crypt!=null&&(packed&15)!=0)throw new IOException("Dados RAR5 cifrados não alinhados");
        Cipher aes=crypt==null?null:cipher(crypt.key,crypt.iv);
        byte[] buffer=new byte[65536];
        try{
            while(packed>0){
                AdditionalArchives86.check(stop);
                int n=(int)Math.min(buffer.length,packed);in.readFully(buffer,0,n);packed-=n;
                byte[] plain=aes==null?buffer:aes.update(buffer,0,n);
                if(plain==null)continue;
                int emit=(int)Math.min(output,plain==buffer?n:plain.length);out.write(plain,0,emit);output-=emit;
                if(plain!=buffer)Arrays.fill(plain,(byte)0);
            }
            if(aes!=null){byte[] tail=aes.doFinal();int n=(int)Math.min(output,tail.length);out.write(tail,0,n);output-=n;Arrays.fill(tail,(byte)0);}
            if(output!=0)throw new IOException("Dados RAR5 incompletos");
        }finally{Arrays.fill(buffer,(byte)0);}
    }
    static final class Prepared implements AutoCloseable{
        final File file;final List<AdditionalArchives86.Entry> plan;final boolean temporary;
        Prepared(File file,List<AdditionalArchives86.Entry> plan,boolean temporary){this.file=file;this.plan=plan;this.temporary=temporary;}
        public void close()throws IOException{
            for(AdditionalArchives86.Entry e:plan)if(e.mac99!=null)Arrays.fill(e.mac99,(byte)0);
            if(temporary&&file.exists()&&!file.delete())throw new IOException("Não foi possível limpar RAR5 temporário");
        }
    }
    static Prepared prepare(File source,char[] password,BooleanSupplier stop)throws Exception{
        File original=source.getCanonicalFile();
        if(password==null||password.length==0)return new Prepared(original,ForjaRar5Import.inspect(original,stop),false);
        try{return new Prepared(original,ForjaRar5Import.inspect(original,stop),false);}
        catch(IOException unsupported){AdditionalArchives86.check(stop);}
        File temp=null;Encryption headers=null;List<AdditionalArchives86.Entry> plan=new ArrayList<>();boolean success=false;KdfBudget budget=new KdfBudget();
        try(RandomAccessFile in=new RandomAccessFile(original,"r")){
            if(!Arrays.equals(bytes(in,8),MAGIC))throw new IOException("Assinatura RAR5 inválida");
            File parent=original.getParentFile();
            if(!ZipExtraction.fits(parent.getUsableSpace(),original.length()))throw new IOException("Espaço insuficiente para RAR5 protegido");
            temp=File.createTempFile("forja-extract-",".rar",parent);
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(temp),65536)){
                out.write(MAGIC);boolean main=false,end=false,protectedArchive=false;int blocks=0;long metadata=0;
                while(in.getFilePointer()<in.length()){
                    AdditionalArchives86.check(stop);
                    if(++blocks>ZipExtraction.MAX_ENTRIES*2+100)throw new IOException("Limite de registros RAR5");
                    byte[] body=block(in,headers==null?null:headers.key);
                    if((metadata+=body.length)>32L*1024*1024)throw new IOException("Limite de metadados RAR5");
                    DataInputStream block=new DataInputStream(new ByteArrayInputStream(body));
                    long type=vint(block),flags=vint(block),extraSize=(flags&1)!=0?vint(block):0,packed=(flags&2)!=0?vint(block):0;
                    if((flags&0x18)!=0||extraSize>block.available()||packed>in.length()-in.getFilePointer())throw new IOException("RAR5 dividido ou inválido");
                    byte[] fields=bytes(block,block.available()-(int)extraSize),extra=bytes(block,(int)extraSize);
                    if(type==4){
                        if(main||headers!=null||packed!=0||extraSize!=0)throw new IOException("Cabeçalho de criptografia RAR5 inválido");
                        headers=encryption(fields,true,password,stop,budget);protectedArchive=true;continue;
                    }
                    if(!main&&type!=1)throw new IOException("Cabeçalho principal RAR5 ausente");
                    if(type==1){
                        if(main||packed!=0||(vint(new DataInputStream(new ByteArrayInputStream(fields)))&1)!=0)throw new IOException("RAR5 multipartes");
                        main=true;emit(out,type,flags,0,fields,extra);
                    }else if(type==2){
                        DataInputStream file=new DataInputStream(new ByteArrayInputStream(fields));
                        long fileFlags=vint(file),size=vint(file),attr=vint(file);boolean directory=(fileFlags&1)!=0;
                        if((fileFlags&8)!=0||plan.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Tamanho ou entradas RAR5 inválidos");
                        long time=(fileFlags&2)!=0?u32(file):-1,crc=(fileFlags&4)!=0?u32(file):-1;
                        long compression=vint(file),os=vint(file),nameLength=vint(file);
                        if(nameLength<1||nameLength>4096||nameLength!=file.available())throw new IOException("Nome RAR5 inválido");
                        byte[] name=bytes(file,(int)nameLength);
                        String path=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(name)).toString().replace('\\','/');
                        // Reject Unix links/special types before stripping any metadata.
                        if(os==1){long kind=attr&0170000;if(kind!=0&&kind!=0100000&&kind!=0040000)throw new IOException("Tipo especial RAR5");}
                        try(Extras records=extras(extra,password,stop,budget)){
                            Encryption crypt=records.crypt;
                            if(crypt!=null){protectedArchive=true;if(directory&&packed!=0)throw new IOException("Pasta cifrada com conteúdo");}
                            if(!directory&&size>0&&crc<0&&records.hash==null)throw new IOException("RAR5 sem integridade verificável");
                            if(crypt!=null&&crc<0&&records.hash==null&&!crypt.checked)throw new IOException("Senha sem verificação");
                            boolean keyed=crypt!=null&&crypt.mac;
                            plan.add(new AdditionalArchives86.Entry(path,directory,size,crc,records.hash,keyed?crypt.key.hash:null));
                            long normalized=packed;
                            if(crypt!=null&&((compression>>>7)&7)==0){
                                if(size>packed||packed-size>15)throw new IOException("Tamanho de dados armazenados RAR5 inválido");
                                normalized=size;
                            }
                            // Compressed encrypted payloads retain block padding; the native decoder must accept the stream
                            // and Java must independently verify the exact unpacked size and authenticated checksum.
                            ByteArrayOutputStream clean=new ByteArrayOutputStream();
                            clean.write(v(keyed?fileFlags&~4L:fileFlags));clean.write(v(size));clean.write(v(attr));
                            if(time>=0)put32(clean,time);if(crc>=0&&!keyed)put32(clean,crc);
                            clean.write(v(compression));clean.write(v(os));clean.write(v(name.length));clean.write(name);
                            emit(out,type,flags,normalized,clean.toByteArray(),(keyed?records.withoutHash:records.kept).toByteArray());
                            transfer(in,out,packed,normalized,crypt,stop);
                        }
                    }else if(type==3){
                        // Service blocks (quick-open/recovery) are not extracted or needed by the decoder.
                        in.seek(in.getFilePointer()+packed);
                    }else if(type==5){
                        if(packed!=0||(vint(new DataInputStream(new ByteArrayInputStream(fields)))&1)!=0)throw new IOException("RAR5 multipartes");
                        emit(out,type,flags,0,fields,extra);end=true;break;
                    }else if((flags&4)!=0){in.seek(in.getFilePointer()+packed);}
                    else throw new IOException("Registro RAR5 não suportado");
                }
                if(!main||!end||!protectedArchive)throw new IOException("RAR5 inválido ou não protegido");
            }
            AdditionalArchives86.validate(plan,null);
            ForjaRar5Import.verifyIndex(temp,plan,stop);
            Prepared prepared=new Prepared(temp,plan,true);temp=null;success=true;return prepared;
        }finally{
            if(headers!=null)headers.close();
            if(!success)for(AdditionalArchives86.Entry e:plan)if(e.mac99!=null)Arrays.fill(e.mac99,(byte)0);
            if(temp!=null&&temp.exists()&&!temp.delete())throw new IOException("Não foi possível limpar RAR5 temporário");
        }
    }
}
