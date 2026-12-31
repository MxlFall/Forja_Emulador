import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.*;
import javax.microedition.rms.*;

/** Standalone test MIDlet. On the second boot the key written in the first must still exist. */
public final class Probe161 extends MIDlet {
    private RecordStore records;
    private int value;
    public void startApp(){
        try{
            if(records!=null)return;
            if(Probe161.class.getResourceAsStream("/probe.bin").read()!=42)throw new IllegalStateException();
            records=RecordStore.openRecordStore("probe",true);
            if(records.getNumRecords()==0)records.addRecord(new byte[]{1},0,1);
            value=records.getRecord(1)[0];
            if(value==53)records.setRecord(1,new byte[]{54},0,1);
            Display.getDisplay(this).setCurrent(new Canvas(){
                protected void paint(Graphics g){
                    g.setColor(value==53?0x2468ac:0xffcc66);
                    g.fillRect(0,0,getWidth(),getHeight());
                    g.setColor(0);
                    for(int style=0;style<8;style++){
                        Font font=Font.getFont(Font.FACE_SYSTEM,style,Font.SIZE_MEDIUM);
                        if(font.getHeight()<=0||font.stringWidth("Forja")<=0)throw new IllegalStateException();
                        g.setFont(font);
                        g.drawString("Forja",4,4+style*24,Graphics.TOP|Graphics.LEFT);
                    }
                }
                protected void keyPressed(int key){
                    if(key!=53)return;
                    try{records.setRecord(1,new byte[]{53},0,1);}
                    catch(Exception e){throw new IllegalStateException(e);}
                }
            });
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    public void pauseApp(){}
    public void destroyApp(boolean forced){}
}
