package com.mxlfall.forja;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Adapt only the original engine's storage and launcher contract.
 * Game path is supplied by the non-exported launch from the authorized library. */
final class RenPyGames {
    private static java.io.RandomAccessFile handle;
    private static java.nio.channels.FileLock lease;
    private static String leased;
    static synchronized File resolveExternalFolder(Context c,String source)throws IOException{
        if(!(c instanceof Activity))throw new IOException("Sessão RPG Maker inválida.");
        Intent intent=((Activity)c).getIntent();
        String expected=intent.getStringExtra("forja_uri"),path=intent.getStringExtra("forja_game_dir");
        if(source==null||!source.equals(expected)||path==null)throw new IOException("Origem RPG Maker inválida.");
        File game=new File(path);
        if(!game.equals(game.getCanonicalFile())||!game.isDirectory()||!game.canRead())throw new IOException("Pasta do jogo indisponível.");
        String session=intent.getStringExtra("forja_workspace_id109");
        if(session!=null){
            if(!session.matches("vn-session-[0-9a-f-]{36}")||!"game".equals(game.getName())||
               !session.equals(game.getParentFile().getName())||!"vn-work".equals(game.getParentFile().getParentFile().getName()))throw new IOException("Área de execução inválida.");
            if(!session.equals(leased)){
                closeLease();
                File locks=new File(c.getFilesDir(),"vn-leases");
                if(!locks.isDirectory()&&!locks.mkdirs())throw new IOException("Lease RPG Maker indisponível.");
                File f=new File(locks.getCanonicalFile(),session+".lock");
                if(!f.equals(f.getCanonicalFile()))throw new IOException("Lease inválido.");
                handle=new RandomAccessFile(f,"rw");
                try{lease=handle.getChannel().tryLock();if(lease==null||!game.isDirectory())throw new IOException("Área de execução indisponível.");leased=session;}
                catch(Exception ex){closeLease();throw new IOException("Área de execução indisponível.",ex);}
            }
        }else closeLease();
        return game;
    }
    static synchronized void closeLease(){
        try{if(lease!=null)lease.release();}catch(IOException ignored){}
        try{if(handle!=null)handle.close();}catch(IOException ignored){}
        lease=null;handle=null;leased=null;
    }
    static String digest(String source)throws Exception{
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
        StringBuilder out=new StringBuilder();
        for(byte v:bytes)out.append(String.format(Locale.ROOT,"%02x",v&255));
        return out.toString();
    }
}
final class GameData {
    static File ensure(Context c,Game g)throws Exception{
        if(!"RPG Maker".equals(g.system))throw new IOException("Sistema incompatível.");
        RenPyGames.resolveExternalFolder(c,g.uri);
        String direct=((Activity)c).getIntent().getStringExtra("forja_rpg_data_dir");
        if(direct!=null){
            File root=new File(direct);
            if(!com.mxlfall.forjaemulador.ForjaDiagnostics116.directData110(root,"RPG Maker")||
                !root.isDirectory())
                throw new IOException("Pasta externa de dados RPG Maker indisponível.");
            if(com.mxlfall.forjaemulador.ForjaDiagnostics116.single159(root)){
                for(String folder:new String[]{"Saves","Slots"})
                    if(!safeChild(root,folder).isDirectory())throw new IOException("Pasta RPG Maker indisponível: "+folder);
            }
            File probe=File.createTempFile(".forja-write-", ".tmp", root);
            try(FileOutputStream out=new FileOutputStream(probe)){out.write(1);out.getFD().sync();}
            finally{if(!probe.delete())throw new IOException("Não foi possível confirmar a gravação externa");}
            return root;
        }
        throw new IOException("Pasta .Forja não recebida; os saves existentes foram preservados.");
    }
    static File safeChild(File parent,String name)throws IOException{
        if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\")||name.indexOf(0)>=0)throw new IOException("Nome inválido.");
        File f=new File(parent.getCanonicalFile(),name);
        if(!f.equals(f.getCanonicalFile()))throw new IOException("Caminho inválido.");
        return f;
    }
    static String read(File f,int limit)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(n>limit-out.size())throw new IOException("Arquivo grande demais.");out.write(buf,0,n);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    static void writeSetting161(File file,String value)throws IOException{
        File parent=file.getParentFile();
        if(!file.equals(file.getCanonicalFile()))throw new IOException("Configuração inválida.");
        if("Confs".equals(parent.getName()))ForjaFolders.dir(parent.getParentFile(),"Confs");
        write(file,value);
    }
    static void write(File f,String value)throws IOException{
        android.util.AtomicFile atomic=new android.util.AtomicFile(f);FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(value.getBytes(StandardCharsets.UTF_8));atomic.finishWrite(out);}
        catch(IOException e){if(out!=null)atomic.failWrite(out);throw e;}
    }
}
final class ForjaFolders {
    static File dir(File root,String name)throws IOException{
        File f=GameData.safeChild(root,name);
        if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Pasta de dados indisponível.");
        return f;
    }
    static File capture(Activity activity)throws IOException{
        String path=activity.getIntent().getStringExtra("forja_capture_dir");
        if(path==null||path.isEmpty())throw new IOException("Autorize a pasta de capturas.");
        File f=new File(path);
        if(!f.equals(f.getCanonicalFile())||!f.isDirectory()||!f.canWrite()||!"- Capturas de Tela".equalsIgnoreCase(f.getName()))throw new IOException("Pasta de capturas indisponível.");
        return f;
    }
}
