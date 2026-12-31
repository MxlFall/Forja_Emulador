package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Bounded, deterministic walk. No symlinks, aliases to other directories or special files. */
final class GameTree106 {
    static final String DATA="- Dados dos Jogos";
    final File root;
    final List<File> items=new ArrayList<>();
    long size;
    final BooleanSupplier stop;
    private final Set<Object> visited=new HashSet<>();
    GameTree106(File root,BooleanSupplier stop)throws IOException{
        this.root=root;this.stop=stop;visit(root,0);
    }
    private void visit(File f,int level)throws IOException{
        check(stop);
        if(level>64||items.size()>100000||!LocalGameDiscovery121.safe(f))throw new IOException("Estrutura indisponível");
        java.nio.file.attribute.BasicFileAttributes st=Files.readAttributes(f.toPath(),java.nio.file.attribute.BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(st.fileKey()!=null&&!visited.add(st.fileKey()))throw new IOException("Vínculo duplicado");
        items.add(f);
        if(st.isDirectory()){
            File[] children=f.listFiles();
            if(children==null||children.length>100000)throw new IOException("Pasta inacessível");
            Arrays.sort(children,Comparator.comparing(File::getName));
            for(File child:children)visit(child,level+1);
        }else if(st.isRegularFile())size=Math.addExact(size,st.size());
        else throw new IOException("Tipo de arquivo inseguro");
    }
    static void check(BooleanSupplier cancel)throws IOException{
        if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
    }
    static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new AssertionError(e);}}
    static String hex(byte[] data){return ZipExtraction.hex83(data);}
    static String key(String s){return hex(digest().digest(s.getBytes(UTF_8)));}
    static String sha(File source,BooleanSupplier stop)throws IOException{
        MessageDigest md=digest();
        try(InputStream in=new BufferedInputStream(new FileInputStream(source))){
            transfer(in,new DigestOutputStream(NULL,md),stop,null,0,0);
        }
        return hex(md.digest());
    }
    static final OutputStream NULL=new OutputStream(){public void write(int b){}public void write(byte[] b,int off,int len){}};
    String relative(File f){return root.equals(f)?"":f.getPath().substring(root.getPath().length()+1);}
    // Same membership rule for identity and cache invalidation.
    boolean identityMember(File file){
        if(!file.isFile())return false;
        if(root.equals(file))return true;
        String rel=relative(file);
        return !(rel.matches("(?i)(.*/)?(saves?|cache|logs?)/.*|(.*/)?save[0-9]+\\.(rxdata|rvdata2?)|.*\\.(sav|rpgsave|rmmzsave|log)|(.*/)?(traceback|log|errors)\\.txt"));
    }
    // The secondary checksum is solely for the public No-Intro title index.
    // Feed both digests from one read. Only SHA-256 is used for the vault.
    String titleKey112;
    String identity(String sys)throws IOException{
        if(root.isFile()){
            if("ps1".equals(sys)||Classic158.disc(sys,root)){
                Cartridge105.Discs discs=new Cartridge105.Discs(root,null,stop);
                discs.keepCue=Classic158.disc(sys);discs.floppies="x68".equals(sys);
                discs.add(root.getCanonicalFile(),0);
                return discs.hash();
            }
            if(!Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(sys))return sha(root,stop);
            MessageDigest md=digest(),title;
            try{title=MessageDigest.getInstance("SHA-1");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
            try(InputStream in=new BufferedInputStream(new FileInputStream(root)){
                @Override public int read(byte[] b,int off,int n)throws IOException{check(stop);return super.read(b,off,n);}
            }){
                if("n64".equals(sys)){
                    Cartridge105.normalize64(in,new DigestOutputStream(new DigestOutputStream(NULL,title),md));
                }else{
                    int skip="snes".equals(sys)&&size%1024==512?512:0;
                    byte[] block=new byte[65536];int n;
                    while((n=in.read(block))!=-1){
                        md.update(block,0,n);
                        int header=Math.min(n,skip);
                        title.update(block,header,n-header);skip-=header;
                    }
                }
            }
            titleKey112=hex(title.digest());
            return hex(md.digest());
        }
        MessageDigest md=digest();
        for(File file:items)if(identityMember(file)){
            String rel=relative(file);
            md.update(rel.getBytes(UTF_8));md.update((byte)0);md.update(sha(file,stop).getBytes(UTF_8));
        }
        return hex(md.digest());
    }
    static long transfer(InputStream in,OutputStream out,BooleanSupplier stop,ZipExtraction.Progress progress,long count,long total)throws IOException{
        byte[] buf=new byte[131072];int n;
        while((n=in.read(buf))!=-1){
            check(stop);out.write(buf,0,n);count+=n;
            if(progress!=null)progress.update(count,total);
        }
        return count;
    }
    static void copyFile(File src,File dst,BooleanSupplier stop,ZipExtraction.Progress progress,long count,long total)throws IOException{
        if(!LocalGameDiscovery121.safe(src)||!src.isFile()||!dst.createNewFile())throw new IOException("Origem ou destino alterado");
        MessageDigest md=digest();
        try(InputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(dst)){
            transfer(in,new DigestOutputStream(out,md),stop,progress,count,total);out.getFD().sync();
        }
        if(dst.length()!=src.length()||!hex(md.digest()).equals(sha(dst,stop)))throw new IOException("Falha ao verificar cópia");
    }
    static File child(File parent,String name)throws IOException{
        if(name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\")||name.indexOf(0)>=0)
            throw new IOException("Nome inválido");
        File f=new File(parent,name);
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile())||Files.isSymbolicLink(f.toPath()))throw new IOException("Vínculo inseguro");
        return f;
    }
    static File directory(File base,String name)throws IOException{
        File out=child(base,name);
        if(!out.isDirectory()&&!out.mkdir())throw new IOException("Pasta sem permissão de gravação");
        return out;
    }
    static void publish(File temp,File dest,boolean replace)throws IOException{
        if(!replace&&dest.exists())throw new IOException("O destino já existe");
        if(replace)Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        else Files.move(temp.toPath(),dest.toPath());
    }
    static void atomic(File dest,byte[] data)throws IOException{
        File tmp=File.createTempFile(".forja-",".part",dest.getParentFile());
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){out.write(data);out.getFD().sync();}
            if(!sha(tmp,()->false).equals(hex(digest().digest(data))))throw new IOException("Gravação não confirmada");
            publish(tmp,dest,true);
        }finally{tmp.delete();}
    }
    File copy(File parent,String name,ZipExtraction.Progress progress)throws IOException{
        if(LocalGameDiscovery121.within(root,parent)||!ZipExtraction.fits(parent.getUsableSpace(),size))throw new IOException("Destino interno à origem ou espaço insuficiente");
        File dest=child(parent,name),stage=child(parent,".forja-"+UUID.randomUUID());
        if(dest.exists())throw new IOException("O destino já existe");
        long written=0;
        try{
            for(File src:items){
                check(stop);
                File dst=src.equals(root)?stage:VnLaunchSource.within(stage,relative(src));
                if(src.isDirectory()){if(!dst.mkdir())throw new IOException("Falha ao criar pasta");}
                else{copyFile(src,dst,stop,progress,written,size);written+=src.length();}
            }
            if(written!=size)throw new IOException("Origem alterada");
            check(stop);publish(stage,dest,false);return dest;
        }finally{if(stage.exists())ZipExtraction.remove(stage);}
    }
    boolean removeAfterCopy(File dest)throws IOException{
        GameTree106 latest=new GameTree106(root,stop);
        if(!latest.items.equals(items)||latest.size!=size)return false;
        for(File src:items)if(src.isFile()){
            File dst=src.equals(root)?dest:VnLaunchSource.within(dest,relative(src));
            if(!dst.isFile()||!sha(src,stop).equals(sha(dst,stop)))return false;
        }
        check(stop);
        for(int i=items.size()-1;i>=0;i--)if(!items.get(i).delete())return false;
        return true;
    }
}
