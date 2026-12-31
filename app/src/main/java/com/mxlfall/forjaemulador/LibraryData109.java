package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Read-only inventory. Counts candidates, never deserializes a save or changes slots. */
final class LibraryData109 {
    static final class Result {
        int candidates, foreign, invalid, covers, activeSaves, activeSlots;
        boolean partial;
    }
    private static boolean plain(File f)throws IOException{
        return f.isAbsolute()&&f.equals(f.getCanonicalFile())&&!Files.isSymbolicLink(f.toPath());
    }
    private static final long MAX_STATE=24L*1024*1024;
    private static boolean ignored(String name){
        return name.startsWith(".")||name.endsWith(".data")||name.matches(".* \\[[a-f0-9]{16}\\][.](save|state)")||name.endsWith(".current")||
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
    // Inventory active engine data separately from loose files eligible for
    // import. Never deserialize a native save, overwrite a slot or walk a
    // whole user folder. Missing, not-yet-created engine dirs are normal.
    private static final int ACTIVE_LIMIT=8192;
    private static void checkStop(BooleanSupplier stopped)throws InterruptedIOException{
        if(stopped.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
    }
    private static boolean liveName(String name,String system){
        if(name.startsWith(".")||name.endsWith(".tmp")||name.endsWith(".partial")||
            name.endsWith(".part")||name.endsWith(".lock")||name.endsWith(".pending"))return false;
        if("j2me".equals(system))return name.equals("records.dat");
        if("psp".equals(system))return true; // files in the exact SAVEDATA tree only
        if(name.endsWith(".data"))return false;
        return "vn".equals(system)?name.equals("persistent")||name.endsWith(".save"):
            name.matches(".*\\.(save|lsd|rxdata|rvdata|rvdata2|rpgsave|rmmzsave|sav)");
    }
    private static boolean activeSlot(File folder,File pointer,String name)throws IOException{
        if(pointer.length()<=0||pointer.length()>256)return false;
        try(DataInputStream in=new DataInputStream(Files.newInputStream(pointer.toPath(),LinkOption.NOFOLLOW_LINKS))){
            String base=in.readUTF();
            String slot=name.substring(0,"slot-1".length());
            if(!base.matches(slot+"-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||in.read()!=-1)return false;
            File state=new File(folder,base+".state");
            return plain(state)&&Files.isRegularFile(state.toPath(),LinkOption.NOFOLLOW_LINKS)&&state.length()>0;
        }catch(EOFException|UTFDataFormatException bad){return false;}
    }
    private static void inspectActive(File folder,String system,boolean slots,int depth,int[] visited,Result out,BooleanSupplier stopped)throws IOException{
        checkStop(stopped);
        try{
            if(!Files.exists(folder.toPath(),LinkOption.NOFOLLOW_LINKS))return;
            if(!plain(folder)||!Files.isDirectory(folder.toPath(),LinkOption.NOFOLLOW_LINKS)){out.partial=true;return;}
            try(DirectoryStream<Path> entries=Files.newDirectoryStream(folder.toPath())){
                for(Path path:entries){
                    checkStop(stopped);
                    if(++visited[0]>ACTIVE_LIMIT){out.partial=true;return;}
                    File file=path.toFile();
                    if(!plain(file)){out.partial=true;continue;}
                    String name=file.getName().toLowerCase(Locale.ROOT);
                    if(name.startsWith("."))continue;
                    if(Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)){
                        if(depth>0)inspectActive(file,system,slots,depth-1,visited,out,stopped);
                        else if("psp".equals(system)&&!slots)out.partial=true;
                        if(visited[0]>ACTIVE_LIMIT)return;
                        continue;
                    }
                    if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||file.length()<=0)continue;
                    if("retro".equals(system)||"psp".equals(system)&&slots){
                        if(name.matches("continue(-[0-9a-f]{64})?\\.state"))out.activeSlots++;
                        else if(name.matches("slot-[1-7]\\.current")){
                            if(activeSlot(folder,file,name))out.activeSlots++;
                            else out.invalid++;
                        }else if("retro".equals(system)&&(name.equals("cart.sram")||name.equals("cart.rtc")||name.equals("pcsx-card2.mcd")))out.activeSaves++;
                    }else if(liveName(name,system)){
                        if(slots)out.activeSlots++;else out.activeSaves++;
                    }
                }
            }
        }catch(InterruptedIOException cancelled){throw cancelled;}
        catch(IOException|SecurityException|DirectoryIteratorException unavailable){out.partial=true;}
    }
    private static void activeData(File home,String system,boolean console,Result out,BooleanSupplier stopped)throws IOException{
        int[] visited={0};
        boolean single=new File(home,"Saves/.forja-159").isFile();
        File saves=new File(home,!single&&new File(home,"identidade.json").isFile()?".forja-meta":"Saves");
        if("j2me".equals(system)){
            inspectActive(new File(saves,"RMS"),"j2me",false,0,visited,out,stopped);
        }else if(console){
            if(single)inspectActive(new File(home,"Slots"),"retro",true,0,visited,out,stopped);
            inspectActive(new File(saves,"Retro"),"retro",false,0,visited,out,stopped);
        }else if("vn".equals(system)){
            for(String engine:new String[]{"RenPy7","RenPy8"}){
                File root=new File(saves,"RenPy/"+engine);
                inspectActive(single?new File(saves,engine):new File(root,"Saves"),"vn",false,0,visited,out,stopped);
                inspectActive(single?new File(home,"Slots/"+engine):new File(root,"Slots"),"vn",true,0,visited,out,stopped);
            }
        }else if("rpgm".equals(system)){
            File root=single?home:new File(saves,"RPG Maker");
            // Both classic and modern engines may have a generation subfolder.
            inspectActive(new File(root,"Saves"),"rpgm",false,2,visited,out,stopped);
            inspectActive(new File(root,"Slots"),"rpgm",true,2,visited,out,stopped);
        }else if("psp".equals(system)){
            File root=new File(saves,"PSP");
            inspectActive(new File(root,"MemoryStick/PSP/SAVEDATA"),"psp",false,13,visited,out,stopped);
            inspectActive(new File(single?home:root,"Slots"),"psp",true,0,visited,out,stopped);
        }
    }
    static Result inspect(File home,String system,String sha,BooleanSupplier stopped)throws IOException{
        Result out=new Result();
        if(!plain(home)||!home.isDirectory())throw new IOException("Pasta de dados inválida");
        boolean console=Classic158.supports(system)||system.matches("nes|snes|n64|gb|gbc|gba|ps1");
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
        activeData(home,system,console,out,stopped);
        return out;
    }
}
