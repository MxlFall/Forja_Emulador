package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Private write-ahead journal plus an identity marker inside the movable root.
 * The Android adapter owns the SAF permission and rename call; this class never
 * renames the library itself. It only proves which directory actually moved.
 */
final class RootMigrationJournal109 {
    private static final int MAGIC=0x464A5231,MAX_PAYLOAD=4*1024*1024;
    final RootMigration109.Plan plan;
    final String token,previousTree,nextTree;
    final byte[] payload;
    final boolean published;

    private RootMigrationJournal109(RootMigration109.Plan plan,String token,String previousTree,
                            String nextTree,byte[] payload,boolean published){
        this.plan=Objects.requireNonNull(plan);
        if(!UUID.fromString(token).toString().equals(token)||previousTree==null||previousTree.length()>8192||
                nextTree==null||nextTree.length()>8192||payload==null||payload.length>MAX_PAYLOAD)
            throw new IllegalArgumentException("Invalid root migration journal");
        this.token=token;this.previousTree=previousTree;this.nextTree=nextTree;
        this.payload=payload.clone();this.published=published;
    }
    static RootMigrationJournal109 create(RootMigration109.Plan plan,String previousTree,String nextTree,byte[] payload){
        return new RootMigrationJournal109(plan,UUID.randomUUID().toString(),previousTree,nextTree,payload,false);
    }
    private static String leaf(String id){return id.substring(id.lastIndexOf('/')+1);}
    private String markerName(){return ".forja-migration-"+token;}
    private byte[] markerBytes(){return token.getBytes(StandardCharsets.US_ASCII);}
    private static File checkedParent(File parent)throws IOException{
        if(parent==null||!parent.isDirectory()||!parent.getCanonicalFile().equals(parent.getAbsoluteFile())||
                Files.isSymbolicLink(parent.toPath()))throw new IOException("Root parent unavailable");
        return parent;
    }
    private static File sibling(File parent,String name)throws IOException{
        File[] children=checkedParent(parent).listFiles();
        if(children==null)throw new IOException("Cannot inspect root parent");
        File result=null;
        for(File f:children)if(f.getName().equalsIgnoreCase(name)){
            if(result!=null)throw new IOException("Ambiguous root name");
            result=f;
        }
        return result;
    }
    private boolean marked(File dir)throws IOException{
        if(dir==null||!dir.isDirectory()||Files.isSymbolicLink(dir.toPath())||
            !dir.getCanonicalFile().equals(dir.getAbsoluteFile()))return false;
        File marker=new File(dir,markerName());
        return marker.isFile()&&!Files.isSymbolicLink(marker.toPath())&&marker.length()==markerBytes().length&&
            Arrays.equals(Files.readAllBytes(marker.toPath()),markerBytes());
    }
    RootMigration109.Recovery inspect(File parent){
        try{
            File old=sibling(parent,leaf(plan.previous)),next=sibling(parent,leaf(plan.next));
            return RootMigration109.recover(true,old!=null,next!=null,marked(old),marked(next),published);
        }catch(IOException|SecurityException ex){return RootMigration109.Recovery.BLOCK;}
    }

    /** Write the durable intent before the caller is allowed to rename. */
    void prepare(File parent,File journal)throws IOException{
        if(journal.exists()||Files.isSymbolicLink(journal.toPath()))throw new IOException("Root migration already pending");
        File old=sibling(parent,leaf(plan.previous));
        if(old==null||!old.getName().equals(leaf(plan.previous))||!old.isDirectory()||
                !old.getCanonicalFile().equals(old.getAbsoluteFile())||sibling(parent,leaf(plan.next))!=null)
            throw new IOException("Root conflict");
        File marker=new File(old,markerName());
        if(!marker.createNewFile())throw new IOException("Root marker conflict");
        boolean saved=false;
        try{
            try(FileOutputStream out=new FileOutputStream(marker)){out.write(markerBytes());out.getFD().sync();}
            write(journal,false);saved=true;
        }finally{
            if(!saved&&!journal.exists())Files.deleteIfExists(marker.toPath());
        }
    }
    /** Persist publication after both the filesystem and native references are verified. */
    RootMigrationJournal109 publish(File parent,File journal)throws IOException{
        if(inspect(parent)!=RootMigration109.Recovery.FINISH_RENAME)throw new IOException("Root identity not verified");
        RootMigrationJournal109 next=new RootMigrationJournal109(plan,token,previousTree,nextTree,payload,true);
        next.write(journal,true);return next;
    }
    /** Abort only before any rename was verified. Never delete a library. */
    void cancel(File parent,File journal)throws IOException{
        if(inspect(parent)!=RootMigration109.Recovery.CANCEL_BEFORE_RENAME)throw new IOException("Root migration cannot be cancelled");
        cleanup(parent,journal,leaf(plan.previous));
    }
    /** Acknowledge durable launcher/cover migration, then release the intent. */
    void acknowledge(File parent,File journal)throws IOException{
        if(!published||inspect(parent)!=RootMigration109.Recovery.FINISH_RENAME)throw new IOException("Root migration is not published");
        cleanup(parent,journal,leaf(plan.next));
    }
    private void cleanup(File parent,File journal,String name)throws IOException{
        File dir=sibling(parent,name);
        if(!marked(dir)||!read(journal).token.equals(token))throw new IOException("Root migration journal changed");
        // Delete the journal before the marker. An interrupted cleanup may
        // leave an inert hidden marker, but never an unresolved journal
        // without the evidence needed for recovery.
        Files.delete(journal.toPath());
        try{Files.deleteIfExists(new File(dir,markerName()).toPath());}catch(IOException ignored){}
    }
    private void write(File target,boolean replace)throws IOException{
        File parent=target.getAbsoluteFile().getParentFile();
        if(parent==null||!parent.isDirectory()||Files.isSymbolicLink(target.toPath()))throw new IOException("Invalid journal location");
        File temp=new File(parent,target.getName()+"."+UUID.randomUUID()+".tmp");
        if(!temp.createNewFile())throw new IOException("Invalid journal temporary file");
        try{
            try(FileOutputStream raw=new FileOutputStream(temp);DataOutputStream out=new DataOutputStream(raw)){
                out.writeInt(MAGIC);out.writeUTF(plan.previous);out.writeUTF(plan.next);out.writeUTF(token);
                out.writeUTF(previousTree);out.writeUTF(nextTree);out.writeBoolean(published);
                out.writeInt(payload.length);out.write(payload);out.flush();raw.getFD().sync();
            }
            if(!replace&&target.exists())throw new IOException("Journal already exists");
            if(replace&&(!target.isFile()||!read(target).token.equals(token)))throw new IOException("Journal changed");
            if(replace)Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(temp.toPath());}
    }
    static RootMigrationJournal109 read(File journal)throws IOException{
        if(journal==null||!journal.isFile()||Files.isSymbolicLink(journal.toPath())||journal.length()>MAX_PAYLOAD+131072)
            throw new IOException("Invalid root migration journal");
        try(DataInputStream in=new DataInputStream(new FileInputStream(journal))){
            if(in.readInt()!=MAGIC)throw new IOException("Unknown root migration journal");
            String previous=in.readUTF(),next=in.readUTF(),token=in.readUTF(),oldTree=in.readUTF(),newTree=in.readUTF();
            RootMigration109.Plan plan=new RootMigration109.Plan(previous,leaf(next).equals("Forja"));
            if(!next.equals(plan.next))throw new IOException("Root migration plan changed");
            boolean published=in.readBoolean();int size=in.readInt();
            if(size<0||size>MAX_PAYLOAD)throw new IOException("Invalid root migration payload");
            byte[] payload=new byte[size];in.readFully(payload);
            if(in.read()!=-1)throw new IOException("Unexpected journal content");
            return new RootMigrationJournal109(plan,token,oldTree,newTree,payload,published);
        }catch(IllegalArgumentException ex){throw new IOException("Invalid root migration journal",ex);}
    }
}
