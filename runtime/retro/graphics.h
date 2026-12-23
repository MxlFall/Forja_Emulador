// Mupen64Plus-Next owns its GL state. The worker owns an offscreen context so
// destroying a SurfaceView during rotation does not destroy core resources.
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <cstdarg>
#include <cstdio>
#include <dlfcn.h>

// Diagnostic only (ForjaCloseTrace). Resolves __android_log_print at runtime,
// so the native build needs no new link flags. Does not change behaviour.
inline void forjaTrace117(const char *message){
    typedef int (*LogPrint)(int, const char*, const char*, ...);
    static LogPrint print=reinterpret_cast<LogPrint>(dlsym(RTLD_DEFAULT,"__android_log_print"));
    if(!print){
        if(void *lib=dlopen("liblog.so",RTLD_NOW))print=reinterpret_cast<LogPrint>(dlsym(lib,"__android_log_print"));
    }
    if(print)print(4,"ForjaCloseTrace","%s",message);
}

struct Graphics {
    EGLDisplay display=EGL_NO_DISPLAY;
    EGLSurface surface=EGL_NO_SURFACE;
    EGLContext context=EGL_NO_CONTEXT;
    retro_hw_render_callback hw{};
    bool running=false;
    static uintptr_t framebuffer(){return 0;} // default framebuffer of the pbuffer
    static retro_proc_address_t resolve(const char *name){
        auto address=eglGetProcAddress(name);
        return address?address:reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT,name));
    }
    bool request(retro_hw_render_callback &cb){
        if(cb.context_type!=RETRO_HW_CONTEXT_OPENGLES2&&cb.context_type!=RETRO_HW_CONTEXT_OPENGLES3&&
           !(cb.context_type==RETRO_HW_CONTEXT_OPENGLES_VERSION&&cb.version_major==3))return false;
        if(!cb.context_reset)return false;
        cb.get_current_framebuffer=framebuffer;cb.get_proc_address=resolve;hw=cb;
        return true;
    }
    bool start(unsigned w,unsigned h){
        if(!hw.context_reset||!w||!h||w>1024||h>544)return false;
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if(display==EGL_NO_DISPLAY||!eglInitialize(display,nullptr,nullptr)||!eglBindAPI(EGL_OPENGL_ES_API))return false;
        EGLint attrs[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,0x40,
            EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,
            EGL_DEPTH_SIZE,24,EGL_STENCIL_SIZE,8,EGL_NONE};
        EGLConfig config;EGLint count=0;
        if(!eglChooseConfig(display,attrs,&config,1,&count)||!count)return false;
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
    void release(){
        if(display==EGL_NO_DISPLAY){forjaTrace117("native graphics release skipped: no display");return;}
        if(running&&hw.context_destroy){
            forjaTrace117("native graphics context_destroy begin");
            hw.context_destroy();
            forjaTrace117("native graphics context_destroy end");
        }else forjaTrace117("native graphics context_destroy NOT called (running=false or callback cleared)");
        running=false;
        forjaTrace117("native graphics eglMakeCurrent(none) begin");
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
        forjaTrace117("native graphics eglMakeCurrent(none) end");
        if(context!=EGL_NO_CONTEXT){forjaTrace117("native graphics eglDestroyContext begin");eglDestroyContext(display,context);forjaTrace117("native graphics eglDestroyContext end");}
        if(surface!=EGL_NO_SURFACE){forjaTrace117("native graphics eglDestroySurface begin");eglDestroySurface(display,surface);forjaTrace117("native graphics eglDestroySurface end");}
        // Android's renderer uses the process EGL display too.
#ifndef __ANDROID__
        eglTerminate(display);
#endif
        forjaTrace117("native graphics eglReleaseThread begin");
        eglReleaseThread();
        forjaTrace117("native graphics eglReleaseThread end");
        display=EGL_NO_DISPLAY;surface=EGL_NO_SURFACE;context=EGL_NO_CONTEXT;
    }
};
static void coreLog(retro_log_level level,const char *format,...){
#if !defined(__ANDROID__) && defined(FORJA_TRACE)
    va_list args;va_start(args,format);vfprintf(stderr,format,args);va_end(args);
#endif
}
