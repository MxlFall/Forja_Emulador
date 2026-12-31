package javax.microedition.media.control;
public interface VolumeControl extends javax.microedition.media.Control {
    int getLevel();
    int setLevel(int level);
    void setMute(boolean mute);
    boolean isMuted();
}
