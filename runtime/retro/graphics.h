// Mupen64Plus-Next owns its GL state. The worker owns an offscreen context so
// destroying a SurfaceView during rotation does not destroy core resources.
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <cstdarg>
#include <cstdio>
#ifdef __ANDROID__
#include <android/native_window_jni.h>
#endif

struct Graphics {
    EGLDisplay display=EGL_NO_DISPLAY;
    EGLSurface surface=EGL_NO_SURFACE;
    EGLContext context=EGL_NO_CONTEXT;
    EGLConfig config=nullptr;
#ifdef __ANDROID__
    EGLSurface window=EGL_NO_SURFACE;
    GLuint staging=0,color=0;
    unsigned width=0,height=0;
    bool canPresent=false;
#endif
    retro_hw_render_callback hw{};
    bool running=false;
    static uintptr_t framebuffer(){return 0;} // default framebuffer of the pbuffer
    static retro_proc_address_t resolve(const char *name){
        auto address=eglGetProcAddress(name);
        return address?address:reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT,name));
    }
    bool request(retro_hw_render_callback &cb){
        if(cb.context_type!=RETRO_HW_CONTEXT_OPENGLES3&&
           !(cb.context_type==RETRO_HW_CONTEXT_OPENGLES_VERSION&&cb.version_major==3))return false;
        if(!cb.context_reset)return false;
        cb.get_current_framebuffer=framebuffer;cb.get_proc_address=resolve;hw=cb;
        return true;
    }
    bool start(unsigned w,unsigned h){
        if(!hw.context_reset||!w||!h||w>1024||h>512)return false;
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if(display==EGL_NO_DISPLAY||!eglInitialize(display,nullptr,nullptr)||!eglBindAPI(EGL_OPENGL_ES_API))return false;
        EGLint attrs[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,0x40,
            EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,
            EGL_DEPTH_SIZE,24,EGL_STENCIL_SIZE,8,EGL_NONE};
        EGLint count=0;
#ifdef __ANDROID__
        // Keep the emulation context and pbuffer alive across rotations.
        // Prefer a config that can also post to the Android SurfaceView.
        attrs[1]=EGL_PBUFFER_BIT|EGL_WINDOW_BIT;
        canPresent=eglChooseConfig(display,attrs,&config,1,&count)&&count>0;
        if(!canPresent)count=0;
        attrs[1]=EGL_PBUFFER_BIT;
#endif
        if(!count&&(!eglChooseConfig(display,attrs,&config,1,&count)||!count))return false;
        EGLint size[]={EGL_WIDTH,int(w),EGL_HEIGHT,int(h),EGL_NONE};
        EGLint version[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
        surface=eglCreatePbufferSurface(display,config,size);
        context=eglCreateContext(display,config,EGL_NO_CONTEXT,version);
        if(surface==EGL_NO_SURFACE||context==EGL_NO_CONTEXT||!eglMakeCurrent(display,surface,surface,context))return false;
        glViewport(0,0,w,h);
        hw.context_reset();running=true;
        return true;
    }
    bool read(uint32_t *out,unsigned w,unsigned h){
        if(!running||eglGetCurrentContext()!=context)return false;
        GLint old=0,buffer=0;
        glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&old);
        glGetIntegerv(GL_PIXEL_PACK_BUFFER_BINDING,&buffer);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,0);glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,out);
        glBindBuffer(GL_PIXEL_PACK_BUFFER,buffer);glBindFramebuffer(GL_READ_FRAMEBUFFER,old);
        for(size_t i=0;i<size_t(w)*h;i++)out[i]|=0xff000000U;
        if(hw.bottom_left_origin)for(unsigned y=0;y<h/2;y++)
            std::swap_ranges(out+y*w,out+(y+1)*w,out+(h-y-1)*w);
        return true;
    }
#ifdef __ANDROID__
    void detach(){
        if(window!=EGL_NO_SURFACE)eglDestroySurface(display,window);
        window=EGL_NO_SURFACE;
    }

    // Both EGL surfaces have default framebuffer 0. Copy into a GPU-only
    // renderbuffer first so no blit ever aliases its source and destination.
    // Never change the framebuffer the core sees, or use a second GL thread.
    bool present(JNIEnv *env,jobject target,unsigned w,unsigned h,
                 int left,int top,int right,int bottom,bool smooth){
        if(!canPresent||!running||!w||!h||!target||eglGetCurrentContext()!=context)return false;
        const bool opening=window==EGL_NO_SURFACE;
        if(opening){
            ANativeWindow *native=ANativeWindow_fromSurface(env,target);
            if(!native)return false;
            window=eglCreateWindowSurface(display,config,native,nullptr);
            ANativeWindow_release(native);
            if(window==EGL_NO_SURFACE)return false;
        }
        EGLint heightPx=0;
        if(!eglQuerySurface(display,window,EGL_HEIGHT,&heightPx)||heightPx<=0)return false;
        // Distinguish a prior core error from errors in the presentation blits.
        for(int i=0;i<8;i++){
            GLenum error=glGetError();
            if(error==GL_NO_ERROR)break;
            std::fprintf(stderr,"N64 GL error before presentation: 0x%x\n",error);
        }
        GLint draw=0,read=0,rb=0;
        GLboolean mask[4];
        glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&draw);
        glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&read);
        glGetBooleanv(GL_COLOR_WRITEMASK,mask);
        GLboolean scissor=glIsEnabled(GL_SCISSOR_TEST);
        if(scissor)glDisable(GL_SCISSOR_TEST);
        glColorMask(GL_TRUE,GL_TRUE,GL_TRUE,GL_TRUE);
        if(!staging)glGenFramebuffers(1,&staging);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,staging);
        if(width!=w||height!=h){
            glGetIntegerv(GL_RENDERBUFFER_BINDING,&rb);
            if(!color)glGenRenderbuffers(1,&color);
            glBindRenderbuffer(GL_RENDERBUFFER,color);
            glRenderbufferStorage(GL_RENDERBUFFER,GL_RGBA8,w,h);
            glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,color);
            glBindRenderbuffer(GL_RENDERBUFFER,rb);
            width=w;height=h;
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
        bool ok=staging&&color&&glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
        if(ok){
            glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT,GL_NEAREST);
            ok=glGetError()==GL_NO_ERROR;
        }
        if(ok){
            ok=eglMakeCurrent(display,window,window,context);
            if(ok){
                // The audio clock and the worker already pace emulation.
                if(opening)eglSwapInterval(display,0);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,0);
                glBindFramebuffer(GL_READ_FRAMEBUFFER,staging);
                const GLfloat black[]={0,0,0,1};
                glClearBufferfv(GL_COLOR,0,black);
                // Android coordinates start at the top. Preserve the core's
                // declared origin, aspect, screen editor offsets and filter.
                glBlitFramebuffer(0,hw.bottom_left_origin?0:h,w,hw.bottom_left_origin?h:0,
                    left,heightPx-bottom,right,heightPx-top,GL_COLOR_BUFFER_BIT,smooth?GL_LINEAR:GL_NEAREST);
                // The offscreen core may use alpha internally. The final
                // image, like the CPU capture, must always be opaque.
                glColorMask(GL_FALSE,GL_FALSE,GL_FALSE,GL_TRUE);
                glClearBufferfv(GL_COLOR,0,black);
                ok=glGetError()==GL_NO_ERROR&&eglSwapBuffers(display,window);
                if(!eglMakeCurrent(display,surface,surface,context)){
                    running=false;return false;
                }
            }
        }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glColorMask(mask[0],mask[1],mask[2],mask[3]);
        if(scissor)glEnable(GL_SCISSOR_TEST);
        return ok;
    }
#endif
    void release(){
        if(display==EGL_NO_DISPLAY)return;
#ifdef __ANDROID__
        detach();
        if(staging)glDeleteFramebuffers(1,&staging);
        if(color)glDeleteRenderbuffers(1,&color);
#endif
        if(running&&hw.context_destroy)hw.context_destroy();
        running=false;
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
        if(context!=EGL_NO_CONTEXT)eglDestroyContext(display,context);
        if(surface!=EGL_NO_SURFACE)eglDestroySurface(display,surface);
        // Android's renderer uses the process EGL display too.
#ifndef __ANDROID__
        eglTerminate(display);
#endif
        eglReleaseThread();
        display=EGL_NO_DISPLAY;surface=EGL_NO_SURFACE;context=EGL_NO_CONTEXT;
    }
};
static void coreLog(retro_log_level level,const char *format,...){
#if !defined(__ANDROID__) && defined(FORJA_TRACE)
    va_list args;va_start(args,format);vfprintf(stderr,format,args);va_end(args);
#endif
}
