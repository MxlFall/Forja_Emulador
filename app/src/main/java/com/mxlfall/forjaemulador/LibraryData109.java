package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Read-only inventory. Counts candidates, never deserializes a save or changes slots. */
final class LibraryData109 {
    static final class Result {
        int candidates, foreign, invalid, covers;
        boolean partial;
    }
    private static boolean plain(File f)throws IOException{
        return f.isAbsolute()&&f.equals(f.getCanonicalFile())&&!Files.isSymbolicLink(f.toPath());
    }
    private static final long MAX_STATE=24L*1024*1024;
    private static boolean ignored(String name){
        return name.startsWith(".")||name.endsWith(".data")||name.endsWith(".current")||
            name.endsWith(".partial")||name.matches("slot-[1-7]-[0-9a-f-]{36}\\.(state|png)");
    }
    private static void portable(File file,String sha,Result result)throws IOException{
        if(file.length()<11)return;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(file.toPath(),LinkOption.NOFOLLOW_LINKS),512))){
            in.mark(16);
            int n=in.readUnsignedShort();
            if(n<9||n>1024)return;
            byte[] prefix=new byte[9];in.readFully(prefix);
            if(!"state-v1/".equals(new String(prefix,StandardCharsets.US_ASCII)))return;
            in.reset();
            try{
                String format=in.readUTF(),rom=in.readUTF();
                if(!sha.equals(rom)){result.foreign++;return;}
                int bytes=in.readInt();
                if(bytes<=0||bytes>MAX_STATE||file.length()!=2L+format.length()+2L+rom.length()+4+32+bytes){
                    result.invalid++;return;
                }
                // The active core verifies version, architecture, capacity and digest before loading.
                result.candidates++;
            }catch(IOException invalid){result.invalid++;}
        }
    }
    static Result inspect(File home,String system,String sha,BooleanSupplier stopped)throws IOException{
        Result out=new Result();
        if(!plain(home)||!home.isDirectory())throw new IOException("Pasta de dados inválida");
        boolean console=system.matches("nes|snes|n64|gb|gbc|gba|ps1");
        for(String bucket:new String[]{"Capas","Saves","Slots"}){
            if(stopped.getAsBoolean())throw new InterruptedIOException("Cancelado");
            File folder=new File(home,bucket);
            if(!plain(folder)||!folder.isDirectory()){out.partial=true;continue;}
            int visited=0;
            try(DirectoryStream<Path> entries=Files.newDirectoryStream(folder.toPath())){
                for(Path path:entries){
                    if(stopped.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
                    if(++visited>2048){out.partial=true;break;}
                    File file=path.toFile();
                    String name=file.getName().toLowerCase(Locale.ROOT);
                    try{
                        if(!plain(file)||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||ignored(name)||file.length()<=0)continue;
                        if("Capas".equals(bucket)){
                            if(name.equals("forja-original.webp")||name.matches("(?:capa|(?:capa_)?(1x1|3x4|4x3))\\.(png|jpe?g|webp)"))out.covers++;
                        }else if(console)portable(file,sha,out);
                        else if("vn".equals(system)&&name.endsWith(".save")||
                                "rpgm".equals(system)&&name.matches(".*\\.(lsd|rxdata|rvdata|rvdata2|rpgsave|rmmzsave|sav)")){
                            // Native formats remain candidates until an engine-specific import validates them.
                            out.candidates++;
                        }else if(("vn".equals(system)&&PcSaveImport109.candidate(file,"RenPy7"))||
                                 ("rpgm".equals(system)&&(PcSaveImport109.candidate(file,"XP")||PcSaveImport109.candidate(file,"VX")||
                                     PcSaveImport109.candidate(file,"VX Ace")||PcSaveImport109.candidate(file,"MZ")))){
                            out.candidates++;
                        }
                    }catch(IOException|SecurityException unavailable){out.partial=true;}
                }
            }catch(InterruptedIOException cancelled){throw cancelled;}
            catch(IOException|SecurityException|DirectoryIteratorException unavailable){out.partial=true;}
        }
        return out;
    }
}
