package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.apache.commons.compress.archivers.sevenz.*;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.EncryptionMethod;

public final class ArchiveIntegration88 {
    static final String MEMBER="Game/game.bin";
    static final char[] PASSWORD="forja-fixture-88".toCharArray();
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void checkArchive(File root,File archive,String format,char[] password,byte[] payload)throws Exception{
        List<AdditionalArchives86.Entry> entries=AdditionalArchives86.inspect(archive,format,password,()->false);
        check(entries.stream().anyMatch(e->e.path.equals(MEMBER)&&e.size==payload.length),"Index "+archive);
        File dest=new File(root,"extracted-"+UUID.randomUUID());
        ZipExtraction.Result result=AdditionalArchives86.extractPrivate(archive,format,dest,MEMBER,password,()->false,(done,total)->{check(done>=0&&done<=total,"Progress");});
        check(result.bytes==payload.length&&result.files==1,"Totals "+archive);
        check(Arrays.equals(payload,Files.readAllBytes(new File(dest,MEMBER).toPath())),"Payload "+archive);
        check(archive.isFile(),"Original preserved");
        String hash=ZipExtraction.treeDigest83(dest,()->false);
        ZipExtraction.Result measured=ZipExtraction.measure(dest,()->false);
        check(ZipExtraction.matchesCopy94(dest,measured,result.bytes,result.files,hash,()->false),"Verified private copy");
        check(!ZipExtraction.matchesCopy94(dest,measured,result.bytes,result.files,"",()->false),"Missing hash");
        check(!ZipExtraction.matchesCopy94(dest,measured,result.bytes+1,result.files,hash,()->false),"Wrong bytes");
        check(!ZipExtraction.matchesCopy94(dest,measured,result.bytes,result.files+1,hash,()->false),"Wrong file count");
        check(!ZipExtraction.matchesCopy94(dest,measured,result.bytes,result.files,hash,()->true),"Cancelled verification");
        byte[] changed=payload.clone();changed[0]^=1;
        Files.write(new File(dest,MEMBER).toPath(),changed);
        check(!ZipExtraction.matchesCopy94(dest,measured,result.bytes,result.files,hash,()->false),"Same-size corruption");
        Files.write(new File(dest,MEMBER).toPath(),new byte[]{1});
        check(!hash.equals(ZipExtraction.treeDigest83(dest,()->false)),"Tree digest detects modification");
        ZipExtraction.remove(dest);
        System.out.println("Verified "+archive.getName());
    }
    static void reject(File root,File archive,String format,char[] password,String member,boolean cancel)throws Exception{
        File dest=new File(root,"reject-"+UUID.randomUUID());
        try{AdditionalArchives86.extractPrivate(archive,format,dest,member,password,()->cancel,(done,total)->{});throw new AssertionError("Invalid extraction accepted: "+archive);}
        catch(Exception expected){check(!dest.exists(),"Partial extraction removed");check(archive.exists(),"Original preserved");}
    }
    static void createZip(File root,String name,EncryptionMethod method,byte[] payload)throws Exception{
        try(net.lingala.zip4j.ZipFile z=new net.lingala.zip4j.ZipFile(new File(root,name),PASSWORD)){
            ZipParameters params=new ZipParameters();params.setFileNameInZip(MEMBER);params.setEncryptFiles(true);params.setEncryptionMethod(method);
            z.addStream(new ByteArrayInputStream(payload),params);
        }
    }
    static void checkLarge(File archive)throws Exception{
        final long size=3L*1024*1024*1024;final long[] count={0};
        ZipExtraction.PublicSink85 sink=new ZipExtraction.PublicSink85(){
            public void directory(String path){}
            public OutputStream open(String path){return new OutputStream(){public void write(int b){if(b!=0)throw new AssertionError();count[0]++;}public void write(byte[] b,int off,int n){count[0]+=n;}};}
            public InputStream read(String path){return new InputStream(){long remaining=size;public int read(){if(remaining==0)return -1;remaining--;return 0;}public int read(byte[] b,int off,int len){if(remaining==0)return -1;int n=(int)Math.min(remaining,len);Arrays.fill(b,off,off+n,(byte)0);remaining-=n;return n;}};}
        };
        ZipExtraction.Result result=AdditionalArchives86.extract(archive,"zip",MEMBER,null,()->false,(done,total)->check(total==size&&done<=size,"Large progress"),sink);
        check(result.bytes==size&&count[0]==size&&result.files==1,"3 GiB stream");
        System.out.println("3 GiB ZIP stream verified");
    }
    public static void main(String[] args)throws Exception{
        String publicToken="12345678-1234-1234-1234-123456789abc";
        for(String prefix:new String[]{"Extracao-","Exportacao-"})check(ZipExtraction.publicStage95(prefix+publicToken).equals(prefix+publicToken+".partial"),"Public staging name");
        for(String invalid:new String[]{"../"+publicToken,"Jogo-"+publicToken,"Extracao-"+publicToken+".partial","Extracao-123"}){
            try{ZipExtraction.publicStage95(invalid);throw new AssertionError("Unsafe public staging name accepted");}catch(IOException expected){}
        }
        check(ZipExtraction.isPublicCopy95("Extracao-"+publicToken),"Final public folder");
        check(ZipExtraction.isPublicCopy95("Exportacao-"+publicToken+".partial"),"Partial public folder");
        check(!ZipExtraction.isPublicCopy95("../Extracao-"+publicToken),"Invalid public folder");
        check(!ZipExtraction.isPublicCopy95("Extracao-"+publicToken+".partial.partial"),"Invalid partial suffix");
        String hash96="a".repeat(64);
        check(ZipExtraction.publicMatches96(hash96,4,1,hash96,4,1),"Public record matches");
        check(!ZipExtraction.publicMatches96(hash96,4,1,"b".repeat(64),4,1),"Public content changed");
        check(!ZipExtraction.publicMatches96(hash96,4,1,hash96,5,1),"Public byte count changed");
        check(!ZipExtraction.publicMatches96(hash96,4,1,hash96,4,2),"Public file count changed");
        check(!ZipExtraction.publicMatches96("",4,1,"",4,1),"Unverified public record");
        File root=new File(args[0]);
        for(int size:new int[]{0,1,63,64,65,511,512,513,4097,65537}){
            byte[] input=new byte[size];for(int i=0;i<size;i++)input[i]=(byte)(i%251);
            byte[] expected=Files.readAllBytes(new File(root,"blake-"+size+".bin").toPath());
            for(int chunk:new int[]{1,63,64,513,65536}){
                Blake2sp97 digest=new Blake2sp97();
                for(int at=0;at<size;at+=chunk)digest.update(input,at,Math.min(chunk,size-at));
                check(Arrays.equals(expected,digest.finish()),"BLAKE2sp independent vector "+size+"/"+chunk);
            }
        }byte[] payload=Files.readAllBytes(new File(root,"payload.bin").toPath());
        for(String name:new String[]{"rar4.rar","rar5.rar","zip64.zip","plain.zip"})checkArchive(root,new File(root,name),name.endsWith(".rar")?"rar":"zip",null,payload);
        byte[][] key98=Rar4Headers98.derive(PASSWORD,"12345678".getBytes(java.nio.charset.StandardCharsets.US_ASCII),()->false);
        byte[] keyFixture=Files.readAllBytes(new File(root,"rar4-key.bin").toPath());
        check(Arrays.equals(Arrays.copyOfRange(keyFixture,0,16),key98[0])&&Arrays.equals(Arrays.copyOfRange(keyFixture,16,32),key98[1]),"RAR4 independent KDF");
        for(String name:new String[]{"rar4-secret-data.rar","rar4-secret-headers.rar"}){
            File secret=new File(root,name);
            checkArchive(root,secret,"rar",PASSWORD,payload);
            reject(root,secret,"rar","wrong".toCharArray(),MEMBER,false);
            reject(root,secret,"rar",null,MEMBER,false);
            reject(root,secret,"rar",PASSWORD,MEMBER,true);
        }
        reject(root,new File(root,"rar4-secret-truncated.rar"),"rar",PASSWORD,MEMBER,false);
        try(java.util.stream.Stream<Path> files=Files.list(root.toPath())){check(files.noneMatch(x->x.getFileName().toString().startsWith("forja-extract-")),"RAR4 temporary cleanup");}
        Rar5Protection99.KdfBudget budget100=new Rar5Protection99.KdfBudget(2*((1<<10)+32));
        budget100.charge(10);budget100.charge(10);
        try{budget100.charge(0);throw new AssertionError("KDF cumulative budget exceeded");}catch(IOException expected){}
        try{new Rar5Protection99.KdfBudget().charge(21);throw new AssertionError("KDF exponent exceeded");}catch(IOException expected){}
        try(Rar5Protection99.Key key99=Rar5Protection99.derive(PASSWORD,"0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.US_ASCII),10,()->false)){
            byte[] vector=Files.readAllBytes(new File(root,"rar5-key.bin").toPath());
            check(Arrays.equals(Arrays.copyOfRange(vector,0,32),key99.aes)&&Arrays.equals(Arrays.copyOfRange(vector,32,64),key99.hash)&&Arrays.equals(Arrays.copyOfRange(vector,64,72),key99.check),"RAR5 independent PBKDF2 vector");
        }
        for(String name:new String[]{"rar5-secret-data.rar","rar5-secret-headers.rar","rar5-secret-header-only.rar"}){
            File secret=new File(root,name);checkArchive(root,secret,"rar",PASSWORD,payload);
            reject(root,secret,"rar","wrong".toCharArray(),MEMBER,false);
            reject(root,secret,"rar",null,MEMBER,false);reject(root,secret,"rar",PASSWORD,MEMBER,true);
        }
        for(String name:new String[]{"rar5-secret-corrupt.rar","rar5-secret-truncated.rar"})reject(root,new File(root,name),"rar",PASSWORD,MEMBER,false);
        checkArchive(root,new File(root,"rar5.rar"),"rar",PASSWORD,payload);
        try(java.util.stream.Stream<Path> files=Files.list(root.toPath())){check(files.noneMatch(x->x.getFileName().toString().startsWith("forja-extract-")),"RAR5 temporary cleanup");}
        checkArchive(root,new File(root,"rar5-blake.rar"),"rar",null,payload);
        reject(root,new File(root,"rar5-blake-bad.rar"),"rar",null,MEMBER,false);
        for(String name:new String[]{"rar4-crc.rar","rar5-crc.rar","rar5-header.rar","rar5-no-crc.rar"})reject(root,new File(root,name),"rar",null,MEMBER,false);
        for(String name:new String[]{"rar4-header.rar","rar4-encrypted-header.rar","rar5-encrypted-header.rar","rar5-encrypted-data.rar","rar5-redirect.rar","rar5-invalid-extra.rar","rar5-empty-extra-record.rar"}){
            File f=new File(root,name);
            try{AdditionalArchives86.inspect(f,"rar",null,()->false);throw new AssertionError("Invalid index accepted: "+name);}
            catch(IOException expected){}
            reject(root,f,"rar",null,MEMBER,false);
        }
        // A bounded unknown extra is not interpreted as a special file by the preflight parser.
        check(ForjaRar5Import.headers(new File(root,"rar5-unknown-extra.rar"),()->false).size()==1,"Unknown bounded extra");
        for(String name:new String[]{"disk","local-offset","packed-size","method","flags","name","local-signature","empty-name","overlap"}){
            File f=new File(root,"zip-"+name+".zip");
            try{ZipMetadata88.check(f);throw new AssertionError("Invalid ZIP metadata accepted: "+name);}
            catch(IOException expected){}
            reject(root,f,"zip",null,MEMBER,false);
        }
        File seven=new File(root,"plain.7z");
        try(SevenZOutputFile out=new SevenZOutputFile(seven)){
            SevenZArchiveEntry e=new SevenZArchiveEntry();e.setName(MEMBER);e.setSize(payload.length);out.putArchiveEntry(e);out.write(payload);out.closeArchiveEntry();out.finish();
        }
        checkArchive(root,seven,"7z",null,payload);
        for(EncryptionMethod m:new EncryptionMethod[]{EncryptionMethod.AES,EncryptionMethod.ZIP_STANDARD}){
            String name=m.name()+".zip";createZip(root,name,m,payload);File zip=new File(root,name);
            checkArchive(root,zip,"zip",PASSWORD,payload);
            reject(root,zip,"zip","wrong".toCharArray(),MEMBER,false);
            reject(root,zip,"zip",null,MEMBER,false);
        }
        File secret7z=new File(root,"protected.7z");
        if(secret7z.isFile()){checkArchive(root,secret7z,"7z",PASSWORD,payload);reject(root,secret7z,"7z","wrong".toCharArray(),MEMBER,false);}
        else System.out.println("Encrypted 7z fixture unavailable; not tested.");
        for(String name:new String[]{"rar4.rar","rar5.rar","zip64.zip","plain.7z"}){
            File f=new File(root,name);String fmt=AdditionalArchives86.format(name);
            reject(root,f,fmt,null,"missing.bin",false);reject(root,f,fmt,null,MEMBER,true);
        }
        File outside=new File(root,"outside");Files.createDirectories(outside.toPath());Files.write(new File(outside,"keep").toPath(),payload);
        File partial=new File(root,"partial");Files.createDirectories(partial.toPath());Files.createSymbolicLink(new File(partial,"link").toPath(),outside.toPath());
        ZipExtraction.remove(partial);check(new File(outside,"keep").isFile(),"Cleanup must not follow symlinks");
        check(ZipExtraction.fits(5L<<30,4L<<30),"Long space arithmetic");
        check(!ZipExtraction.fits(3L<<30,4L<<30),"Insufficient space");
        File large=new File(root,"large.zip");if(large.isFile())checkLarge(large);
        File cache=new File(root,"cache89");Files.createDirectories(cache.toPath());
        File stale=new File(cache,"forja-index-123.zip"),recent=new File(cache,"forja-extract-456.rar"),backup=new File(cache,"backup.zip");
        for(File x:new File[]{stale,recent,backup})Files.write(x.toPath(),payload);
        long now=System.currentTimeMillis();check(stale.setLastModified(now-2*StorageMaintenance89.DAY),"Set stale");
        check(backup.setLastModified(now-2*StorageMaintenance89.DAY),"Set backup time");
        StorageMaintenance89.Result dry=StorageMaintenance89.run(cache,true,now,false,()->false);
        check(dry.count==1&&dry.bytes==payload.length&&stale.exists(),"Preview cleanup");
        StorageMaintenance89.Result cleaned=StorageMaintenance89.run(cache,true,now,true,()->false);
        check(cleaned.removed==1&&!stale.exists()&&recent.exists()&&backup.exists(),"Only old Forja temporary removed");
        File expired=new File(cache,"vn-ui-"+java.util.UUID.randomUUID());
        File active=new File(cache,"vn-ui-"+java.util.UUID.randomUUID());
        File unknown=new File(cache,"vn-ui-"+java.util.UUID.randomUUID());
        long oldTime=now-2*StorageMaintenance89.DAY;
        for(File folder:new File[]{expired,active,unknown}){
            Files.createDirectories(folder.toPath());
            File data=new File(folder,folder==unknown?"original.save":"slot-7.png");
            Files.write(data.toPath(),payload);
            if(folder!=active)check(data.setLastModified(oldTime),"Set UI data age");
            check(folder.setLastModified(oldTime),"Set UI session age");
        }
        check(StorageMaintenance89.run(cache,true,now,false,()->false).count==1&&expired.isDirectory(),"Preview stale UI");
        check(StorageMaintenance89.run(cache,true,now,true,()->false).removed==1&&!expired.exists()
            &&new File(active,"slot-7.png").isFile()&&new File(unknown,"original.save").isFile(),"Only obsolete bridge thumbnails");
        File copies=new File(root,"copies89");Files.createDirectories(copies.toPath());
        String token="game-12345678-1234-1234-1234-123456789abc";
        File completed=new File(copies,token),pending=new File(copies,token+".partial");
        Files.createDirectories(completed.toPath());Files.createDirectories(pending.toPath());
        Files.write(new File(completed,"game.bin").toPath(),payload);
        Files.write(new File(pending,"game.bin").toPath(),payload);
        check(completed.setLastModified(oldTime)&&pending.setLastModified(oldTime)&&new File(pending,"game.bin").setLastModified(oldTime),"Set copy dates");
        File writing=new File(copies,"game-12345678-1234-1234-1234-123456789abd.partial");
        File misleading=new File(cache,"forja-index-789.zip");
        Files.createDirectories(writing.toPath());Files.createDirectories(misleading.toPath());
        Files.write(new File(writing,"new.bin").toPath(),payload);
        Files.write(new File(misleading,"keep").toPath(),payload);
        check(writing.setLastModified(oldTime)&&misleading.setLastModified(oldTime)&&new File(misleading,"keep").setLastModified(oldTime),"Set misleading age");
        check(StorageMaintenance89.run(cache,true,now,true,()->false).removed==0&&new File(misleading,"keep").isFile(),"Preserve unexpected directory under archive name");
        StorageMaintenance89.Result cleanCopies=StorageMaintenance89.run(copies,false,now,true,()->false);
        check(cleanCopies.removed==1&&completed.exists()&&!pending.exists()&&new File(writing,"new.bin").isFile(),"Preserve finalized copies and recent children");
        // The bridge stage accepts a backup larger than the former 8 MiB cap, in bounded blocks.
        byte[] prefix="{\"format\":\"forja-backup\",\"version\":2,\"padding\":\"".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int backupLength=9*1024*1024;
        try(BackupTransfer90 transfer=new BackupTransfer90(root,backupLength)){
            long offset=0;
            while(offset<backupLength){
                byte[] block=new byte[(int)Math.min(BackupTransfer90.BLOCK,backupLength-offset)];
                Arrays.fill(block,(byte)'a');
                if(offset==0)System.arraycopy(prefix,0,block,0,prefix.length);
                if(offset+block.length==backupLength){block[block.length-2]='"';block[block.length-1]='}';}
                transfer.append(offset,Base64.getEncoder().encodeToString(block));offset+=block.length;
            }
            transfer.verify();check(transfer.file.length()==backupLength,"Large backup stage");
            check(Base64.getDecoder().decode(BackupTransfer90.block(transfer.file,0)).length==BackupTransfer90.BLOCK,"Bounded read");
            try{transfer.append(0,"YQ==");throw new AssertionError("Duplicate block accepted");}catch(IOException expected){}
        }
        try(BackupTransfer90 truncated=new BackupTransfer90(root,100)){
            truncated.append(0,"YQ==");
            try{truncated.verify();throw new AssertionError("Incomplete backup accepted");}catch(IOException expected){}
        }
        System.out.println("Archive, storage and chunked backup integration checks complete.");
    }
}
