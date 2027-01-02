package javax.microedition.media.control;
import javax.microedition.media.Control;
import javax.microedition.media.MediaException;

/** Optional MMAPI contract. MediaPlayer cannot expose per-channel MIDI events. */
public interface MIDIControl extends Control {
    boolean isBankQuerySupported();
    int[] getProgram(int channel) throws MediaException;
    int getChannelVolume(int channel);
    void setChannelVolume(int channel,int volume);
    void setProgram(int channel,int bank,int program);
    int[] getBankList(boolean custom) throws MediaException;
    int[] getProgramList(int bank) throws MediaException;
    String getProgramName(int bank,int program) throws MediaException;
    String getKeyName(int bank,int program,int key) throws MediaException;
    void shortMidiEvent(int type,int data1,int data2);
    int longMidiEvent(byte[] data,int offset,int length);
}
