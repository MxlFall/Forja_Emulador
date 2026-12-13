package com.mxlfall.forjaemulador;

import java.io.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Normalize classic RAR4 AES-encrypted headers in a private temporary file.
 * File payloads remain untouched and are checked by the existing Junrar reader and CRC32.
 * This is not a RAR5 decryptor. No password or plaintext header is persisted outside app storage.
 */
final class Rar4Headers98 {
    private static final byte[] MAGIC={0x52,0x61,0x72,0x21,0x1a,0x07,0};
    private static final int ROUNDS=0x40000;
    // Limit repeated header KDF work independently of extracted byte size.
    static final int MAX_ENCRYPTED_HEADERS=2048;
    private static int u16(byte[] b,int i){return (b[i]&255)|((b[i+1]&255)<<8);}
    private static long u32(byte[] b,int i){return (long)u16(b,i)|((long)u16(b,i+2)<<16);}
    private static void checkHeader(byte[] h)throws IOException{
        if(h.length<7||u16(h,5)!=h.length)throw new IOException("Cabeçalho RAR4 inválido");
        CRC32 crc=new CRC32();crc.update(h,2,h.length-2);
        if(u16(h,0)!=(int)(crc.getValue()&65535))throw new IOException("Senha incorreta ou cabeçalho RAR4 corrompido");
    }
    static final class Prepared implements AutoCloseable {
        final File file;final boolean temporary;
        Prepared(File file,boolean temporary){this.file=file;this.temporary=temporary;}
        public void close()throws IOException{
            if(temporary&&file.exists()&&!file.delete())throw new IOException("Não foi possível limpar o RAR temporário");
        }
    }
    static byte[][] derive(char[] password,byte[] salt,BooleanSupplier stop)throws Exception{
        if(password==null||password.length==0||password.length>256||salt.length!=8)throw new IOException("Senha RAR4 necessária ou inválida");
        byte[] raw=new byte[password.length*2+8],iv=new byte[16],key=new byte[16],counter=new byte[3],sum=null;
        boolean success=false;
        try{
            for(int i=0;i<password.length;i++){raw[i*2]=(byte)password[i];raw[i*2+1]=(byte)(password[i]>>>8);}
            System.arraycopy(salt,0,raw,password.length*2,8);
            MessageDigest sha=MessageDigest.getInstance("SHA-1");
            for(int i=0;i<ROUNDS;i++){
                if((i&1023)==0)AdditionalArchives86.check(stop);
                counter[0]=(byte)i;counter[1]=(byte)(i>>>8);counter[2]=(byte)(i>>>16);
                sha.update(raw);sha.update(counter);
                if((i&0x3fff)==0){byte[] partial=((MessageDigest)sha.clone()).digest();iv[i>>>14]=partial[19];Arrays.fill(partial,(byte)0);}
            }
            sum=sha.digest();
            for(int i=0;i<16;i++)key[i]=sum[(i&~3)+3-(i&3)];
            success=true;return new byte[][]{key,iv};
        }finally{
            Arrays.fill(raw,(byte)0);Arrays.fill(counter,(byte)0);if(sum!=null)Arrays.fill(sum,(byte)0);
            if(!success){Arrays.fill(key,(byte)0);Arrays.fill(iv,(byte)0);}
        }
    }
    private static Cipher cipher(byte[][] secret)throws Exception{
        Cipher aes=Cipher.getInstance("AES/CBC/NoPadding");
        aes.init(Cipher.DECRYPT_MODE,new SecretKeySpec(secret[0],"AES"),new IvParameterSpec(secret[1]));
        return aes;
    }
    private static byte[] encryptedHeader(RandomAccessFile in,char[] password,BooleanSupplier stop)throws Exception{
        byte[] salt=new byte[8],first=new byte[16];in.readFully(salt);in.readFully(first);
        byte[][] secret=derive(password,salt,stop);byte[] prefix=null,plain=null;
        try{
            prefix=cipher(secret).doFinal(first);
            int size=u16(prefix,5),padded=(size+15)&~15;
            if(size<7||padded-16>in.length()-in.getFilePointer())throw new IOException("Senha incorreta ou cabeçalho RAR4 inválido");
            byte[] encrypted=new byte[padded];
            System.arraycopy(first,0,encrypted,0,16);in.readFully(encrypted,16,padded-16);
            plain=cipher(secret).doFinal(encrypted);
            byte[] h=Arrays.copyOf(plain,size);checkHeader(h);return h;
        }finally{
            for(byte[] value:secret)Arrays.fill(value,(byte)0);
            if(prefix!=null)Arrays.fill(prefix,(byte)0);if(plain!=null)Arrays.fill(plain,(byte)0);
        }
    }
    static Prepared prepare(File source,char[] password,BooleanSupplier stop)throws Exception{
        File original=source.getCanonicalFile(),temp=null;
        try(RandomAccessFile in=new RandomAccessFile(original,"r")){
            AdditionalArchives86.check(stop);
            byte[] magic=new byte[7];in.readFully(magic);
            if(!Arrays.equals(magic,MAGIC))throw new IOException("Assinatura RAR4 inválida");
            byte[] prefix=new byte[7];in.readFully(prefix);
            int size=u16(prefix,5),flags=u16(prefix,3);
            if((prefix[2]&255)!=0x73||size<13||size-7>in.length()-in.getFilePointer())throw new IOException("Cabeçalho principal RAR4 inválido");
            if((flags&128)==0)return new Prepared(original,false);
            if((flags&1)!=0||(flags&0x200)!=0)throw new IOException("RAR4 dividido ou variante de criptografia não suportada");
            if(password==null||password.length==0)throw new IOException("Senha necessária para abrir RAR4");
            byte[] main=Arrays.copyOf(prefix,size);in.readFully(main,7,size-7);checkHeader(main);
            main[3]&=(byte)~128;CRC32 crc=new CRC32();crc.update(main,2,main.length-2);main[0]=(byte)crc.getValue();main[1]=(byte)(crc.getValue()>>>8);
            File parent=original.getParentFile();
            if(!ZipExtraction.fits(parent.getUsableSpace(),original.length()))throw new IOException("Espaço insuficiente para preparar RAR4 protegido");
            temp=File.createTempFile("forja-extract-",".rar",parent);
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(temp),65536)){
                out.write(magic);out.write(main);
                int records=0;long metadata=0;boolean end=false;byte[] buffer=new byte[65536];
                while(in.getFilePointer()<in.length()){
                    AdditionalArchives86.check(stop);
                    if(++records>MAX_ENCRYPTED_HEADERS)throw new IOException("Limite de registros RAR4");
                    byte[] h=encryptedHeader(in,password,stop);
                    if((metadata+=h.length)>16L*1024*1024)throw new IOException("Limite de metadados RAR4");
                    int type=h[2]&255,fl=u16(h,3);
                    if(type==0x73||type<0x75&&type!=0x74||type>0x7b)throw new IOException("Registro RAR4 inválido");
                    long packed=0;
                    if((fl&0x8000)!=0||type==0x74||type==0x7a){
                        if(h.length<11)throw new IOException("Registro RAR4 incompleto");
                        packed=u32(h,7);
                    }
                    if(type==0x74||type==0x7a){
                        if(h.length<32||(fl&3)!=0)throw new IOException("RAR4 dividido");
                        if((fl&0x100)!=0){
                            if(h.length<40||u32(h,32)>0x7fffffffL)throw new IOException("Tamanho RAR4 inválido");
                            packed|=u32(h,32)<<32;
                        }
                    }
                    if(packed>in.length()-in.getFilePointer())throw new IOException("Dados RAR4 incompletos");
                    out.write(h);
                    while(packed>0){
                        AdditionalArchives86.check(stop);
                        int n=(int)Math.min(buffer.length,packed);in.readFully(buffer,0,n);out.write(buffer,0,n);packed-=n;
                    }
                    if(type==0x7b){end=true;break;}
                }
                if(!end)throw new IOException("RAR4 sem final válido");
            }
            AdditionalArchives86.preflight(temp.getCanonicalFile(),stop);
            Prepared result=new Prepared(temp,true);temp=null;return result;
        }finally{if(temp!=null&&temp.exists()&&!temp.delete())throw new IOException("Não foi possível limpar RAR4 temporário");}
    }
}
