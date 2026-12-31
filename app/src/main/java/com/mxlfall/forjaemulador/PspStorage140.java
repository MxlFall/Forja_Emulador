package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.regex.Pattern;

/** Memory Stick data is a directory tree, not a cartridge SRAM file.
 * The caller supplies the already verified game-specific data root after
 * vault restoration. Never resolve or switch a library inside the core. */
public final class PspStorage140 {
    public static final String ROOT="PSP", MEMORY="MemoryStick", SLOTS="Slots";
    private static final Pattern SLOT=Pattern.compile("Slots/(?:continue\\.state|slot-[1-7]\\.current|slot-[1-7]-[0-9a-f-]{36}\\.(?:state|png))");
    public final File root,memoryStick,savedata,slots;
    private PspStorage140(File root,File memory,File savedata,File slots){
        this.root=root;this.memoryStick=memory;this.savedata=savedata;this.slots=slots;
    }
    private static void check(File dir)throws IOException{
        if(dir==null||!dir.isAbsolute()||!dir.equals(dir.getCanonicalFile())||!dir.isDirectory()||
            Files.isSymbolicLink(dir.toPath())||!dir.canRead())throw new IOException("Pasta PSP inválida ou sem acesso");
    }
    private static File child(File parent,String name)throws IOException{
        check(parent);File dir=new File(parent,name);
        try{Files.createDirectory(dir.toPath());}catch(FileAlreadyExistsException exists){/* checked below */}
        check(dir);return dir;
    }
    private static void probe(File parent)throws IOException{
        check(parent);
        File f=File.createTempFile(".forja-write-",".probe",parent);
        try(FileOutputStream out=new FileOutputStream(f)){
            out.write(0x5a);out.getFD().sync();
            if(f.length()!=1)throw new IOException("Falha de gravação PSP");
        }finally{Files.deleteIfExists(f.toPath());}
    }
    /** Prepare only below an existing root, after the vault recovered saves.
     * No data file is overwritten and no fallback location is created. */
    public static PspStorage140 prepare(File root)throws IOException{
        check(root);
        File memory=child(root,MEMORY),psp=child(memory,"PSP"),savedata=child(psp,"SAVEDATA"),slots;
        File parent=root.getParentFile();
        if(ROOT.equals(root.getName())&&parent!=null&&"Saves".equals(parent.getName())&&new File(parent,".forja-159").isFile())
            slots=child(parent.getParentFile(),SLOTS);
        else slots=child(root,SLOTS);
        probe(savedata);probe(slots);
        return new PspStorage140(root,memory,savedata,slots);
    }
    /** Scope filter for a future PSP vault. Does not authorize traversal,
     * symlinks, temporary/cache/firmware files or arbitrary imported states.
     * Live file enumeration must separately check each physical path. */
    static boolean backupPath(String rel){
        if(rel==null||rel.isEmpty()||rel.length()>4096||rel.indexOf('\\')>=0||rel.indexOf(':')>=0||rel.startsWith("/"))return false;
        String[] parts=rel.split("/",-1);
        for(String part:parts)if(part.isEmpty()||part.startsWith(".")||part.length()>255||part.matches(".*[\\p{Cntrl}].*")||
            part.endsWith(".partial")||part.endsWith(".tmp")||part.endsWith(".part")||part.endsWith(".lock"))return false;
        return SLOT.matcher(rel).matches()||(parts.length>=5&&parts.length<=16&&
            MEMORY.equals(parts[0])&&"PSP".equals(parts[1])&&"SAVEDATA".equals(parts[2]));
    }
}
