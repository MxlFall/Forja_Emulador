#pragma once
#include <GLES3/gl3.h>
#include <algorithm>
#include <cmath>

namespace forja_psp {
// The frontend owns the source FBO. Destination is the current EGL back
// buffer. Preserve the state cached by PPSSPP across frontend calls.
inline bool blit155(GLuint source,int w,int h,bool bottomLeft,int width,int height){
    if(!source||w<=0||h<=0||width<=0||height<=0)return false;
    const double scale=std::min(double(width)/w,double(height)/h);
    const int bw=std::max(1,int(std::round(w*scale))),bh=std::max(1,int(std::round(h*scale)));
    const int x=(width-bw)/2,y=(height-bh)/2;
    GLint read=0,draw=0,buffer=0;
    GLboolean mask[4];
    const GLboolean scissor=glIsEnabled(GL_SCISSOR_TEST);
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&read);
    glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&draw);
    glGetBooleanv(GL_COLOR_WRITEMASK,mask);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,source);
    glGetIntegerv(GL_READ_BUFFER,&buffer);
    glReadBuffer(GL_COLOR_ATTACHMENT0);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);
    if(scissor)glDisable(GL_SCISSOR_TEST);
    glColorMask(GL_TRUE,GL_TRUE,GL_TRUE,GL_TRUE);
    const GLfloat black[]={0,0,0,1};
    if(width!=bw||height!=bh)glClearBufferfv(GL_COLOR,0,black);
    glBlitFramebuffer(0,bottomLeft?0:h,w,bottomLeft?h:0,x,y,x+bw,y+bh,GL_COLOR_BUFFER_BIT,GL_LINEAR);
    // A PSP screen is opaque even if a title stores data in the alpha channel.
    glColorMask(GL_FALSE,GL_FALSE,GL_FALSE,GL_TRUE);
    glClearBufferfv(GL_COLOR,0,black);
    glColorMask(mask[0],mask[1],mask[2],mask[3]);
    if(scissor)glEnable(GL_SCISSOR_TEST);
    glReadBuffer(buffer);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
    return glGetError()==GL_NO_ERROR;
}
}
