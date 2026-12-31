package javax.microedition.lcdui;
import android.graphics.*;

public final class Font {
    public static final int FACE_SYSTEM=0,FACE_MONOSPACE=32,FACE_PROPORTIONAL=64,
        STYLE_PLAIN=0,STYLE_BOLD=1,STYLE_ITALIC=2,STYLE_UNDERLINED=4,SIZE_SMALL=8,SIZE_MEDIUM=0,SIZE_LARGE=16;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Font(int face,int style,int size){
        paint.setTypeface(Typeface.create(face==32?Typeface.MONOSPACE:Typeface.DEFAULT,style&3));
        paint.setUnderlineText((style&4)!=0);
        paint.setTextSize(size==8?11:size==16?18:14);
    }
    public static Font getDefaultFont(){return getFont(0,0,0);}
    public static Font getFont(int face,int style,int size){return new Font(face,style,size);}
    public int getHeight(){return paint.getFontMetricsInt(null);}
    public int getBaselinePosition(){return (int)Math.ceil(-paint.ascent());}
    public int stringWidth(String s){return Math.round(paint.measureText(s));}
    public int charWidth(char c){return stringWidth(String.valueOf(c));}
    public int charsWidth(char[] c,int off,int len){return stringWidth(new String(c,off,len));}
    public int substringWidth(String s,int off,int len){return stringWidth(s.substring(off,off+len));}
}
