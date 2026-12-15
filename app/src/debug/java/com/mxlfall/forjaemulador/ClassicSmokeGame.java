package com.mxlfall.forjaemulador;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.DeflaterOutputStream;

/** Debug-only minimal RGSS script. No game assets or test entry points in the production runtime. */
final class ClassicSmokeGame {
    static final String[] EXT={"rxdata","rvdata","rvdata2"};
    static void create(File game,int generation)throws IOException{
        File data=new File(game,"Data");
        if(!data.mkdirs())throw new IOException("RGSS fixture directory");
        String ext=EXT[generation-1],script="Scripts."+ext;
        String ini="[Game]\nTitle=Forja RGSS "+generation+"\nScripts=Data/"+script+"\n";
        Files.write(new File(game,"Game.ini").toPath(),ini.getBytes(StandardCharsets.UTF_8));
        // Ruby Marshal 4.8 values for nil and the empty array.
        Files.write(new File(data,"System."+ext).toPath(),new byte[]{4,8,'0'});
        Files.write(new File(data,"Actors."+ext).toPath(),new byte[]{4,8,'[',0});
        String ruby="Graphics.update\nname='Save01."+ext+"'\n"
            +"save_data([42,'Forja'],name)\n"
            +"raise 'Save mismatch' unless load_data(name)==[42,'Forja']\n"
            +"File.open('started.txt','w'){|f| f.write('PASS RGSS "+generation+"')}\n"
            +"loop do\n Graphics.update\n Input.update\nend\n";
        ByteArrayOutputStream compressed=new ByteArrayOutputStream();
        try(DeflaterOutputStream z=new DeflaterOutputStream(compressed)){z.write(ruby.getBytes(StandardCharsets.US_ASCII));}
        // Fixed layout [[1, "Check", compressed_script]] using two binary strings.
        ByteArrayOutputStream archive=new ByteArrayOutputStream();
        archive.write(new byte[]{4,8,'[',6,'[',8,'i',6,'"',10,'C','h','e','c','k','"'});
        int n=compressed.size();
        if(n<123)archive.write(n+5);
        else if(n<256){archive.write(1);archive.write(n);}
        else if(n<65536){archive.write(2);archive.write(n);archive.write(n>>8);}
        else throw new IOException("Oversize RGSS test script");
        compressed.writeTo(archive);
        Files.write(new File(data,script).toPath(),archive.toByteArray());
    }
}
