package com.mxlfall.forjaemulador;

import com.android.dx.cf.attrib.AttCode;
import com.android.dx.cf.code.BytecodeArray;
import com.android.dx.cf.cst.ConstantPoolParser;
import com.android.dx.cf.direct.DirectClassFile;
import com.android.dx.cf.iface.MethodList;
import com.android.dx.rop.cst.*;
import com.android.dx.util.ByteArray;
import java.io.*;

/** Redirect only Class.getResourceAsStream in the in-memory CLDC input.
 * Both opcodes are three bytes and consume the same two stack entries.
 * Walk instructions via dx so constants, switch data and offsets stay intact. */
final class ResourceCalls166 {
    static byte[] adapt(DirectClassFile cl,byte[] bytes)throws IOException{
        Constant[] pool=cl.getConstantPool().getEntries();
        boolean[] matches=null;
        for(int i=1;i<pool.length;i++){
            if(!(pool[i] instanceof CstMethodRef))continue;
            CstMethodRef ref=(CstMethodRef)pool[i];
            if("java/lang/Class".equals(ref.getDefiningClass().getClassType().getClassName())&&
               "getResourceAsStream".equals(ref.getNat().getName().getString())&&
               "(Ljava/lang/String;)Ljava/io/InputStream;".equals(ref.getNat().getDescriptor().getString())){
                if(matches==null)matches=new boolean[pool.length];
                matches[i]=true;
            }
        }
        if(matches==null)return bytes;
        int base=pool.length;
        if(base>65535-6)throw new IOException("Tabela de constantes MIDP cheia");
        int end=new ConstantPoolParser(cl.getBytes()).getEndOffset();
        ByteArrayOutputStream buffer=new ByteArrayOutputStream(bytes.length+160);
        DataOutputStream out=new DataOutputStream(buffer);
        out.write(bytes,0,8);out.writeShort(base+6);out.write(bytes,10,end-10);
        out.writeByte(1);out.writeUTF("com/mxlfall/forjaemulador/SuiteResources166");
        out.writeByte(7);out.writeShort(base);
        out.writeByte(1);out.writeUTF("open");
        out.writeByte(1);out.writeUTF("(Ljava/lang/Class;Ljava/lang/String;)Ljava/io/InputStream;");
        out.writeByte(12);out.writeShort(base+2);out.writeShort(base+3);
        out.writeByte(10);out.writeShort(base+1);out.writeShort(base+4);
        int delta=buffer.size()-end;
        out.write(bytes,end,bytes.length-end);
        byte[] result=buffer.toByteArray();
        // dx copies Code into a separate array. Recover the absolute offsets
        // from the class file, skipping interfaces, fields and attributes.
        ByteArray input=cl.getBytes();
        int off=end+8+2*input.getUnsignedShort(end+6);
        int fields=input.getUnsignedShort(off);
        off+=2;
        for(int i=0;i<fields;i++)off=skipMember(input,off,pool,null);
        MethodList methods=cl.getMethods();
        if(methods.size()!=input.getUnsignedShort(off))throw new IOException("Métodos inválidos");
        off+=2;
        int[] start={0};
        for(int n=0;n<methods.size();n++){
            start[0]=-1;
            off=skipMember(input,off,pool,start);
            AttCode body=(AttCode)methods.get(n).getAttributes().findFirst("Code");
            if(body==null)continue;
            BytecodeArray code=body.getCode();
            ByteArray raw=code.getBytes();
            if(start[0]<0||input.getInt(start[0]-4)!=code.size())throw new IOException("Código inválido");
            for(int pc=0;pc<code.size();){
                int len=code.parseInstruction(pc,null);
                if(len<=0||len>code.size()-pc)throw new IOException("Instrução MIDP inválida");
                if(raw.getUnsignedByte(pc)==0xb6&&matches[raw.getUnsignedShort(pc+1)]){
                    int pos=start[0]+pc+delta;
                    if((result[pos]&255)!=0xb6)throw new IOException("Deslocamento inválido");
                    result[pos]=(byte)0xb8;
                    result[pos+1]=(byte)((base+5)>>>8);
                    result[pos+2]=(byte)(base+5);
                }
                pc+=len;
            }
        }
        return result;
    }
    private static int skipMember(ByteArray input,int off,Constant[] pool,int[] start)throws IOException{
        int count=input.getUnsignedShort(off+6);
        off+=8;
        for(int i=0;i<count;i++){
            int name=input.getUnsignedShort(off),len=input.getInt(off+2);
            if(len<0||len>input.size()-off-6)throw new IOException("Atributo inválido");
            if(start!=null&&"Code".equals(((CstString)pool[name]).getString())){
                if(start[0]!=-1||len<12)throw new IOException("Código duplicado ou truncado");
                start[0]=off+14;
            }
            off+=6+len;
        }
        return off;
    }
}
