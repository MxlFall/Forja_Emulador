package javax.microedition.media;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import java.io.*;
import java.util.*;
import javax.microedition.media.control.VolumeControl;

public final class Manager {
    private static final Set<Sound> playing=Collections.synchronizedSet(new HashSet<>());
    public static void pause161(){
        for(Sound s:playing.toArray(new Sound[0]))s.stop();
    }
    public static Player createPlayer(InputStream stream,String type)throws IOException,MediaException{
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        byte[] block=new byte[8192];
        for(int n;(n=stream.read(block))!=-1;){
            if(output.size()+n>4*1024*1024)throw new MediaException("Áudio grande demais");
            output.write(block,0,n);
        }
        return new Sound(output.toByteArray());
    }
    private static final class Sound implements Player,VolumeControl {
        private final byte[] audio;
        private MediaPlayer player;
        private int state=UNREALIZED,level=100,count=1,left;
        private boolean mute;
        Sound(byte[] data){audio=data;}
        public synchronized int getState(){return state;}
        public synchronized void realize()throws MediaException{
            if(state==CLOSED)throw new MediaException("Fechado");
            if(state==UNREALIZED)state=REALIZED;
        }
        public synchronized void prefetch()throws MediaException{
            if(player!=null)return;
            realize();
            try{
                player=new MediaPlayer();
                player.setDataSource(new MediaDataSource(){
                    public long getSize(){return audio.length;}
                    public int readAt(long pos,byte[] dest,int off,int len){
                        if(pos<0||pos>=audio.length)return -1;
                        int n=Math.min(len,audio.length-(int)pos);
                        System.arraycopy(audio,(int)pos,dest,off,n);return n;
                    }
                    public void close(){}
                });
                player.prepare();setLevel(level);
                player.setOnCompletionListener(mp->completed(mp));
                state=PREFETCHED;
            }catch(Exception e){deallocate();throw new MediaException("Formato de áudio indisponível");}
        }
        private synchronized void completed(MediaPlayer mp){
            if(mp!=player||state!=STARTED)return;
            if(--left>0)mp.start();else{state=PREFETCHED;playing.remove(this);}
        }
        public synchronized void start()throws MediaException{
            if(com.mxlfall.forjaemulador.Midp161.paused||state==STARTED)return;
            prefetch();left=count;player.setLooping(count==-1);player.start();state=STARTED;playing.add(this);
        }
        public synchronized void stop(){if(state==STARTED){player.pause();state=PREFETCHED;}playing.remove(this);}
        public synchronized void deallocate(){
            playing.remove(this);
            if(player!=null){player.release();player=null;}
            if(state!=CLOSED)state=REALIZED;
        }
        public synchronized void close(){deallocate();state=CLOSED;}
        public synchronized void setLoopCount(int n){if(n<-1||n==0)throw new IllegalArgumentException();count=n;}
        public synchronized long setMediaTime(long us)throws MediaException{prefetch();player.seekTo((int)Math.max(0,us/1000));return us;}
        public synchronized long getMediaTime(){return player==null?0:player.getCurrentPosition()*1000L;}
        public synchronized long getDuration(){return player==null?-1:player.getDuration()*1000L;}
        public Control getControl(String name){return name.endsWith("VolumeControl")?this:null;}
        public Control[] getControls(){return new Control[]{this};}
        public synchronized int getLevel(){return level;}
        public synchronized int setLevel(int value){
            level=Math.max(0,Math.min(100,value));float f=mute?0:level/100f;
            if(player!=null)player.setVolume(f,f);return level;
        }
        public synchronized void setMute(boolean m){mute=m;setLevel(level);}
        public synchronized boolean isMuted(){return mute;}
    }
}
