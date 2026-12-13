package com.mxlfall.forjaemulador;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;

/** Bounded ZIP extraction into a new, app-owned staging directory. No archive entry is executed. */
final class ZipExtraction {
    static final long MAX_BYTES=Long.MAX_VALUE;
    static final long SPACE_RESERVE=64L*1024*1024;
    static boolean fits(long available,long bytes){return bytes>=0&&available>=SPACE_RESERVE&&bytes<=available-SPACE_RESERVE;}
    static final int MAX_ENTRIES=12000;
    static boolean isPublicCopy95(String name){
        return name!=null&&name.matches("(Extracao|Exportacao)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(\\.partial)?");
    }
    static String publicStage95(String name)throws IOException{
        if(name==null||!name.matches("(Extracao|Exportacao)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IOException("Identificador de pasta pública inválido");
        return name+".partial";
    }
    static final class Result {
        final long bytes; final int files;
        Result(long bytes,int files){this.bytes=bytes;this.files=files;}
    }
    static String path(String raw,boolean directory) throws IOException {
        String name=raw;
        if(directory&&name.endsWith("/"))name=name.substring(0,name.length()-1);
        if(name.isEmpty()||name.length()>1024||name.indexOf('\\')>=0)throw new IOException("Caminho inválido");
        String[] parts=name.split("/",-1);
        if(parts.length>40)throw new IOException("Caminho muito profundo");
        for(String part:parts){
            if(part.isEmpty()||part.length()>120||".".equals(part)||"..".equals(part)||!part.equals(part.trim()))throw new IOException("Caminho inválido");
            for(int i=0;i<part.length();i++)if(part.charAt(i)<32||"<>:\"|?*".indexOf(part.charAt(i))>=0)throw new IOException("Caminho inválido");
        }
        return name;
    }
    interface Progress { void update(long written,long total); }
    static Result extract(File archive,File root,String member,BooleanSupplier cancelled) throws IOException {
        return extract(archive,root,member,cancelled,(written,total)->{});
    }
    static Result extract(File archive,File root,String member,BooleanSupplier cancelled,Progress progress) throws IOException {
        if(root.exists())throw new IOException("Destino já existe");
        String target=path(member,false);
        if(!root.mkdir())throw new IOException("Não foi possível criar área temporária");
        boolean success=false;
        try(ZipFile zip=new ZipFile(archive)){
            Plan85 plan=plan85(zip,target,cancelled);List<ZipEntry> entries=plan.entries;long total=plan.total;
            if(!fits(root.getUsableSpace(),total))throw new IOException("Espaço insuficiente");
            byte[] buffer=new byte[65536];long written=0,nextSpaceCheck=0;int files=0;
            progress.update(0,total);
            for(ZipEntry entry:entries){
                if(cancelled.getAsBoolean())throw new IOException("Extração interrompida");
                File dest=new File(root,path(entry.getName(),entry.isDirectory()));
                if(!dest.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("Destino inválido");
                if(entry.isDirectory()){
                    if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Não foi possível criar pasta");
                    continue;
                }
                File parent=dest.getParentFile();
                if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Não foi possível criar pasta");
                if(!dest.createNewFile())throw new IOException("Arquivo existente");
                CRC32 crc=new CRC32();long count=0;
                try(InputStream in=zip.getInputStream(entry);OutputStream out=new FileOutputStream(dest)){
                    int n;
                    while((n=in.read(buffer))!=-1){
                        if(cancelled.getAsBoolean()||n>entry.getSize()-count||n>MAX_BYTES-written)throw new IOException("Limite de extração");
                        if(written>=nextSpaceCheck){if(!fits(root.getUsableSpace(),total-written))throw new IOException("Espaço insuficiente");nextSpaceCheck=written+8L*1024*1024;}
                        out.write(buffer,0,n);crc.update(buffer,0,n);count+=n;written+=n;progress.update(written,total);
                    }
                }
                if(count!=entry.getSize()||crc.getValue()!=entry.getCrc())throw new IOException("Falha de integridade CRC");
                files++;
            }
            if(cancelled.getAsBoolean())throw new IOException("Extração interrompida");
            success=true;return new Result(written,files);
        } finally {if(!success)remove(root);}
    }
    private static final class Plan85 {
        final List<ZipEntry> entries;final long total;
        Plan85(List<ZipEntry> entries,long total){this.entries=entries;this.total=total;}
    }
    private static Plan85 plan85(ZipFile zip,String target,BooleanSupplier cancelled) throws IOException {
            List<ZipEntry> entries=new ArrayList<>();
            Map<String,String> spelling=new HashMap<>();
            Map<String,Boolean> types=new HashMap<>();
            Set<String> explicit=new HashSet<>();
            long total=0;boolean found=false;
            Enumeration<? extends ZipEntry> all=zip.entries();
            while(all.hasMoreElements()){
                if(cancelled.getAsBoolean()||entries.size()>=MAX_ENTRIES)throw new IOException("Limite de entradas");
                ZipEntry entry=all.nextElement();
                String name=path(entry.getName(),entry.isDirectory());
                String[] parts=name.split("/");
                String prefix="";
                for(int i=0;i<parts.length;i++){
                    prefix+=(i==0?"":"/")+parts[i];
                    String key=prefix.toLowerCase(Locale.ROOT);
                    boolean directory=i<parts.length-1||entry.isDirectory();
                    String previous=spelling.putIfAbsent(key,prefix);
                    Boolean old=types.putIfAbsent(key,directory);
                    if(types.size()>MAX_ENTRIES*4)throw new IOException("Limite de diretórios implícitos");
                    if(previous!=null&&!previous.equals(prefix)||old!=null&&old!=directory)throw new IOException("Conflito de caminhos");
                }
                if(!explicit.add(name.toLowerCase(Locale.ROOT)))throw new IOException("Entrada duplicada");
                if(!entry.isDirectory()){
                    long size=entry.getSize();
                    if(size<0||size>MAX_BYTES-total||entry.getCrc()<0)throw new IOException("Limite de extração");
                    if(entry.getMethod()!=ZipEntry.STORED&&entry.getMethod()!=ZipEntry.DEFLATED)throw new IOException("Método não suportado");
                    total+=size;found|=name.equals(target);
                }
                entries.add(entry);
            }
            if(!found)throw new IOException("Entrada do jogo não encontrada");

        return new Plan85(entries,total);
    }
    interface PublicSink85 {
        void directory(String path) throws Exception;
        OutputStream open(String path) throws Exception;
        InputStream read(String path) throws Exception;
    }
    static Result extractPublic85(File archive,String member,BooleanSupplier cancelled,Progress progress,PublicSink85 sink) throws Exception {
        try(ZipFile zip=new ZipFile(archive)){
            Plan85 plan=plan85(zip,path(member,false),cancelled);
            long written=0;int files=0;byte[] buffer=new byte[65536];progress.update(0,plan.total);
            for(ZipEntry entry:plan.entries){
                if(cancelled.getAsBoolean())throw new IOException("Extração interrompida");
                String name=path(entry.getName(),entry.isDirectory());
                if(entry.isDirectory()){sink.directory(name);continue;}
                CRC32 crc=new CRC32();long count=0;
                java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
                try(InputStream in=zip.getInputStream(entry);OutputStream out=sink.open(name)){
                    if(out==null)throw new IOException("Destino indisponível");int n;
                    while((n=in.read(buffer))!=-1){
                        if(cancelled.getAsBoolean()||n>entry.getSize()-count||n>plan.total-written)throw new IOException("Limite de extração");
                        out.write(buffer,0,n);crc.update(buffer,0,n);digest.update(buffer,0,n);count+=n;written+=n;progress.update(written,plan.total);
                    }
                }
                if(count!=entry.getSize()||crc.getValue()!=entry.getCrc())throw new IOException("Falha CRC");
                try(InputStream in=sink.read(name)){
                    if(in==null||!hex83(digest.digest()).equals(digest83(in,cancelled)))throw new IOException("Gravação incompleta");
                }
                files++;
            }
            if(cancelled.getAsBoolean())throw new IOException("Extração interrompida");
            return new Result(written,files);
        }
    }
    static File copyRoot(File parent,String token) throws IOException {
        if(token==null||!token.matches("game-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IOException("Identificador inválido");
        File root=new File(parent,token);
        if(!root.getCanonicalFile().equals(new File(parent.getCanonicalFile(),token)))throw new IOException("Destino inválido");
        return root;
    }
    static boolean hasEntry(File root,String member) throws IOException {
        File target=new File(root,path(member,false));
        return target.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator)&&target.isFile();
    }
    static Result measure(File root,BooleanSupplier cancelled) throws IOException {
        ArrayDeque<File> queue=new ArrayDeque<>();
        queue.add(root);int entries=0,files=0;long bytes=0;
        String prefix=root.getCanonicalPath()+File.separator;
        while(!queue.isEmpty()){
            File f=queue.removeFirst();
            if(cancelled.getAsBoolean()||++entries>MAX_ENTRIES*4)throw new IOException("Limite de verificação");
            if(java.nio.file.Files.isSymbolicLink(f.toPath())||!f.equals(root)&&!f.getCanonicalPath().startsWith(prefix))throw new IOException("Caminho inválido");
            if(f.isDirectory()){
                File[] children=f.listFiles();if(children==null)throw new IOException("Pasta inacessível");
                for(File child:children){if(queue.size()>=MAX_ENTRIES*4)throw new IOException("Limite de verificação");queue.add(child);}
            }else if(f.isFile()){
                long size=f.length();if(size>MAX_BYTES-bytes)throw new IOException("Limite de verificação");
                bytes+=size;files++;
            }else throw new IOException("Arquivo indisponível");
        }
        return new Result(bytes,files);
    }
    static String hex83(byte[] bytes){
        StringBuilder hex=new StringBuilder(bytes.length*2);
        for(byte b:bytes)hex.append(String.format(Locale.ROOT,"%02x",b&255));
        return hex.toString();
    }
    static String digest83(InputStream in,BooleanSupplier cancelled) throws Exception {
        java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[65536];int n;
        while((n=in.read(buffer))!=-1){if(cancelled.getAsBoolean())throw new IOException("Verificação interrompida");digest.update(buffer,0,n);}
        return hex83(digest.digest());
    }
    static boolean matchesCopy94(File root,Result measured,long bytes,int files,String expected,BooleanSupplier cancelled)throws Exception{
        if(cancelled.getAsBoolean()||measured.bytes!=bytes||measured.files!=files||expected==null||!expected.matches("[0-9a-f]{64}"))return false;
        return expected.equals(treeDigest83(root,cancelled))&&!cancelled.getAsBoolean();
    }
    static void digestNode96(java.security.MessageDigest digest,String path,boolean directory){
        byte[] key=path.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        digest.update(java.nio.ByteBuffer.allocate(4).putInt(key.length).array());digest.update(key);
        digest.update((byte)(directory?0:1));
    }
    static boolean publicMatches96(String expected,long bytes,int files,String actual,long actualBytes,int actualFiles){
        return expected!=null&&expected.matches("[0-9a-f]{64}")&&expected.equals(actual)&&bytes>=0&&bytes==actualBytes&&files>=0&&files==actualFiles;
    }
    static String treeDigest83(File root,BooleanSupplier cancelled) throws Exception {
        java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
        if(!root.isDirectory()||java.nio.file.Files.isSymbolicLink(root.toPath()))throw new IOException("Raiz inválida");
        root=root.getCanonicalFile();
        ArrayDeque<File> queue=new ArrayDeque<>();queue.add(root);int entries=0;
        while(!queue.isEmpty()){
            File f=queue.removeFirst();
            if(cancelled.getAsBoolean()||++entries>MAX_ENTRIES*4||!f.getCanonicalFile().equals(f.getAbsoluteFile()))throw new IOException("Cópia alterada");
            String name=f.equals(root)?"":f.getPath().substring(root.getPath().length()+1);
            digestNode96(digest,name,f.isDirectory());
            if(f.isDirectory()){
                File[] children=f.listFiles();if(children==null)throw new IOException("Pasta indisponível");
                Arrays.sort(children,Comparator.comparing(File::getName));
                for(File child:children){if(queue.size()>=MAX_ENTRIES*4)throw new IOException("Limite de entradas");queue.add(child);}
            }else if(f.isFile()){
                try(InputStream in=new FileInputStream(f)){digest.update(digest83(in,cancelled).getBytes(java.nio.charset.StandardCharsets.US_ASCII));}
            }else throw new IOException("Arquivo indisponível");
        }
        return hex83(digest.digest());
    }
    static void remove(File root){
        if(!java.nio.file.Files.isSymbolicLink(root.toPath())&&root.isDirectory()){
            File[] children=root.listFiles();
            if(children!=null)for(File child:children)remove(child);
        }
        if((root.exists()||java.nio.file.Files.isSymbolicLink(root.toPath()))&&!root.delete())throw new IllegalStateException("Não foi possível remover área temporária");
    }
}
