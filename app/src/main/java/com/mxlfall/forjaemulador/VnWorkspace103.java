package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;

/** A disposable writable game directory; the verified extraction is never passed to Python. */
final class VnWorkspace103 {
    static final String PREFIX="vn-session-";
    static final String PARENT="vn-work";
    static final class InsufficientSpace extends IOException {
        InsufficientSpace(){super("Espaço insuficiente para a área de execução VN");}
    }
    static File prepare(File root,File game,String expected,BooleanSupplier cancelled)throws Exception{
        if(root==null||game==null||!root.isDirectory()||!game.isDirectory()||
           Files.isSymbolicLink(root.toPath())||Files.isSymbolicLink(game.toPath())||
           expected==null||!expected.matches("[0-9a-f]{64}"))throw new IOException("Origem VN inválida");
        root=root.getCanonicalFile();game=game.getCanonicalFile();
        if(!game.equals(root)&&!game.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Jogo fora da extração");
        File parent=new File(root.getParentFile(),PARENT);
        if(Files.isSymbolicLink(parent.toPath())||!parent.equals(parent.getCanonicalFile())||
           !parent.isDirectory()&&!parent.mkdirs())throw new IOException("Área VN indisponível");
        long bytes=ZipExtraction.measure(game,cancelled).bytes;
        if(!ZipExtraction.fits(parent.getUsableSpace(),bytes))throw new InsufficientSpace();
        File session=new File(parent,PREFIX+UUID.randomUUID());
        if(!session.mkdir())throw new IOException("Área VN indisponível");
        boolean committed=false;
        try{
            File output=new File(session,"game");
            if(!output.mkdir())throw new IOException("Área VN indisponível");
            // Match the verified extraction's exact digest format while copying only
            // the selected game subtree, not desktop binaries or other games.
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            ArrayDeque<File> queue=new ArrayDeque<>();queue.add(root);
            int entries=0;long copied=0;
            byte[] buffer=new byte[65536];
            while(!queue.isEmpty()){
                File f=queue.removeFirst();
                if(cancelled.getAsBoolean()||++entries>ZipExtraction.MAX_ENTRIES*4||
                   Files.isSymbolicLink(f.toPath())||!f.equals(f.getCanonicalFile()))throw new IOException("Cópia VN alterada ou cancelada");
                String relative=f.equals(root)?"":f.getPath().substring(root.getPath().length()+1);
                boolean directory=f.isDirectory();
                ZipExtraction.digestNode96(digest,relative,directory);
                boolean inside=f.equals(game)||f.getPath().startsWith(game.getPath()+File.separator);
                File target=!inside?null:f.equals(game)?output:VnLaunchSource.within(output,f.getPath().substring(game.getPath().length()+1));
                if(directory){
                    if(target!=null&&!target.isDirectory()&&!target.mkdir())throw new IOException("Pasta VN indisponível");
                    File[] children=f.listFiles();if(children==null)throw new IOException("Pasta VN inacessível");
                    Arrays.sort(children,Comparator.comparing(File::getName));
                    for(File child:children){if(queue.size()>=ZipExtraction.MAX_ENTRIES*4)throw new IOException("Limite de entradas");queue.add(child);}
                }else if(f.isFile()){
                    MessageDigest fileDigest=MessageDigest.getInstance("SHA-256");
                    if(target!=null&&!target.createNewFile())throw new IOException("Destino VN existente");
                    try(InputStream in=new FileInputStream(f);OutputStream out=target==null?null:new FileOutputStream(target)){
                        int n;
                        while((n=in.read(buffer))!=-1){
                            if(cancelled.getAsBoolean())throw new IOException("Preparação VN cancelada");
                            fileDigest.update(buffer,0,n);
                            if(out!=null){
                                if(n>bytes-copied)throw new IOException("Origem VN alterada");
                                if((copied&0x7fffff)<n&&!ZipExtraction.fits(parent.getUsableSpace(),n))throw new InsufficientSpace();
                                out.write(buffer,0,n);copied+=n;
                            }
                        }
                    }
                    digest.update(ZipExtraction.hex83(fileDigest.digest()).getBytes(StandardCharsets.US_ASCII));
                }else throw new IOException("Arquivo VN indisponível");
            }
            if(cancelled.getAsBoolean()||copied!=bytes||!expected.equals(ZipExtraction.hex83(digest.digest())))throw new IOException("Extração VN alterada");
            // Start the retention window when preparation actually finishes.
            if(!session.setLastModified(System.currentTimeMillis()))throw new IOException("Não foi possível registrar a preparação VN");
            committed=true;return output;
        }finally{if(!committed)discard(session);}
    }
    /** Session names are generated locally; locks live in internal app storage even
     * when the game workspace is on a removable volume. */
    static File leaseFile(File session,File leaseRoot)throws IOException{
        if(session==null||session.getParentFile()==null||!PARENT.equals(session.getParentFile().getName())||
           !session.getName().matches("vn-session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||
           !session.equals(session.getCanonicalFile()))throw new IOException("Invalid VN workspace");
        if(!leaseRoot.isDirectory()&&!leaseRoot.mkdirs())throw new IOException("VN lease unavailable");
        File lease=new File(leaseRoot.getCanonicalFile(),session.getName()+".lock");
        if(!lease.equals(lease.getCanonicalFile()))throw new IOException("Invalid VN lease");
        return lease;
    }
    static boolean discardIfIdle(File session,File leaseRoot){
        if(session==null)return true;
        try{
            File lease=leaseFile(session,leaseRoot);
            try(RandomAccessFile handle=new RandomAccessFile(lease,"rw");
                java.nio.channels.FileLock lock=handle.getChannel().tryLock()){
                if(lock==null)return false;
                discard(session);
                return !session.exists();
            }
        }catch(Exception ignored){return false;}
    }
    static final long ORPHAN_AGE110=24L*60*60*1000;
    /** Startup maintenance is conservative: only aged, app-owned workspaces
     * with no engine lease can be collected. Never follow links or traverse originals. */
    static int cleanOrphans110(File extractionRoot,File leases,long now,BooleanSupplier cancelled)throws IOException{
        if(extractionRoot==null||!extractionRoot.isDirectory()||Files.isSymbolicLink(extractionRoot.toPath()))return 0;
        File parent=new File(extractionRoot.getCanonicalFile(),PARENT);
        if(!parent.isDirectory()||Files.isSymbolicLink(parent.toPath())||!parent.equals(parent.getCanonicalFile()))return 0;
        File[] children=parent.listFiles();
        if(children==null)return 0;
        int removed=0,checked=0;
        for(File child:children){
            if(cancelled.getAsBoolean()||++checked>1024)break;
            if(!child.isDirectory()||Files.isSymbolicLink(child.toPath())||!child.equals(child.getCanonicalFile())||
               !child.getName().matches("vn-session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))continue;
            long modified=child.lastModified();
            if(modified<=0||modified>now||now-modified<ORPHAN_AGE110)continue;
            if(cancelled.getAsBoolean())break;
            if(discardIfIdle(child,leases))removed++;
        }
        return removed;
    }
    static void discard(File session){
        if(session==null)return;
        try{
            File parent=session.getParentFile();
            if(parent==null||!PARENT.equals(parent.getName())||
               !session.getName().matches("vn-session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||
               !parent.equals(parent.getCanonicalFile())||!session.equals(session.getCanonicalFile()))return;
            ZipExtraction.remove(session);
        }catch(Exception ignored){}
    }
}
