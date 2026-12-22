package com.mxlfall.forja;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Only the two immediate subdirectories of the active game's vault are searched. */
final class PortableState109 {
    static final class Listing {
        final List<File> files=new ArrayList<>();
        int incompatible,unreadable;
        boolean partial;
    }
    static final class Mismatch extends IOException {}
    private final String format,rom;
    static final int MAX_BYTES=24*1024*1024;
    PortableState109(String format,String rom){
        this.format=format;this.rom=rom;
    }
    private int header(DataInputStream in)throws IOException{
        String type=in.readUTF();
        if(!type.startsWith("state-v1/"))throw new IOException();
        if(!format.equals(type)||!rom.equals(in.readUTF()))throw new Mismatch();
        int size=in.readInt();
        if(size<=0||size>(format.contains("ppsspp@")?128*1024*1024:MAX_BYTES))throw new IOException();
        return size;
    }
    private static boolean direct(File f)throws IOException{
        return f.isAbsolute()&&f.equals(f.getCanonicalFile());
    }
    private static boolean candidate(File f)throws IOException{
        String name=f.getName().toLowerCase(Locale.ROOT);
        if(name.startsWith(".")||name.endsWith(".data")||name.endsWith(".current")||
           name.endsWith(".partial")||name.matches("slot-[1-7]-[0-9a-f-]{36}\\.(state|png)"))return false;
        return direct(f)&&Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS);
    }
    static InputStream open(File home,File file)throws IOException{
        if(home==null||!direct(home)||!home.isDirectory()||
            !(new File(home,"Saves").equals(file.getParentFile())||new File(home,"Slots").equals(file.getParentFile()))||
            !candidate(file))throw new IOException();
        return Files.newInputStream(file.toPath(),LinkOption.NOFOLLOW_LINKS);
    }
    Listing discover(File home){
        Listing result=new Listing();
        if(home==null)return result;
        for(String name:new String[]{"Saves","Slots"}){
            File folder=new File(home,name);
            try{
                if(!direct(folder)||!folder.isDirectory()){result.partial=true;continue;}
                try(DirectoryStream<Path> entries=Files.newDirectoryStream(folder.toPath())){
                    int visited=0;
                    for(Path path:entries){
                        if(++visited>2048||Thread.currentThread().isInterrupted()){result.partial=true;break;}
                        File f=path.toFile();
                        try{
                            if(!candidate(f)||f.length()<42||f.length()>(format.contains("ppsspp@")?128L*1024*1024:MAX_BYTES)+131112L)continue;
                            try(DataInputStream in=new DataInputStream(new BufferedInputStream(open(home,f),512))){
                                in.mark(16);
                                // Compare the short magic prefix before allowing readUTF to allocate.
                                int length=in.readUnsignedShort();
                                if(length<9||length>1024)continue;
                                byte[] prefix=new byte[9];in.readFully(prefix);
                                if(!"state-v1/".equals(new String(prefix,java.nio.charset.StandardCharsets.US_ASCII)))continue;
                                in.reset();
                                header(in);
                                result.files.add(f);
                            }
                        }catch(Mismatch e){result.incompatible++;}
                        catch(IOException|SecurityException e){result.unreadable++;}
                    }
                }
            }catch(IOException|SecurityException|DirectoryIteratorException|UnsupportedOperationException e){result.partial=true;}
        }
        result.files.sort(Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    int verify(File file)throws Exception{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            int remaining=header(in),size=remaining;
            byte[] expected=new byte[32],buf=new byte[65536];in.readFully(expected);
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            while(remaining>0){
                int n=Math.min(buf.length,remaining);in.readFully(buf,0,n);md.update(buf,0,n);remaining-=n;
            }
            if(in.read()!=-1||!MessageDigest.isEqual(md.digest(),expected))throw new IOException("Estado danificado");
            return size;
        }
    }
}
