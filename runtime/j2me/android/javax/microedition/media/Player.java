package javax.microedition.media;
public interface Player extends Controllable {
    int CLOSED=0,UNREALIZED=100,REALIZED=200,PREFETCHED=300,STARTED=400;
    void close();
    void realize()throws MediaException;
    void prefetch()throws MediaException;
    void deallocate();
    int getState();
    void setLoopCount(int count);
    long setMediaTime(long microseconds)throws MediaException;
    long getMediaTime();
    long getDuration();
    void start()throws MediaException;
    void stop()throws MediaException;
}
