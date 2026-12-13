package com.mxlfall.forjaemulador;

import java.util.Arrays;

/** Unkeyed 32-byte BLAKE2sp for RAR5 integrity checks. Fixed memory, RFC 7693 BLAKE2s compression and 8-way tree mode. */
final class Blake2sp97 {
    private static final int[] IV={0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};
    private static final int[][] S={
        {0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15},
        {14,10,4,8,9,15,13,6,1,12,0,2,11,7,5,3},
        {11,8,12,0,5,2,15,13,10,14,3,6,7,1,9,4},
        {7,9,3,1,13,12,11,14,2,6,5,10,4,0,15,8},
        {9,0,5,7,2,4,10,15,14,1,11,12,6,8,3,13},
        {2,12,6,10,0,11,8,3,4,13,7,5,15,14,1,9},
        {12,5,1,15,14,13,4,10,0,7,6,3,9,2,8,11},
        {13,11,7,14,12,1,3,9,5,0,15,4,8,6,2,10},
        {6,15,14,9,11,3,0,8,12,2,13,7,1,4,10,5},
        {10,2,8,4,7,6,1,5,15,11,9,14,3,12,13,0}
    };
    private static final class Leaf {
        final int[] h=IV.clone(),m=new int[16],v=new int[16];
        final byte[] buf=new byte[64];final boolean last;
        long count;int fill;boolean done;
        Leaf(int index,boolean root,boolean last){
            this.last=last;
            h[0]^=0x02080020; // digest=32,key=0,fanout=8,depth=2
            h[2]^=index; // node offset, low 32 bits
            h[3]^=(root?1<<16:0)|(32<<24); // node depth, inner size
        }
        void update(byte[] data,int off,int len){
            if(done)throw new IllegalStateException();
            while(len>0){
                if(fill==64){count+=64;compress(false);fill=0;}
                int take=Math.min(len,64-fill);System.arraycopy(data,off,buf,fill,take);fill+=take;off+=take;len-=take;
            }
        }
        void g(int a,int b,int c,int d,int x,int y){
            v[a]+=v[b]+x;v[d]=Integer.rotateRight(v[d]^v[a],16);v[c]+=v[d];v[b]=Integer.rotateRight(v[b]^v[c],12);
            v[a]+=v[b]+y;v[d]=Integer.rotateRight(v[d]^v[a],8);v[c]+=v[d];v[b]=Integer.rotateRight(v[b]^v[c],7);
        }
        void compress(boolean finalBlock){
            for(int i=0;i<16;i++){int j=i*4;m[i]=(buf[j]&255)|((buf[j+1]&255)<<8)|((buf[j+2]&255)<<16)|((buf[j+3]&255)<<24);}
            System.arraycopy(h,0,v,0,8);System.arraycopy(IV,0,v,8,8);
            v[12]^=(int)count;v[13]^=(int)(count>>>32);
            if(finalBlock){v[14]^=-1;if(last)v[15]^=-1;}
            for(int[] s:S){
                g(0,4,8,12,m[s[0]],m[s[1]]);g(1,5,9,13,m[s[2]],m[s[3]]);g(2,6,10,14,m[s[4]],m[s[5]]);g(3,7,11,15,m[s[6]],m[s[7]]);
                g(0,5,10,15,m[s[8]],m[s[9]]);g(1,6,11,12,m[s[10]],m[s[11]]);g(2,7,8,13,m[s[12]],m[s[13]]);g(3,4,9,14,m[s[14]],m[s[15]]);
            }
            for(int i=0;i<8;i++)h[i]^=v[i]^v[i+8];
        }
        byte[] finish(){
            if(done)throw new IllegalStateException();done=true;
            count+=fill;Arrays.fill(buf,fill,64,(byte)0);compress(true);
            byte[] result=new byte[32];
            for(int i=0;i<8;i++)for(int j=0;j<4;j++)result[i*4+j]=(byte)(h[i]>>>(8*j));
            return result;
        }
    }
    private final Leaf[] leaves=new Leaf[8];
    private int lane,used;private boolean done;
    Blake2sp97(){for(int i=0;i<8;i++)leaves[i]=new Leaf(i,false,i==7);}
    void update(byte[] data,int off,int len){
        if(done||off<0||len<0||off>data.length-len)throw new IllegalArgumentException();
        while(len>0){
            int take=Math.min(len,64-used);leaves[lane].update(data,off,take);used+=take;off+=take;len-=take;
            if(used==64){used=0;lane=(lane+1)&7;}
        }
    }
    byte[] finish(){
        if(done)throw new IllegalStateException();done=true;
        Leaf root=new Leaf(0,true,true);
        for(Leaf leaf:leaves)root.update(leaf.finish(),0,32);
        return root.finish();
    }
}
