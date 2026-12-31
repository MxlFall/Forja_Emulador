import javax.microedition.lcdui.*;
import javax.microedition.midlet.MIDlet;
import javax.microedition.rms.RecordStore;

/** Original MIDP test. A second run must see exactly one record. */
public final class Probe158 extends MIDlet {
    public void startApp(){
        try{
            RecordStore rms=RecordStore.openRecordStore("probe",true);
            int previous=rms.getNumRecords();
            if(previous==0)rms.addRecord(new byte[]{42},0,1);
            int value=rms.getRecord(1)[0];
            rms.closeRecordStore();
            System.out.println("RMS previous="+previous+" value="+value);
            Display.getDisplay(this).setCurrent(new Canvas(){
                protected void paint(Graphics g){
                    g.setColor(0x2468ac);g.fillRect(0,0,getWidth(),getHeight());
                    System.out.println("PAINT "+getWidth()+"x"+getHeight());
                }
                public void keyPressed(int code){System.out.println("KEY "+code);}
            });
        }catch(Exception e){e.printStackTrace();}
    }
    public void pauseApp(){}
    public void destroyApp(boolean forced){}
}
