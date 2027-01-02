package com.nokia.mid.ui;
public interface DirectGraphics {
    int TYPE_USHORT_4444_ARGB=4444,TYPE_USHORT_565_RGB=565,TYPE_USHORT_444_RGB=444;
    int FLIP_HORIZONTAL=8192,FLIP_VERTICAL=16384,ROTATE_90=90,ROTATE_180=180,ROTATE_270=270;
    void setARGBColor(int color);
    void drawPixels(short[] pixels,boolean alpha,int offset,int scan,int x,int y,int w,int h,int manipulation,int format);
}
