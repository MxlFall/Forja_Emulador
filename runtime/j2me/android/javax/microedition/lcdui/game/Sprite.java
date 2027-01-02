package javax.microedition.lcdui.game;
import javax.microedition.lcdui.*;

public class Sprite extends Layer {
    public static final int TRANS_NONE=0,TRANS_MIRROR_ROT180=1,TRANS_MIRROR=2,TRANS_ROT180=3,
        TRANS_MIRROR_ROT270=4,TRANS_ROT90=5,TRANS_ROT270=6,TRANS_MIRROR_ROT90=7;
    private final Image image;
    private final int fw,fh,cols;
    private int transform,refX,refY,index;
    private int[] sequence;
    public Sprite(Image image){this(image,image.getWidth(),image.getHeight());}
    public Sprite(Image image,int w,int h){
        if(w<=0||h<=0||image.getWidth()%w!=0||image.getHeight()%h!=0)throw new IllegalArgumentException();
        this.image=image;fw=width=w;fh=height=h;cols=image.getWidth()/w;
    }
    public void defineReferencePixel(int x,int y){refX=x;refY=y;}
    private int offsetX(){int v=transform<4?refX:refY;return (transform<4?(transform&2)!=0:(transform&1)!=0)?width-1-v:v;}
    private int offsetY(){int v=transform<4?refY:refX;return (transform<4?(transform&1)!=0:(transform&2)!=0)?height-1-v:v;}
    public int getRefPixelX(){return x+offsetX();}
    public int getRefPixelY(){return y+offsetY();}
    public void setRefPixelPosition(int x,int y){setPosition(x-offsetX(),y-offsetY());}
    public void setTransform(int t){
        if(t<0||t>7)throw new IllegalArgumentException();
        int rx=getRefPixelX(),ry=getRefPixelY();
        transform=t;width=t<4?fw:fh;height=t<4?fh:fw;
        setRefPixelPosition(rx,ry);
    }
    public int getRawFrameCount(){return cols*(image.getHeight()/fh);}
    public int getFrameSequenceLength(){return sequence==null?getRawFrameCount():sequence.length;}
    public int getFrame(){return index;}
    public void setFrame(int frame){
        if(frame<0||frame>=getFrameSequenceLength())throw new IndexOutOfBoundsException();
        index=frame;
    }
    public void setFrameSequence(int[] frames){
        if(frames!=null){
            if(frames.length==0)throw new IllegalArgumentException();
            for(int i:frames)if(i<0||i>=getRawFrameCount())throw new ArrayIndexOutOfBoundsException();
        }
        sequence=frames==null?null:frames.clone();index=0;
    }
    public void nextFrame(){index=(index+1)%getFrameSequenceLength();}
    public void prevFrame(){index=(index+getFrameSequenceLength()-1)%getFrameSequenceLength();}
    public void paint(Graphics g){
        int i=sequence==null?index:sequence[index];
        if(isVisible())g.drawRegion(image,i%cols*fw,i/cols*fh,fw,fh,transform,x,y,Graphics.TOP|Graphics.LEFT);
    }
}
