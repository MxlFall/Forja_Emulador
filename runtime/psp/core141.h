#pragma once
// PSP-only frontend. Single instance on one worker. State operations are
// bounded and synchronous; callers must validate state identity and trust.
#include <libretro.h>
#include <EGL/egl.h>
#include "presentation155.h"
#include <algorithm>
#include <atomic>
#include <cstdarg>
#include <cstdio>
#include <cstdint>
#include <cstring>
#include <cmath>
#include <dlfcn.h>
#include <map>
#include <stdexcept>
#include <string>
#include <thread>
#include <vector>

namespace forja_psp {
constexpr unsigned WIDTH=480, HEIGHT=272;
#define PSP_API(X) X(retro_api_version) X(retro_get_system_info) X(retro_set_environment) \
 X(retro_set_video_refresh) X(retro_set_audio_sample) X(retro_set_audio_sample_batch) \
 X(retro_set_input_poll) X(retro_set_input_state) X(retro_init) X(retro_load_game) \
 X(retro_get_system_av_info) X(retro_set_controller_port_device) X(retro_run) \
 X(retro_unload_game) X(retro_deinit) X(retro_serialize_size) X(retro_serialize) X(retro_unserialize)
class Core141 {
    inline static Core141 *active=nullptr;
#define FN(f) decltype(&f) f##_ptr=nullptr;
    PSP_API(FN)
#undef FN
    bool (*ready148_ptr)()=nullptr;
    size_t reservedStateSize=0;
    void *lib=nullptr;
    bool attempted=false,initialized=false,loaded=false,renderReady=false;
    bool software=false;
    GLuint outputFbo=0,outputTexture=0,outputDepth=0;
    std::atomic<unsigned> logLines{0};
    std::thread::id owner;
    EGLDisplay display=EGL_NO_DISPLAY;
    EGLSurface surface=EGL_NO_SURFACE,window=EGL_NO_SURFACE;
    EGLConfig config=nullptr;
    bool canPresent=false,gpuFrame=false;
    EGLContext context=EGL_NO_CONTEXT;
    retro_hw_render_callback hw{};
    std::string system,save,path;
    std::map<std::string,std::string> vars;
    std::atomic<bool> stopped{false};
    std::atomic<unsigned> mask{0};
    std::atomic<int> ax{0},ay{0};
    bool readFrame=true, fresh=false;
    unsigned frameW=0,frameH=0;
    std::vector<uint32_t> frame;
    // PPSSPP may batch audio across several vblanks when its renderer
    // skips frames. Allow 10 vblanks at 48 kHz with room for mixer blocks.
    static constexpr size_t PCM_SAMPLES=32768;
    std::vector<int16_t> pcm;
    retro_system_av_info av{};
    static bool geometryOk(const retro_game_geometry &g){
        return g.base_width>0&&g.base_height>0&&g.base_width<=WIDTH&&g.base_height<=HEIGHT&&
            g.max_width<=WIDTH&&g.max_height<=HEIGHT;
    }
    static uintptr_t framebuffer(){return active->outputFbo;}
    static retro_proc_address_t proc(const char *n){
        auto addr=eglGetProcAddress(n);
        return addr?addr:reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT,n));
    }
    static void log(retro_log_level level,const char *format,...){
        if(level<RETRO_LOG_INFO)return;
        if(active->logLines.fetch_add(1)>=1500)return;
        va_list args;va_start(args,format);std::vfprintf(stderr,format,args);va_end(args);
    }
    static bool environment(unsigned cmd,void *data){
        auto &s=*active;
        switch(cmd){
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:return true; // upstream passes nullptr
        case RETRO_ENVIRONMENT_SHUTDOWN:s.stopped=true;return true;
        default:break;
        }
        if(!data)return false;
        switch(cmd){
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:static_cast<retro_log_callback*>(data)->log=log;return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:*static_cast<const char**>(data)=s.system.c_str();return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:*static_cast<const char**>(data)=s.save.c_str();return true;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:*static_cast<retro_hw_context_type*>(data)=RETRO_HW_CONTEXT_OPENGLES3;return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER:{
            auto &r=*static_cast<retro_hw_render_callback*>(data);
            if(s.software||s.renderReady||s.hw.context_reset||!r.context_reset||!r.context_destroy||
                (r.context_type!=RETRO_HW_CONTEXT_OPENGLES2&&r.context_type!=RETRO_HW_CONTEXT_OPENGLES3&&
                !(r.context_type==RETRO_HW_CONTEXT_OPENGLES_VERSION&&r.version_major==3)))return false;
            r.get_current_framebuffer=framebuffer;r.get_proc_address=proc;s.hw=r;return true;
        }
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:return *static_cast<retro_pixel_format*>(data)==RETRO_PIXEL_FORMAT_XRGB8888;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:*static_cast<bool*>(data)=true;return true;
        case RETRO_ENVIRONMENT_GET_OVERSCAN:
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:*static_cast<bool*>(data)=false;return true;
        case RETRO_ENVIRONMENT_GET_JIT_CAPABLE:*static_cast<bool*>(data)=!s.software;return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:*static_cast<unsigned*>(data)=0;return true;
        case RETRO_ENVIRONMENT_GET_MESSAGE_INTERFACE_VERSION:*static_cast<unsigned*>(data)=0;return true;
        case RETRO_ENVIRONMENT_SET_MESSAGE:return true;
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:return true;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            for(auto v=static_cast<retro_variable*>(data);v&&v->key;v++){
                if(!v->value)continue;
                std::string spec=v->value;auto i=spec.find("; ");
                if(i!=spec.npos)s.vars.emplace(v->key,spec.substr(i+2,spec.find('|',i+2)-i-2));
            }return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:{
            auto v=static_cast<retro_variable*>(data);if(!v->key)return false;
            auto i=s.vars.find(v->key);v->value=i==s.vars.end()?nullptr:i->second.c_str();return v->value!=nullptr;
        }
        case RETRO_ENVIRONMENT_SET_GEOMETRY:return geometryOk(*static_cast<retro_game_geometry*>(data));
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:return geometryOk(static_cast<retro_system_av_info*>(data)->geometry);
        default:return false;
        }
    }
    static void pickPixels(const void *data,unsigned w,unsigned h,size_t pitch){
        auto &s=*active;
        if(!data)return;
        if(!s.renderReady||std::this_thread::get_id()!=s.owner||!w||!h||w>WIDTH||h>HEIGHT){s.stopped=true;return;}
        if(s.software){
            if(data==RETRO_HW_FRAME_BUFFER_VALID||pitch<w*4||pitch>4096*4||pitch%4){s.stopped=true;return;}
            if(!s.readFrame)return;
            for(unsigned y=0;y<h;y++)for(unsigned x=0;x<w;x++){
                const auto *p=static_cast<const uint8_t*>(data)+y*pitch+x*4;
                s.frame[y*w+x]=uint32_t(p[2])|(uint32_t(p[1])<<8)|(uint32_t(p[0])<<16)|0xff000000u;
            }
            s.frameW=w;s.frameH=h;s.fresh=true;return;
        }
        if(eglGetCurrentContext()!=s.context||data!=RETRO_HW_FRAME_BUFFER_VALID){s.stopped=true;return;}
        s.gpuFrame=true;s.frameW=w;s.frameH=h;
        if(!s.readFrame)return;
        s.readOutput();
    }
    void readOutput(){
        const unsigned w=frameW,h=frameH;
        GLint oldFbo=0,oldBuffer=0,oldAlign=0,oldRow=0,oldX=0,oldY=0;
        glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&oldFbo);glGetIntegerv(GL_PIXEL_PACK_BUFFER_BINDING,&oldBuffer);
        glGetIntegerv(GL_PACK_ALIGNMENT,&oldAlign);glGetIntegerv(GL_PACK_ROW_LENGTH,&oldRow);
        glGetIntegerv(GL_PACK_SKIP_PIXELS,&oldX);glGetIntegerv(GL_PACK_SKIP_ROWS,&oldY);
        GLint oldRead=0;
        glBindFramebuffer(GL_READ_FRAMEBUFFER,outputFbo);glGetIntegerv(GL_READ_BUFFER,&oldRead);
        glReadBuffer(GL_COLOR_ATTACHMENT0);glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
        glPixelStorei(GL_PACK_ALIGNMENT,4);glPixelStorei(GL_PACK_ROW_LENGTH,0);
        glPixelStorei(GL_PACK_SKIP_PIXELS,0);glPixelStorei(GL_PACK_SKIP_ROWS,0);
        // Clear stale GL errors before checking the bounded read itself.
        for(int i=0;i<8&&glGetError()!=GL_NO_ERROR;i++){}
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,frame.data());
        GLenum result=glGetError();
        glPixelStorei(GL_PACK_ALIGNMENT,oldAlign);glPixelStorei(GL_PACK_ROW_LENGTH,oldRow);
        glPixelStorei(GL_PACK_SKIP_PIXELS,oldX);glPixelStorei(GL_PACK_SKIP_ROWS,oldY);
        glReadBuffer(oldRead);glBindBuffer(GL_PIXEL_PACK_BUFFER,oldBuffer);glBindFramebuffer(GL_READ_FRAMEBUFFER,oldFbo);
        if(result!=GL_NO_ERROR){stopped=true;return;}
        if(hw.bottom_left_origin)for(unsigned y=0;y<h/2;y++)std::swap_ranges(frame.begin()+y*w,frame.begin()+(y+1)*w,frame.begin()+(h-y-1)*w);
        fresh=true;
    }
    static size_t audioBatch(const int16_t *samples,size_t frames){
        auto &s=*active;
        if(std::this_thread::get_id()!=s.owner){s.stopped=true;return 0;}
        if(frames>(PCM_SAMPLES-s.pcm.size())/2||(frames&&!samples)){
            s.stopped=true;return 0;
        }
        if(frames)s.pcm.insert(s.pcm.end(),samples,samples+frames*2);
        return frames;
    }
    static void audioSample(int16_t l,int16_t r){int16_t p[]={l,r};audioBatch(p,1);}
    static int16_t input(unsigned port,unsigned device,unsigned index,unsigned id){
        if(port||index)return 0;
        auto &s=*active;
        if(device==RETRO_DEVICE_ANALOG&&id<2)return int16_t(id?s.ay.load():s.ax.load());
        if(device!=RETRO_DEVICE_JOYPAD)return 0;
        unsigned bits=s.mask.load();
        return id==RETRO_DEVICE_ID_JOYPAD_MASK?int16_t(bits):id<16?int16_t((bits>>id)&1):0;
    }
    void onOwner()const{if(owner!=std::this_thread::get_id())throw std::runtime_error("PSP worker mismatch");}
    void startGraphics(){
        if(!hw.context_reset)throw std::runtime_error("PPSSPP did not negotiate GL");
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if(display==EGL_NO_DISPLAY||!eglInitialize(display,nullptr,nullptr)||!eglBindAPI(EGL_OPENGL_ES_API))throw std::runtime_error("PSP EGL display unavailable");
        EGLint attrs[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT|EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,0x40,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,24,EGL_STENCIL_SIZE,8,EGL_NONE};
        EGLint count=0;
        canPresent=eglChooseConfig(display,attrs,&config,1,&count)&&count==1;
        if(!canPresent){
            attrs[1]=EGL_PBUFFER_BIT;
            if(!eglChooseConfig(display,attrs,&config,1,&count)||count!=1)throw std::runtime_error("PSP GLES3 config unavailable");
        }
        const EGLint dimensions[]={EGL_WIDTH,int(WIDTH),EGL_HEIGHT,int(HEIGHT),EGL_NONE},version[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
        surface=eglCreatePbufferSurface(display,config,dimensions);context=eglCreateContext(display,config,EGL_NO_CONTEXT,version);
        if(surface==EGL_NO_SURFACE||context==EGL_NO_CONTEXT||!eglMakeCurrent(display,surface,surface,context))throw std::runtime_error("PSP EGL context unavailable");
        // Libretro supplies its own FBO, not the platform default surface.
        // PPSSPP queries this handle for every frame via SetRenderTarget.
        glGenFramebuffers(1,&outputFbo);glBindFramebuffer(GL_FRAMEBUFFER,outputFbo);
        glGenTextures(1,&outputTexture);glBindTexture(GL_TEXTURE_2D,outputTexture);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,WIDTH,HEIGHT,0,GL_RGBA,GL_UNSIGNED_BYTE,nullptr);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,outputTexture,0);
        glGenRenderbuffers(1,&outputDepth);glBindRenderbuffer(GL_RENDERBUFFER,outputDepth);
        glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH24_STENCIL8,WIDTH,HEIGHT);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_STENCIL_ATTACHMENT,GL_RENDERBUFFER,outputDepth);
        if(!outputFbo||!outputTexture||!outputDepth||glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE||glGetError()!=GL_NO_ERROR)
            throw std::runtime_error("PSP GLES3 framebuffer incomplete");
        glViewport(0,0,WIDTH,HEIGHT);glClearColor(0,0,0,1);glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT|GL_STENCIL_BUFFER_BIT);
        glBindTexture(GL_TEXTURE_2D,0);glBindRenderbuffer(GL_RENDERBUFFER,0);
        hw.context_reset();renderReady=true;
    }
public:
    Core141():owner(std::this_thread::get_id()),frame(WIDTH*HEIGHT){pcm.reserve(PCM_SAMPLES);}
    Core141(const Core141&)=delete;Core141& operator=(const Core141&)=delete;
    ~Core141(){close();}
    void open(const std::string &library,const std::string &game,const std::string &assets,const std::string &memory,bool useSoftware=false,int profile=0){
        onOwner();if(active||attempted)throw std::runtime_error("PSP session already open or used");
        if(profile<0||profile>2)throw std::runtime_error("Invalid PSP profile");
        attempted=true;
        if(game.empty()||assets.empty()||memory.empty()||assets==memory)throw std::runtime_error("PSP directories not isolated");
        active=this;path=game;system=assets;save=memory;software=useSoftware;
        lib=dlopen(library.c_str(),RTLD_NOW|RTLD_LOCAL);
        if(!lib)throw std::runtime_error(std::string("Cannot load PSP core: ")+dlerror());
#define FN(f) if(!(f##_ptr=reinterpret_cast<decltype(&f)>(dlsym(lib,#f))))throw std::runtime_error("Missing PSP API: " #f);
        PSP_API(FN)
#undef FN
        ready148_ptr=reinterpret_cast<bool(*)()>(dlsym(lib,"retro_forja_ready148"));
        if(!ready148_ptr)throw std::runtime_error("Missing PSP readiness API");
        if(retro_api_version_ptr()!=RETRO_API_VERSION)throw std::runtime_error("PSP API revision mismatch");
        vars={{"ppsspp_backend",software?"none":"opengl"},{"ppsspp_internal_resolution","480x272"},{"ppsspp_software_rendering",software?"enabled":"disabled"},{"ppsspp_cpu_core",software?"IR JIT":"JIT"},{"ppsspp_fast_memory","disabled"},
              {"ppsspp_skip_buffer_effects","disabled"},{"ppsspp_cropto16x9","disabled"},{"ppsspp_frameskip","disabled"},{"ppsspp_auto_frameskip","disabled"},{"ppsspp_memstick_inserted","enabled"}};
        // Set variables BEFORE retro_set_environment. Never race the GLES
        // emulation thread by rewriting its configuration from the menu.
        // Preserve original defaults for software and the Original preset.
        if(!software&&profile!=0){
            const bool light=profile==2;
            vars["ppsspp_frameskip"]=light?"2":"1";
            vars["ppsspp_auto_frameskip"]="enabled";
            vars["ppsspp_frame_duplication"]="disabled";
            vars["ppsspp_texture_anisotropic_filtering"]=light?"disabled":"2x";
            vars["ppsspp_lower_resolution_for_effects"]=light?"Balanced":"Safe";
            if(light){
                vars["ppsspp_spline_quality"]="Low";
                vars["ppsspp_lazy_texture_caching"]="enabled";
            }
        }
        // The software path is explicit. Never fall back silently on GL errors.
        retro_set_environment_ptr(environment);retro_set_video_refresh_ptr(pickPixels);
        retro_set_audio_sample_ptr(audioSample);retro_set_audio_sample_batch_ptr(audioBatch);
        retro_set_input_poll_ptr([](){});retro_set_input_state_ptr(input);
        retro_system_info info{};retro_get_system_info_ptr(&info);
        if(!info.need_fullpath||!info.library_name||std::string(info.library_name)!="PPSSPP")throw std::runtime_error("Unexpected PSP core");
        retro_init_ptr();initialized=true;
        retro_game_info content{};content.path=path.c_str();
        if(!retro_load_game_ptr(&content))throw std::runtime_error("PSP core rejected fixture");
        loaded=true;retro_set_controller_port_device_ptr(0,RETRO_DEVICE_JOYPAD);retro_get_system_av_info_ptr(&av);
        if(!geometryOk(av.geometry)||!std::isfinite(av.timing.fps)||!std::isfinite(av.timing.sample_rate)||av.timing.fps<30||av.timing.fps>120||av.timing.sample_rate<8000||av.timing.sample_rate>192000)throw std::runtime_error("Unexpected PSP AV contract");
        if(software){if(hw.context_reset)throw std::runtime_error("Software proof negotiated GL");renderReady=true;}else startGraphics();
    }
    void run(unsigned keys,int x=0,int y=0,bool video=true){
        onOwner();if(!loaded||!renderReady||stopped)throw std::runtime_error("PSP is not running");
        reservedStateSize=0;
        mask=keys&0xffff;ax=std::clamp(x,-32767,32767);ay=std::clamp(y,-32767,32767);readFrame=video;
        fresh=false;gpuFrame=false;pcm.clear();retro_run_ptr();if(stopped)throw std::runtime_error("PSP core requested shutdown or invalid frame");
    }
    bool hasFrame()const{return fresh;}
    bool hasGpuFrame()const{return gpuFrame;}
    void screenshot(uint32_t *dest,size_t capacity){
        onOwner();
        if(!renderReady||software||!frameW||!frameH||stopped||eglGetCurrentContext()!=context)
            throw std::runtime_error("PSP GPU frame unavailable");
        fresh=false;readOutput();copyFrame(dest,capacity);
    }
    void detach() noexcept {
        if(window!=EGL_NO_SURFACE)eglDestroySurface(display,window);
        window=EGL_NO_SURFACE;
    }
    bool attached()const{return window!=EGL_NO_SURFACE;}
    bool present(EGLNativeWindowType target){
        onOwner();
        if(!canPresent||software||!renderReady||!frameW||!frameH||stopped||eglGetCurrentContext()!=context)return false;
        const bool opening=!attached();
        if(opening){
            if(!target)return false;
            window=eglCreateWindowSurface(display,config,target,nullptr);
            if(!attached())return false;
        }
        EGLint width=0,height=0;
        if(!eglQuerySurface(display,window,EGL_WIDTH,&width)||!eglQuerySurface(display,window,EGL_HEIGHT,&height)
                ||!eglMakeCurrent(display,window,window,context)){
            detach();return false;
        }
        if(opening)eglSwapInterval(display,0);
        for(int i=0;i<8;i++){
            GLenum e=glGetError();
            if(e==GL_NO_ERROR)break;
            std::fprintf(stderr,"PSP GL error before presentation: 0x%x\n",e);
        }
        bool ok=blit155(outputFbo,frameW,frameH,hw.bottom_left_origin,width,height)&&eglSwapBuffers(display,window);
        if(!eglMakeCurrent(display,surface,surface,context)){
            stopped=true;
            throw std::runtime_error("PSP EGL context could not be restored");
        }
        if(!ok)detach();
        return ok;
    }
    double fps()const{return av.timing.fps;}
    double sampleRate()const{return av.timing.sample_rate;}
    void copyFrame(uint32_t *dest,size_t capacity)const{
        onOwner();if(!dest||capacity<size_t(frameW)*frameH||!fresh)throw std::runtime_error("PSP frame buffer unavailable");
        // Android ARGB_8888 IntBuffer uses logical 0xAARRGGBB values;
        // the core buffer is packed as 0xAABBGGRR.
        for(size_t i=0;i<size_t(frameW)*frameH;i++){
            uint32_t p=frame[i];
            // The PSP display is opaque. Attachment alpha is not display opacity.
            dest[i]=0xff000000u|(p&0x0000ff00u)|((p&0xffu)<<16)|((p>>16)&0xffu);
        }
    }
    const int16_t *audioData()const{onOwner();return pcm.data();}
    void copyAudio(int16_t *dest,size_t capacity)const{
        onOwner();if(!dest||capacity<pcm.size())throw std::runtime_error("PSP audio buffer too small");
        std::copy(pcm.begin(),pcm.end(),dest);
    }
    static constexpr size_t MAX_STATE=128u*1024u*1024u;
    bool ready()const{onOwner();return loaded&&renderReady&&!stopped&&ready148_ptr&&ready148_ptr();}
    size_t stateSize(){
        reservedStateSize=0;
        if(!ready())throw std::runtime_error("PSP state unavailable");
        size_t count=retro_serialize_size_ptr();
        if(!count||count>MAX_STATE)throw std::runtime_error("PSP state size exceeds bound");
        reservedStateSize=count;return count;
    }
    void capture(void *out,size_t size){
        onOwner();const size_t reserved=reservedStateSize;reservedStateSize=0;
        if(!ready()||!out||!reserved||size!=reserved)throw std::runtime_error("PSP state reservation invalid");
        if(!retro_serialize_ptr(out,size))throw std::runtime_error("PSP native serialization rejected");
    }
    void restore(const void *bytes,size_t size){
        // Only app-created, identity-checked states are authorized by caller.
        onOwner();reservedStateSize=0;if(!ready()||!bytes||!size||size>MAX_STATE)
            throw std::runtime_error("PSP state unavailable");
        // Do not keep executing an indeterminate guest after a failed load.
        if(!retro_unserialize_ptr(bytes,size)){stopped=true;throw std::runtime_error("PSP state rejected; close session");}
    }
    uint32_t centerPixel()const{return frameW&&frameH?frame[(frameH/2)*frameW+frameW/2]:0;}
    size_t audioFrames()const{return pcm.size()/2;}
    unsigned width()const{return frameW;}unsigned height()const{return frameH;}
    void close() noexcept {
        if(active!=this)return;
        if(owner!=std::this_thread::get_id())std::terminate();
        // PPSSPP deletes ctx in retro_unload_game. Destroy must run first
        // while ctx exists and EGL is still current. No second callback later.
        detach();
        if(renderReady){if(!software)hw.context_destroy();renderReady=false;}
        if(loaded){retro_unload_game_ptr();loaded=false;}
        if(initialized){retro_deinit_ptr();initialized=false;}
        if(display!=EGL_NO_DISPLAY){
            if(eglGetCurrentContext()==context&&context!=EGL_NO_CONTEXT){
                if(outputFbo)glDeleteFramebuffers(1,&outputFbo);
                if(outputTexture)glDeleteTextures(1,&outputTexture);
                if(outputDepth)glDeleteRenderbuffers(1,&outputDepth);
            }
            eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
            if(context!=EGL_NO_CONTEXT)eglDestroyContext(display,context);
            if(surface!=EGL_NO_SURFACE)eglDestroySurface(display,surface);
#ifndef __ANDROID__
            eglTerminate(display);
#endif
            eglReleaseThread();
        }
        if(lib)dlclose(lib);
        lib=nullptr;active=nullptr;
    }
};
#undef PSP_API
}
