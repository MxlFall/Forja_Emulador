// Host GLES3 test. Uses the project's mock_core141.cpp and original PBP fixture.
#include "../core141.h"
#include <cassert>
#include <iostream>

static void pixel(int x,int y,int red,int green){
    GLubyte p[4]={};
    glReadPixels(x,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,p);
    assert(glGetError()==GL_NO_ERROR);
    assert(p[0]==red&&p[1]==green&&p[2]==0&&p[3]==255);
}

int main(int argc,char **argv){
    assert(argc==5);
    forja_psp::Core141 c;
    c.open(argv[1],argv[2],argv[3],argv[4]);
    c.run(0,0,0,true);
    assert(c.hasFrame()&&c.hasGpuFrame()&&c.width()==480&&c.height()==272);
    std::vector<uint32_t> pixels(480*272);
    c.copyFrame(pixels.data(),pixels.size());
    assert(pixels[0]==0xffff0000);
    c.run(1,0,0,false);
    assert(!c.hasFrame()&&c.hasGpuFrame()&&c.audioFrames()==32);
    assert(!c.present(EGLNativeWindowType{}));
    c.screenshot(pixels.data(),pixels.size());
    assert(pixels[0]==0xff00ff00); // New frame even without regular CPU copies.
    GLint source=0;
    glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&source);
    assert(source!=0);
    glEnable(GL_SCISSOR_TEST);glScissor(0,0,480,136);
    glClearColor(1,0,0,0);glClear(GL_COLOR_BUFFER_BIT);
    glColorMask(GL_FALSE,GL_TRUE,GL_FALSE,GL_FALSE);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    for(bool bottomLeft:{false,true}){
        // A square source crop produces black bars on the 480x272 pbuffer.
        assert(forja_psp::blit155(source,272,272,bottomLeft,480,272));
        GLint draw=-1,read=-1;
        glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&draw);
        glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&read);
        GLboolean mask[4];glGetBooleanv(GL_COLOR_WRITEMASK,mask);
        assert(draw==source&&read==0&&glIsEnabled(GL_SCISSOR_TEST));
        assert(!mask[0]&&mask[1]&&!mask[2]&&!mask[3]);
        pixel(103,130,0,0);pixel(376,130,0,0);
        pixel(104,20,bottomLeft?255:0,bottomLeft?0:255);
        pixel(375,250,bottomLeft?0:255,bottomLeft?255:0);
    }
    c.close();
    std::cout<<"PASS GPU frame, input/audio without readback, capture, bars, opacity, orientation and GL state\n";
}
