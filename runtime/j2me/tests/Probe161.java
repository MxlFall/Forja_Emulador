import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.*;
import javax.microedition.rms.*;
import javax.microedition.m3g.*;

/** Standalone test MIDlet. On the second boot the key written in the first must still exist. */
public final class Probe161 extends MIDlet {
    private RecordStore records;
    private int value;
    public void startApp(){
        try{
            if(records!=null)return;
            if(Probe161.class.getResourceAsStream("/probe.bin").read()!=42)throw new IllegalStateException();
            if("a".getClass().getResourceAsStream("/probe.bin").read()!=42)throw new IllegalStateException();
            if(String.class.getResourceAsStream("/absent.bin")!=null)throw new IllegalStateException();
            records=RecordStore.openRecordStore("probe",true);
            if(records.getNumRecords()==0)records.addRecord(new byte[]{1},0,1);
            RecordEnumeration items=records.enumerateRecords(null,null,true);
            if(items.numRecords()!=1||items.nextRecordId()!=1)throw new IllegalStateException();
            items.destroy();
            value=records.getRecord(1)[0];
            if(value==53)records.setRecord(1,new byte[]{54},0,1);
            Display.getDisplay(this).setCurrent(new com.nokia.mid.ui.FullCanvas(){
                private boolean waiting=value==1&&String.class.getResourceAsStream("/wait.bin")!=null;
                protected void paint(Graphics g){
                    if(waiting){
                        g.setColor(0);
                        g.fillRect(0,0,getWidth(),getHeight());
                        // Notify the standalone test only after the black frame was submitted.
                        Display.getDisplay(Probe161.this).callSerially(new Runnable(){
                            public void run(){
                                try{records.setRecord(1,new byte[]{2},0,1);}
                                catch(Exception e){throw new IllegalStateException(e);}
                            }
                        });
                        return;
                    }
                    g.setColor(value==53?0x2468ac:0xffcc66);
                    g.fillRect(0,0,getWidth(),getHeight());
                    World world=new World();
                    world.setActiveCamera(new Camera());
                    Image2D overlay=new Image2D(Image2D.RGBA,1,1);
                    overlay.set(0,0,1,1,new byte[]{(byte)255,(byte)204,102,(byte)255});
                    world.addChild(new Sprite3D(true,overlay,new Appearance()));
                    Graphics3D renderer=Graphics3D.getInstance();
                    renderer.bindTarget(g);
                    try{renderer.render(world);}finally{renderer.releaseTarget();}
                    g.setColor(0x201e22);
                    g.fillRoundRect(8,8,getWidth()-16,getHeight()-16,24,24);
                    g.setColor(0xffcc66);
                    g.drawRoundRect(14,14,getWidth()-28,getHeight()-28,18,18);
                    Image patch=Image.createImage(8,8);
                    com.nokia.mid.ui.DirectUtils.getDirectGraphics(patch.getGraphics()).drawPixels(
                        new short[]{(short)0xff00},true,0,1,0,0,1,1,0,4444);
                    javax.microedition.lcdui.game.Sprite sprite=new javax.microedition.lcdui.game.Sprite(patch);
                    sprite.setPosition(getWidth()/2-4,44);
                    sprite.paint(g);
                    String[] labels={"FORJA","Java ME","MIDP 2.0","CLDC 1.1","Canvas","Sprite","Nokia UI","RMS"};

                    for(int style=0;style<8;style++){
                        Font font=Font.getFont(Font.FACE_SYSTEM,style,Font.SIZE_MEDIUM);
                        if(font.getHeight()<=0||font.stringWidth("Forja")<=0)throw new IllegalStateException();
                        g.setFont(font);
                        g.drawString(labels[style],getWidth()/2,64+style*24,Graphics.TOP|Graphics.HCENTER);
                    }
                }
                protected void keyPressed(int key){
                    if(waiting&&key==-5){waiting=false;repaint();return;}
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
