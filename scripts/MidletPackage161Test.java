package com.mxlfall.forjaemulador;
import java.io.*;
public final class MidletPackage161Test {
    public static void main(String[] args)throws Exception{
        if(args.length==0)throw new AssertionError("Missing MIDlet");
        for(String path:args){
            try(InputStream in=new FileInputStream(path)){
                MidletPackage161 suite=new MidletPackage161(in);
                if(suite.dex.length<112||suite.dex[0]!='d'||suite.dex[1]!='e'||suite.dex[2]!='x')throw new AssertionError();
                System.out.println("DX PASS "+suite.entry+" bytes="+suite.dex.length+" resources="+suite.resources.size());
            }
        }
    }
}
