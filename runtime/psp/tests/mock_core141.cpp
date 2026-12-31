// Tests frontend behavior only; does not emulate the PSP instruction set.
#include <libretro.h>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <cassert>
#include <cstring>
#include <fstream>
#include <string>
#include <vector>
#include <algorithm>

static retro_environment_t env;
static retro_video_refresh_t video;
static retro_audio_sample_batch_t audio;
static retro_input_state_t input;
static retro_hw_render_callback hw;
static std::string save,boot;
static bool software;
static std::vector<uint32_t> softwarePixels(480*272);
static bool initialized=false,loaded=false,graphics=false,green=false;
extern "C" {
const char *forja_mock_option(const char *key){
    retro_variable var={key,nullptr};
    return env(RETRO_ENVIRONMENT_GET_VARIABLE,&var)?var.value:"";
}
void forja_mock_audio(){
    std::vector<int16_t> stereo(16000,42);
    assert(audio(stereo.data(),8000)==8000);
}
unsigned retro_api_version(){return RETRO_API_VERSION;}
void retro_get_system_info(retro_system_info *i){*i={};i->need_fullpath=true;i->library_name="PPSSPP";}
void retro_set_environment(retro_environment_t fn){
    env=fn;
    unsigned version=99;
    assert(env(RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION,&version)&&version==0);
    retro_variable vars[]={{"ppsspp_cpu_core","CPU; JIT|IR JIT|Interpreter"},{nullptr,nullptr}};
    assert(env(RETRO_ENVIRONMENT_SET_VARIABLES,vars));
    vars[0].value=nullptr;
    retro_variable backend={"ppsspp_backend",nullptr};
    assert(env(RETRO_ENVIRONMENT_GET_VARIABLE,&backend));
    const bool sw=std::string(backend.value)=="none";
    assert(env(RETRO_ENVIRONMENT_GET_VARIABLE,vars)&&std::string(vars[0].value)==(sw?"IR JIT":"JIT"));
    bool jit=false;
    assert(env(RETRO_ENVIRONMENT_GET_JIT_CAPABLE,&jit)&&jit==!sw);
}
void retro_set_video_refresh(retro_video_refresh_t cb){video=cb;}
void retro_set_audio_sample(retro_audio_sample_t){}
void retro_set_audio_sample_batch(retro_audio_sample_batch_t cb){audio=cb;}
void retro_set_input_poll(retro_input_poll_t){}
void retro_set_input_state(retro_input_state_t cb){input=cb;}
void retro_init(){
    assert(!initialized&&env(RETRO_ENVIRONMENT_GET_INPUT_BITMASKS,nullptr));
    const char *s=nullptr,*d=nullptr;
    assert(env(RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY,&s)&&s);
    assert(env(RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY,&d)&&d&&std::string(s)!=d);
    save=std::string(d)+"/PSP/SAVEDATA/FORJA0141/probe.bin";
    boot=std::string(d)+"/PSP/SAVEDATA/FORJA0141/boot.bin";
    initialized=true;
}
bool retro_load_game(const retro_game_info *game){
    assert(initialized&&!loaded&&game&&game->path);
    std::ifstream file(game->path,std::ios::binary);
    char magic[4];assert(file.read(magic,sizeof magic)&&std::memcmp(magic,"\0PBP",4)==0);
    retro_pixel_format fmt=RETRO_PIXEL_FORMAT_XRGB8888;
    assert(env(RETRO_ENVIRONMENT_SET_PIXEL_FORMAT,&fmt));
    retro_variable backend={"ppsspp_backend",nullptr};
    assert(env(RETRO_ENVIRONMENT_GET_VARIABLE,&backend));
    software=std::string(backend.value)=="none";
    hw={};hw.context_type=RETRO_HW_CONTEXT_OPENGLES2;
    hw.context_reset=[](){
        assert(loaded&&!graphics&&eglGetCurrentContext()!=EGL_NO_CONTEXT);
        assert(hw.get_current_framebuffer()!=0&&hw.get_proc_address("glClear"));
        graphics=true;
    };
    hw.context_destroy=[](){
        assert(loaded&&graphics&&eglGetCurrentContext()!=EGL_NO_CONTEXT);
        graphics=false;
    };
    if(!software)assert(env(RETRO_ENVIRONMENT_SET_HW_RENDER,&hw));
    loaded=true;green=false;
    return true;
}
void retro_get_system_av_info(retro_system_av_info *i){
    *i={};i->geometry={480,272,480,272,480.f/272};i->timing={60,44100};
}
void retro_set_controller_port_device(unsigned p,unsigned d){assert(p==0&&d==RETRO_DEVICE_JOYPAD);}
void retro_run(){
    assert(loaded&&(software||graphics));
    {std::ofstream out(boot,std::ios::binary|std::ios::trunc);out<<"FORJA-BOOT-143\n";out.close();assert(out);}
    if(input(0,RETRO_DEVICE_JOYPAD,0,RETRO_DEVICE_ID_JOYPAD_MASK)&1){
        green=true;
        std::ofstream out(save,std::ios::binary|std::ios::trunc);
        out<<"FORJA-PSP-141\n";out.close();assert(out);
    }
    if(software){
        std::fill(softwarePixels.begin(),softwarePixels.end(),green?0x0000ff00u:0x00ff0000u);
        video(softwarePixels.data(),480,272,480*4);
    }else{
        glBindFramebuffer(GL_FRAMEBUFFER,GLuint(hw.get_current_framebuffer()));
        glClearColor(green?0:1,green?1:0,0,1);glClear(GL_COLOR_BUFFER_BIT);
        video(RETRO_HW_FRAME_BUFFER_VALID,480,272,0);
    }
    int16_t samples[64]={};assert(audio(samples,32)==32);
}
bool retro_forja_ready148(){return loaded&&(software||graphics);}
size_t retro_serialize_size(){assert(loaded);return 4;}
bool retro_serialize(void *bytes,size_t n){if(n!=4)return false;uint32_t state=green?1:0;std::memcpy(bytes,&state,4);return true;}
bool retro_unserialize(const void *bytes,size_t n){if(n!=4)return false;uint32_t state;std::memcpy(&state,bytes,4);if(state>1)return false;green=state!=0;return true;}
void retro_unload_game(){assert(loaded&&!graphics);loaded=false;}
void retro_deinit(){assert(initialized&&!loaded&&!graphics);initialized=false;}
}
