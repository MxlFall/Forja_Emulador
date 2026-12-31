// One instance, owned exclusively by the activity's emulation thread.
#include <jni.h>
#include <libretro.h>
#include <dlfcn.h>
#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>
#include <map>
#include <memory>
#include <new>
#include <string>
#include <vector>

#include "graphics.h"
namespace {
#define API \
 FN(retro_api_version) FN(retro_get_system_info) FN(retro_set_environment) \
 FN(retro_set_video_refresh) FN(retro_set_audio_sample) FN(retro_set_audio_sample_batch) \
 FN(retro_set_input_poll) FN(retro_set_input_state) FN(retro_init) FN(retro_load_game) \
 FN(retro_get_system_av_info) FN(retro_get_region) FN(retro_set_controller_port_device) \
 FN(retro_run) FN(retro_reset) FN(retro_serialize_size) FN(retro_serialize) \
 FN(retro_unserialize) FN(retro_get_memory_data) FN(retro_get_memory_size) \
 FN(retro_unload_game) FN(retro_deinit)
struct Session {
#define FN(name) decltype(&name) p_##name=nullptr;
    API
#undef FN
    Graphics graphics;
    int axis[2]={};
    int psAxes[6]={};
    unsigned second=0,rumble[4]={};
    std::string biosDir;
    retro_disk_control_callback discs{};
    jboolean keys[324]={};
    int mouse[4]={};
    bool tall=false,classic=false,ps1=false,n64=false,gb=false,gba=false,videoRead=true,freshVideo=false,hardwareFrame=false;
    void *lib=nullptr;
    bool init=false,loaded=false,stop=false;
    std::string folder,path;
    std::map<std::string,std::string> options;
    std::vector<char> rom;
    std::unique_ptr<uint8_t[]> state;
    size_t capacity=0;
    retro_system_av_info av{};
    retro_pixel_format fmt=RETRO_PIXEL_FORMAT_0RGB1555;
    unsigned width=0,height=0,mask=0;
    uint32_t *pixels=nullptr;
    int16_t samples[8192];
    size_t count=0;
    ~Session(){
        if(loaded)p_retro_unload_game();
        if(init)p_retro_deinit();
        graphics.release();
        if(lib)dlclose(lib);
    }
};
Session *g=nullptr;
bool rumble(unsigned port,enum retro_rumble_effect effect,uint16_t value){
    if(!g||port>=2||unsigned(effect)>1)return false;
    g->rumble[2*port+unsigned(effect)]=value;return true;
}
bool environment(unsigned cmd,void *data){
    switch(cmd){
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if((!g->ps1&&!g->classic)||!data)return false;
            g->discs=*static_cast<retro_disk_control_callback*>(data);return true;
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:{
            if(!g->classic||!data)return false;
            auto *d=static_cast<retro_disk_control_ext_callback*>(data);
            g->discs={d->set_eject_state,d->get_eject_state,d->get_image_index,d->set_image_index,
                d->get_num_images,d->replace_image_index,d->add_image_index};
            return true;
        }
        case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION:
            if(!g->classic||!data)return false;
            *static_cast<unsigned*>(data)=1;return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER:return g->n64&&g->graphics.request(*static_cast<retro_hw_render_callback*>(data));
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:static_cast<retro_log_callback*>(data)->log=coreLog;return true;
        case RETRO_ENVIRONMENT_GET_JIT_CAPABLE:
#if defined(__ANDROID__) && (defined(__aarch64__) || defined(__arm__))
            *static_cast<bool*>(data)=true;
#else
            *static_cast<bool*>(data)=false;
#endif
            return true;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            if(!g->ps1)return false;
            static_cast<retro_rumble_interface*>(data)->set_rumble_state=rumble;return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            *static_cast<const char**>(data)=(g->ps1||g->classic)?g->biosDir.c_str():g->folder.c_str();return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            *static_cast<const char**>(data)=g->folder.c_str();return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:{
            auto fmt=*static_cast<retro_pixel_format*>(data);
            if(fmt!=RETRO_PIXEL_FORMAT_XRGB8888&&fmt!=RETRO_PIXEL_FORMAT_RGB565&&fmt!=RETRO_PIXEL_FORMAT_0RGB1555)return false;
            g->fmt=fmt;return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:*static_cast<bool*>(data)=true;return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        case RETRO_ENVIRONMENT_GET_OVERSCAN:*static_cast<bool*>(data)=false;return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY:g->av.geometry=*static_cast<retro_game_geometry*>(data);return true;
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:g->av=*static_cast<retro_system_av_info*>(data);return true;
        // Libretro v0 option negotiation. Both pinned cores supply the default first.
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:*static_cast<unsigned*>(data)=0;return true;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            for(auto v=static_cast<retro_variable*>(data);v&&v->key;v++){
                if(!v->value)continue;
                std::string spec=v->value;
                auto i=spec.find("; ");
                if(i!=spec.npos)g->options.emplace(v->key,spec.substr(i+2,spec.find('|',i)-i-2));
            }return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:{
            auto v=static_cast<retro_variable*>(data);
            if(!v||!v->key)return false;
            auto it=g->options.find(v->key);
            v->value=it==g->options.end()?nullptr:it->second.c_str();return v->value!=nullptr;
        }
        case RETRO_ENVIRONMENT_SHUTDOWN:g->stop=true;return true;
        default:return false;
    }
}
void video(const void *data,unsigned w,unsigned h,size_t pitch){
    if(!data||!g->pixels)return; // duplicate frame
    if(!w||!h||w>1024||h>(g->tall?1024u:512u)||(data!=RETRO_HW_FRAME_BUFFER_VALID&&pitch<w*(g->fmt==RETRO_PIXEL_FORMAT_XRGB8888?4:2))){g->stop=true;return;}
    // Only read a frame when the frontend will present or explicitly capture it.
    // The core still runs its video callback and all emulated frames.
    if(g->n64&&data==RETRO_HW_FRAME_BUFFER_VALID){
        g->hardwareFrame=true;
        g->width=w;g->height=h;
    }
    if((g->n64||g->ps1)&&!g->videoRead)return;
    g->width=w;g->height=h;
    if(data==RETRO_HW_FRAME_BUFFER_VALID){if(!g->graphics.read(g->pixels,w,h))g->stop=true;else g->freshVideo=true;return;}
    g->freshVideo=true;
    for(unsigned y=0;y<h;y++){
        auto src=static_cast<const uint8_t*>(data)+pitch*y;
        auto dst=g->pixels+y*w;
        if(g->fmt==RETRO_PIXEL_FORMAT_XRGB8888){
            for(unsigned x=0;x<w;x++){
                uint32_t c=reinterpret_cast<const uint32_t*>(src)[x];
                dst[x]=0xff000000|((c&255)<<16)|(c&0xff00)|((c>>16)&255);
            }
        }else{
            const bool green6=g->fmt==RETRO_PIXEL_FORMAT_RGB565;
            for(unsigned x=0;x<w;x++){
                unsigned c=reinterpret_cast<const uint16_t*>(src)[x];
                unsigned r=((c>>(green6?11:10))&31)*255/31;
                unsigned green=green6?((c>>5)&63)*255/63:((c>>5)&31)*255/31;
                dst[x]=0xff000000|r|(green<<8)|(((c&31)*255/31)<<16);
            }
        }
    }
}
size_t batch(const int16_t *p,size_t n){
    auto take=std::min(n,(8192-g->count)/2);
    if(take)memcpy(g->samples+g->count,p,take*4);
    g->count+=2*take;return take;
}
void sample(int16_t l,int16_t r){int16_t p[]={l,r};batch(p,1);}
int16_t input(unsigned port,unsigned device,unsigned index,unsigned id){
    if(g->tall&&!port&&!index){
        if(device==RETRO_DEVICE_KEYBOARD)return id<324?g->keys[id]:0;
        if(device==RETRO_DEVICE_MOUSE)return id<4?g->mouse[id]:0;
    }
    if(!port&&device==RETRO_DEVICE_ANALOG&&!index&&id<2)return g->axis[id];
    if(port>1||(port&&!g->ps1))return 0;
    if(g->ps1&&device==RETRO_DEVICE_ANALOG&&index<2&&id<2&&(port||index))
        return g->psAxes[4*port+2*index+id-2];
    if(device!=RETRO_DEVICE_JOYPAD||index)return 0;
    unsigned mask=port?g->second:g->mask;
    return id==RETRO_DEVICE_ID_JOYPAD_MASK?int16_t(mask):id<16?((mask>>id)&1):0;
}
struct Utf {
    JNIEnv *e;jstring s;const char *p;
    Utf(JNIEnv *e,jstring s):e(e),s(s),p(e->GetStringUTFChars(s,nullptr)){}
    ~Utf(){if(p)e->ReleaseStringUTFChars(s,p);}
};
void error(JNIEnv *e,const char *msg){e->ThrowNew(e->FindClass("java/io/IOException"),msg);}
size_t bytes(int id){
    if(!g||!g->loaded||id<0||id>2)return 0;
    return id==2?g->p_retro_serialize_size():g->p_retro_get_memory_size(id);
}
}
#define JNI(name) JNICALL Java_com_mxlfall_forja_RetroNative_##name
static void openSession(JNIEnv *e,jint system,jstring file,jstring dir,jint region,jint crop,jint palette,jobject frame,jstring bios){
    // Keep the existing 0..5 ABI. New engines must use an explicit, closed
    // allowlist and separate firmware and writable save directories.
    static const char *const cores[]={"libforja_nes.so","libforja_snes.so","libforja_n64.so","libforja_gb.so","libforja_gba.so","libforja_ps1.so","libforja_genesis.so","libforja_genesis.so","libforja_genesis.so","libforja_genesis.so","libforja_genesis.so","libforja_pico.so","libforja_atari.so","libforja_stella.so","libforja_prosystem.so","libforja_lynx.so","libforja_pce.so","libforja_pce.so","libforja_neo.so","libforja_ngp.so","libforja_ws.so","libforja_coleco.so","libforja_intv.so","libforja_mini.so","libforja_x68.so"};
    if(system<0||size_t(system)>=sizeof cores/sizeof *cores||(system>=6)!=(bios!=nullptr))return error(e,"Console desconhecido");
    if(g)return error(e,"Sessão ocupada");
    g=new Session();
    g->n64=system==2;
    g->gb=system==3;
    g->gba=system==4;
    g->ps1=system==5;
    const char *lib=cores[system];
    g->classic=system>=6;g->tall=system==24;
    if(bios)g->biosDir=Utf(e,bios).p;
    static const char *const sega[]={"sg-1000","master system","mega drive / genesis","game gear"};
    if(system>=6&&system<=9)g->options["genesis_plus_gx_system_hw"]=sega[system-6];
    if(system==24)g->options["px68k_joy_mouse"]=region?"enabled":"disabled";
    if(system==18)g->options["geolith_system_type"]=region?"aes":"mvs";
    g->lib=dlopen(lib,RTLD_NOW|RTLD_LOCAL);
    if(!g->lib)return error(e,"Biblioteca do console indisponível");
#define FN(name) if(!(g->p_##name=reinterpret_cast<decltype(&name)>(dlsym(g->lib,#name))))return error(e,"API incompleta: " #name);
    API
#undef FN
    if(g->p_retro_api_version()!=RETRO_API_VERSION)return error(e,"Versão Libretro incompatível");
    g->folder=Utf(e,dir).p;g->path=Utf(e,file).p;
    if(e->GetDirectBufferCapacity(frame)<1024*(system==24?1024:512)*4)return error(e,"Buffer inválido");
    g->pixels=static_cast<uint32_t*>(e->GetDirectBufferAddress(frame));
    if(g->n64){
        // Preserve the old profile IDs. Restore either framebuffer copy
        // independently by leaving its upstream default untouched.
        if(region==1||region==4)g->options["mupen64plus-EnableCopyColorToRDRAM"]="Off";
        if(region==1||region==3)g->options["mupen64plus-EnableCopyDepthToRDRAM"]="Off";
        g->options["mupen64plus-ThreadedRenderer"]="False";
        g->options["mupen64plus-alt-map"]="True";
        g->options["mupen64plus-pak1"]="memory";
        g->options["mupen64plus-43screensize"]=crop==2?"640x480":"320x240";
        g->options["mupen64plus-ForceDisableExtraMem"]=palette?"True":"False";
#if !defined(__ANDROID__) || !(defined(__aarch64__) || defined(__arm__))
        g->options["mupen64plus-cpucore"]="cached_interpreter";
#endif
    }
    if(g->gb){
        // Gambatte options for Game Boy / Game Boy Color
        if(palette==1)g->options["gambatte_gb_colorization"]="internal";
        else if(palette==2)g->options["gambatte_gb_colorization"]="disabled";
    }
    if(g->ps1){
        g->biosDir=g->path.substr(0,g->path.find_last_of('/'));
        g->options["pcsx_rearmed_vibration"]="enabled";
        g->options["pcsx_rearmed_memcard1"]="libretro";
        g->options["pcsx_rearmed_memcard2"]="shared";
        // PS1 uses the region argument for the firmware selected by the worker.
        g->options["pcsx_rearmed_bios"]=region==2?"openbios.bin":region==3?"forja-bios.bin":"HLE";
        g->options["pcsx_rearmed_dithering"]=crop==0?"disabled":"enabled";
        g->options["pcsx_rearmed_neon_enhancement_enable"]=crop==2?"enabled":"disabled";
    }
    if(g->gba){
        // The default Mednafen filenames include the randomized cache basename.
        // Use the stable, SHA-bound battery/RTC path owned by RetroSaves.
        g->options["gba_use_mednafen_save_method"]="libretro";
        g->options["gba_hle"]="enabled";
    }
    if(region==1||region==2){
        g->options["fceumm_region"]=region==1?"NTSC":"PAL";
        g->options["snes9x_region"]=region==1?"ntsc":"pal";
    }
    if(crop==1||crop==2){
        g->options["snes9x_overscan"]=crop==1?"disabled":"12_pixels";
        g->options["fceumm_overscan_v_top"]=crop==1?"0":"12";
        g->options["fceumm_overscan_v_bottom"]=crop==1?"0":"12";
    }
    if(palette==1||palette==2)g->options["fceumm_palette"]=palette==1?"rgb":"pal";
    g->p_retro_set_environment(environment);
    g->p_retro_set_video_refresh(video);
    g->p_retro_set_audio_sample(sample);g->p_retro_set_audio_sample_batch(batch);
    g->p_retro_set_input_poll([]{});g->p_retro_set_input_state(input);
    retro_system_info info{};g->p_retro_get_system_info(&info);
    g->p_retro_init();g->init=true;
    retro_game_info game{};game.path=g->path.c_str();
    if(!info.need_fullpath){
        std::ifstream f(game.path,std::ios::binary|std::ios::ate);
        auto len=f.tellg();
        size_t maxRom=system==18?128:g->classic?32:g->n64?64:g->gba?32:g->gb?8:17;
        if(len<=0||len>(long)maxRom*1024*1024)return error(e,"Tamanho da ROM inválido");
        g->rom.resize(size_t(len));f.seekg(0);
        if(!f.read(g->rom.data(),len))return error(e,"Leitura incompleta");
        game.data=g->rom.data();game.size=g->rom.size();
    }
    if(!g->p_retro_load_game(&game))return error(e,"ROM ou placa não suportada pelo núcleo");
    g->loaded=true;
    unsigned pad=g->ps1&&palette?RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG,1):RETRO_DEVICE_JOYPAD;
    if(system==8||system==10)pad=RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,1);
    if(system==6||system==7||system==9)pad=RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD,2);
    g->p_retro_set_controller_port_device(0,pad);
    if(g->ps1)g->p_retro_set_controller_port_device(1,palette?RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG,1):RETRO_DEVICE_JOYPAD);
    g->p_retro_get_system_av_info(&g->av);
    if(g->n64){
        std::vector<char>().swap(g->rom); // locked Next copies its input in retro_load_game
        if(!g->graphics.start(g->av.geometry.base_width,g->av.geometry.base_height))
            return error(e,"Nintendo 64 requer OpenGL ES 3.0 e framebuffer compatível.");
    }
}
extern "C" JNIEXPORT void JNI(open)(JNIEnv *e,jclass,jint system,jstring file,jstring dir,jint region,jint crop,jint palette,jobject frame){
    openSession(e,system,file,dir,region,crop,palette,frame,nullptr);
}
extern "C" JNIEXPORT void JNI(openClassic)(JNIEnv *e,jclass,jint system,jstring file,jstring dir,jstring bios,jint mode,jobject frame){
    openSession(e,system,file,dir,mode,0,0,frame,bios);
}
extern "C" JNIEXPORT jint JNI(pads)(JNIEnv*,jclass,jint right,jint buttons,jint left2,jint right2){
    if(!g||!g->ps1)return 0;
    g->second=buttons;
    int i=0;
    for(int packed:{right,left2,right2}){
        g->psAxes[i++]=int16_t(packed>>16);g->psAxes[i++]=int16_t(packed);
    }
    return int(std::max(g->rumble[0],g->rumble[1])>>8)|(int(std::max(g->rumble[2],g->rumble[3])>>8)<<8);
}
extern "C" JNIEXPORT jint JNI(disc)(JNIEnv *e,jclass,jint index){
    if(!g||!g->loaded||(!g->ps1&&!g->classic)||!g->discs.get_num_images)return 0;
    auto &d=g->discs;
    int count=d.get_num_images();
    if(index<0)return count;
    if(index>=count||!d.set_eject_state||!d.set_image_index||!d.get_image_index||!d.set_eject_state(true)){
        error(e,"Falha ao abrir a bandeja.");return 0;
    }
    unsigned old=d.get_image_index();
    bool ok=d.set_image_index(index);
    if(!ok)d.set_image_index(old);
    if(!d.set_eject_state(false)||!ok)error(e,"Falha ao inserir o disco.");
    return count;
}
extern "C" JNIEXPORT void JNI(av)(JNIEnv *e,jclass,jdoubleArray out){
    const auto &t=g->av.timing;
    jdouble a[]={t.fps,t.sample_rate,double(g->av.geometry.aspect_ratio),double(g->p_retro_get_region())};
    e->SetDoubleArrayRegion(out,0,4,a);
}
extern "C" JNIEXPORT void JNI(x68Input)(JNIEnv *e,jclass,jbooleanArray keys,jint dx,jint dy,jint buttons){
    if(!g||!g->tall||!keys||e->GetArrayLength(keys)!=324)return;
    e->GetBooleanArrayRegion(keys,0,324,g->keys);
    g->mouse[0]=std::clamp(dx,-32767,32767);g->mouse[1]=std::clamp(dy,-32767,32767);
    g->mouse[2]=buttons&1;g->mouse[3]=(buttons>>1)&1;
}
extern "C" JNIEXPORT void JNI(axis)(JNIEnv*,jclass,jint x,jint y){
    if(g){g->axis[0]=x;g->axis[1]=y;}
}
#ifdef __ANDROID__
extern "C" JNIEXPORT jboolean JNI(presentN64)(JNIEnv *e,jclass,jobject surface,jint l,jint t,jint r,jint b,jboolean smooth){
    if(!g||!g->n64)return false;
    if(g->graphics.present(e,surface,g->width,g->height,l,t,r,b,smooth))return true;
    if(!g->graphics.running)g->stop=true;
    g->graphics.detach();
    return false;
}
extern "C" JNIEXPORT void JNI(detachN64)(JNIEnv*,jclass){
    if(g&&g->n64)g->graphics.detach();
}
extern "C" JNIEXPORT jboolean JNI(snapshotN64)(JNIEnv*,jclass){
    return g&&g->n64&&g->width&&g->height&&g->graphics.read(g->pixels,g->width,g->height);
}
#endif
extern "C" JNIEXPORT void JNI(videoRead)(JNIEnv*,jclass,jboolean enabled){if(g)g->videoRead=enabled;}
extern "C" JNIEXPORT jint JNI(run)(JNIEnv *e,jclass,jint mask,jshortArray audio,jintArray geometry){
    g->mask=mask;g->count=0;g->freshVideo=false;g->hardwareFrame=false;
    g->p_retro_run();
    if(g->stop){error(e,"Sessão encerrada pelo núcleo");return 0;}
    // A hardware frame can be shown without refreshing the CPU pixel buffer.
    jint size[]={int(g->width),int(g->height),g->freshVideo?1:0,g->hardwareFrame?1:0};
    e->SetIntArrayRegion(geometry,0,std::min<jsize>(4,e->GetArrayLength(geometry)),size);
    if(g->count)e->SetShortArrayRegion(audio,0,g->count,g->samples);
    return g->count;
}
extern "C" JNIEXPORT jbyteArray JNI(get)(JNIEnv *e,jclass,jint id){
    size_t n=bytes(id);
    if(!n)return nullptr;
    if(n>24*1024*1024){error(e,"Memória acima do limite");return nullptr;}
    std::vector<uint8_t> buffer;
    void *p;
    if(id==2){
        buffer.resize(n);p=buffer.data();
        if(!g->p_retro_serialize(p,n)){error(e,"Falha ao salvar estado");return nullptr;}
    }else p=g->p_retro_get_memory_data(id);
    if(!p)return nullptr;
    auto a=e->NewByteArray(n);
    if(a)e->SetByteArrayRegion(a,0,n,static_cast<const jbyte*>(p));
    return a;
}
extern "C" JNIEXPORT jboolean JNI(put)(JNIEnv *e,jclass,jint id,jbyteArray data){
    size_t n=bytes(id);
    if(!data||!n||n>24*1024*1024||size_t(e->GetArrayLength(data))!=n)return false;
    auto p=e->GetByteArrayElements(data,nullptr);
    if(!p)return false;
    bool ok=true;
    if(id==2)ok=g->p_retro_unserialize(p,n);
    else if(auto dst=g->p_retro_get_memory_data(id))memcpy(dst,p,n);
    else ok=false;
    e->ReleaseByteArrayElements(data,p,JNI_ABORT);return ok;
}
extern "C" JNIEXPORT void JNI(reset)(JNIEnv*,jclass){g->mask=0;g->p_retro_reset();}
extern "C" JNIEXPORT void JNI(close)(JNIEnv*,jclass){delete g;g=nullptr;}
extern "C" JNIEXPORT jint JNI(probe)(JNIEnv*,jclass,jboolean counter){
    if(g&&g->ps1&&g->loaded&&g->p_retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM)>=0x20004){
        auto ram=static_cast<const uint32_t*>(g->p_retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
        return ram?int(ram[0x20000/4]):0;
    }
    if(!g||!g->n64||!g->p_retro_get_memory_data||!g->p_retro_get_memory_size||g->p_retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM)<0x2088)return 0;
    auto mem=static_cast<const uint32_t*>(g->p_retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    return mem?mem[0x2080/4+(counter?1:0)]:0;
}

// N64 snapshots exceed a 16 MiB Dalvik heap by themselves. Only the worker
// borrows this buffer. Dispose it before returning to the frame loop.
extern "C" JNIEXPORT jobject JNI(stateBuffer)(JNIEnv *e,jclass,jboolean capture){
    size_t size=bytes(2);
    if(!size||size>24*1024*1024||g->state)return nullptr;
    g->state.reset(new(std::nothrow) uint8_t[size]());
    if(!g->state)return nullptr;
    g->capacity=size;
    if(capture&&!g->p_retro_serialize(g->state.get(),size))return nullptr;
    return e->NewDirectByteBuffer(g->state.get(),size);
}
extern "C" JNIEXPORT void JNI(applyState)(JNIEnv *e,jclass){
    if(!g||!g->state||bytes(2)!=g->capacity)return error(e,"Estado sem dados.");
    auto old=std::unique_ptr<uint8_t[]>(new(std::nothrow) uint8_t[g->capacity]());
    if(!old||!g->p_retro_serialize(old.get(),g->capacity))return error(e,"Falha ao proteger o estado atual.");
    if(!g->p_retro_unserialize(g->state.get(),g->capacity)){
        if(!g->p_retro_unserialize(old.get(),g->capacity)){
            g->stop=true;
            e->ThrowNew(e->FindClass("java/lang/IllegalStateException"),"Falha ao recuperar o estado.");
        }else error(e,"Estado rejeitado.");
    }
}
extern "C" JNIEXPORT void JNI(releaseState)(JNIEnv*,jclass){
    if(g){g->state.reset();g->capacity=0;}
}
