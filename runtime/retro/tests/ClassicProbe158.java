package com.mxlfall.forja;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Original tiny diagnostics, no game/BIOS bytes. Launch one system per process. */
public final class ClassicProbe158 {
    private static void code(byte[] data,int at,int... bytes){for(int b:bytes)data[at++]=(byte)b;}
    public static byte[] rom(int id){
        if(id==11){
            // 32X diagnostic. Enable adapter from 68K RAM after copying
            // the test loop, with both SH-2 entry points in SDRAM.
            byte[] r=Arrays.copyOf(rom(8),512*1024);
            code(r,256,'S','E','G','A',' ','3','2','X',' ');
            code(r,0x3c0,'M','A','R','S');
            ByteBuffer header=ByteBuffer.wrap(r);
            header.position(0x3d4);
            header.putInt(0x800).putInt(0).putInt(16)
                .putInt(0x06000000).putInt(0x06000008).putInt(0x6000000).putInt(0x6000000);
            code(r,0x800,0xaf,0xfe,0,9,0,9,0,9,0xaf,0xfe,0,9,0,9,0,9);
            System.arraycopy(r,512,r,0x60a,36);
            code(r,512,0x46,0xfc,0x27,0,
                0x13,0xfc,0,0x8c,0,0xc0,0,0x11,0x13,0xfc,0,0x10,0,0xc0,0,0x11,
                0x13,0xfc,0,0x93,0,0xc0,0,0x11,0x41,0xf9,0,0,6,0,0x43,0xf9,0,0xff,0,0,
                0x70,31,0x32,0xd8,0x51,0xc8,0xff,0xfc,0x4e,0xf9,0,0xff,0,0);
            code(r,0x600,0x33,0xfc,0,3,0,0xa1,0x51,0,0x4e,0x71);
            return r;
        }
        if(id==12){
            // Atari XEX. Cycle background register and POKEY on the XL.
            byte[] r=new byte[270];
            code(r,0,255,255,0,0x20,255,0x20,0xa9,64,0x8d,0,0xd2,0xa9,0xa6,0x8d,1,0xd2,
                0xe8,0x8e,0x1a,0xd0,0x4c,10,0x20);
            code(r,262,255,255,0xe0,2,0xe1,2,0,0x20);
            return r;
        }
        if(id==14){
            byte[] r=new byte[0x8000+128];
            code(r,0,1,'A','T','A','R','I','7','8','0','0');
            r[51]=(byte)128;r[55]=1;
            code(r,128,0x78,0xd8,0xa9,7,0x85,1,0xa9,4,0x85,0x15,0xa9,8,0x85,0x19,
                0xa9,0x81,0x85,0x2c,0xa9,0,0x85,0x30,0xa9,0x40,0x85,0x3c,
                0xe8,0x86,0x20,0x85,0x24,0x4c,26,0x80);
            // 20 empty MARIA display lists, background follows WSYNC.
            for(int i=0;i<20;i++)code(r,128+256+i*3,15,0x82,0);
            code(r,r.length-6,0,128,0,128,0,128);return r;
        }
        if(id==15){
            // Lynx BLL. BRA over the loader header, write palette 0 and DAC 0.
            byte[] r=new byte[2048];
            code(r,0,0x80,8,2,10,8,0,'B','S','9','3',0x78,0x9c,0x94,0xfd,
                0xa9,0x40,0x8d,0x95,0xfd,0xe8,0x8e,0xa0,0xfd,0x8e,0xb0,0xfd,
                0x8e,0x22,0xfd,0x80,0xf4);
            return r;
        }
        if(id==19){
            // Neo Geo Pocket Color. Toggle the background palette and DAC.
            byte[] r=new byte[512*1024];
            byte[] magic="COPYRIGHT BY SNK".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            System.arraycopy(magic,0,r,0,magic.length);
            code(r,28,0,1,0x20,0,1,0,0,0x10,'F','O','R','J','A');
            code(r,256,0xf1,0x18,0x81,0,0x80,0x08,0xb8,0x55,
                0xf1,0xe0,0x83,0,0xff,0x08,0xa2,0xff,
                0xf1,0xe0,0x83,0,0x00,0x08,0xa2,0,0x68,0xee);
            return r;
        }
        if(id==23){
            // Mini, enter at 2102 after the bundled FreeBIOS checks MN.
            byte[] r=new byte[32768];
            code(r,0x2100,'M','N',0xb4,0x20,0xdd,0xfe,0xaf,0xdd,0x71,3,
                0x80,0x78,0xff,0x78,0x70,0xf1,0xfa);
            return r;
        }
        if(id==16){
            // PC Engine HuC6280, map page 0 to I/O and update the VCE backdrop.
            byte[] r=new byte[8192];
            code(r,0,0x78,0xd4,0xa9,255,0x53,1,0x9c,0,8,0xa9,255,0x8d,1,8,0x8d,5,8,
                0xa9,0xdf,0x8d,4,8,0xa9,1,0x9c,2,4,0x8d,3,4,0x8e,4,4,0x9c,5,4,
                0x8e,6,8,0xe8,0x4c,24,0xe0);
            code(r,8190,0,0xe0);return r;
        }
        if(id==20){
            byte[] r=new byte[65536];
            // WonderSwan V30 reset vector to cartridge bank F.
            code(r,65520,0xea,0,0,0,0xf0,0,0,0,0,0,0,0,0,0);
            code(r,0,0xfa,0xb0,0x22,0xe6,0x90,0xb0,0x0f,0xe6,0x94,0x30,0xc0,
                0xe6,1,0xe6,0x89,0xfe,0xc0,0xeb,0xf8);
            int sum=0;for(byte v:r)sum+=v&255;
            code(r,65534,sum,sum>>8);return r;
        }
        if(id==13){
            byte[] r=new byte[4096];
            // VCS 6502. Change background after WSYNC every scanline.
            code(r,0,0x78,0xd8,0xa2,0,0xa9,4,0x85,0x15,0xa9,12,0x85,0x17,
                0xa9,8,0x85,0x19,0x85,2,0x86,9,0xe8,0x4c,16,0xf0);
            code(r,4092,0,0xf0,0,0xf0);
            return r;
        }
        if(id==8){
            byte[] r=new byte[65536];
            code(r,0,0,0xff,0xff,0,0,0,2,0);
            System.arraycopy("SEGA MEGA DRIVE ".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,r,256,16);
            code(r,0x1a4,0,0,255,255);
            code(r,0x1f0,'U');
            // 68000 VDP enable, auto-increment off, loop varying CRAM entry zero.
            code(r,512,0x46,0xfc,0x27,0,0x41,0xf9,0,0xc0,0,4,0x30,0xbc,0x81,0x54,
                0x30,0xbc,0x8f,0,0x20,0xbc,0xc0,0,0,0,0x70,0,0x31,0x40,0xff,0xfc,0x54,0x40,0x60,0xf8);
            return r;
        }
        if(id!=6&&id!=7&&id!=9)throw new IllegalArgumentException("provide authorized ROM path");
        byte[] r=new byte[32768];
        // Z80. Set PSG tone, update the backdrop from the joypad.
        code(r,0,0xf3,0x3e,0x8c,0xd3,0x7f,0x3e,0x10,0xd3,0x7f,0x3e,0x92,0xd3,0x7f,
            0x3e,0x40,0xd3,0xbf,0x3e,0x81,0xd3,0xbf,
            0xdb,0xdc,0xe6,0x10,0x0f,0xc6,3,0xd3,0xbf,0x3e,0x87,0xd3,0xbf,0x18,0xf1);
        if(id!=6){
            // Enable mode 4 and set two distinct CRAM entries. The Game Gear
            // uses pairs of bytes per colour and crops the border, so drive
            // entry 0 from the controller instead of relying on the border.
            code(r,13,0x3e,4,0xd3,0xbf,0x3e,0x80,0xd3,0xbf,0x3e,0x40,0xd3,0xbf,
                0x3e,0x81,0xd3,0xbf,0xaf,0xd3,0xbf,0x3e,0xc0,0xd3,0xbf,
                0xdb,0xdc,0xe6,0x10,0x0f,0xc6,3,0xd3,0xbe,0xaf,0xd3,0xbe,0x18,0xeb);
            System.arraycopy("TMR SEGA".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,r,32752,8);
            r[32767]=(byte)(id==9?0x6c:0x4c);
        }
        return r;
    }
    public static void main(String[] args)throws Exception{
        int id=Integer.parseInt(args[0]);
        File dir=new File(args[1]).getCanonicalFile();dir.mkdirs();
        File rom;
        if(args.length>2)rom=new File(args[2]).getCanonicalFile();
        else{
            rom=new File(dir,"probe."+(id==15?"lnx":id==19?"ngc":id==23?"min":id==11?"32x":id==12?"xex":id==14?"a78":id==16?"pce":id==20?"ws":id==13?"a26":id==8?"md":id==6?"sg":id==9?"gg":"sms"));
            Files.write(rom.toPath(),rom(id));
        }
        ByteBuffer video=ByteBuffer.allocateDirect(1024*1024*4);
        for(int cycle=0;cycle<2;cycle++){
            try{
                RetroNative.openClassic(id,rom.getPath(),dir.getPath(),dir.getPath(),0,video);
                double[] av=new double[4];RetroNative.av(av);
                int[] shape=new int[4];short[] pcm=new short[8192];
                long begin=System.nanoTime();int frames=0, samples=0, sound=0;
                Set<Integer> colors=new HashSet<>();
                for(int i=0;i<240;i++){
                    int n=RetroNative.run((i/30%2==0)?0:257,pcm,shape);
                    samples+=n;
                    for(int k=0;k<n;k++)if(pcm[k]!=0)sound++;
                    if(shape[2]!=0){
                        frames++;
                        for(int j=0;j<shape[0]*shape[1];j+=263)colors.add(video.getInt(4*j));
                    }
                }
                long elapsed=System.nanoTime()-begin;
                ByteBuffer state=RetroNative.stateBuffer(true);
                int bytes=state==null?0:state.remaining();
                if(bytes!=0){RetroNative.run(0,pcm,shape);RetroNative.applyState();RetroNative.releaseState();}
                RetroNative.reset();RetroNative.run(0,pcm,shape);
                System.out.printf(Locale.ROOT,"id=%d cycle=%d av=%.1f frames=%d colors=%d pcm=%d nonzero=%d state=%d ms/frame=%.3f%n",id,cycle,av[0],frames,colors.size(),samples,sound,bytes,elapsed/240e6);
                if(frames==0||av[0]<=0||samples==0)throw new AssertionError();
                if(args.length==2&&(colors.size()<2||sound==0||bytes==0))
                    throw new AssertionError("No visible/audio signal or state");
            }finally{RetroNative.close();}
        }
    }
}
