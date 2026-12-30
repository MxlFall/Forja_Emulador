// Native PSP frontend bridge: all calls from the same Java emulation worker.
#include "core141.h"
#include <jni.h>
#include <android/native_window_jni.h>
#include <memory>
#include <mutex>
#include <limits>
using forja_psp::Core141;
namespace {
std::unique_ptr<Core141> core;
std::thread::id owner;
std::mutex gate;
void error(JNIEnv *env,const char *message){
    if(env->ExceptionCheck())return;
    jclass cls=env->FindClass("java/io/IOException");
    if(cls)env->ThrowNew(cls,message);
}
// JNI's modified UTF-8 is not valid filesystem UTF-8 for supplementary
// characters; Java supplies paths encoded with StandardCharsets.UTF_8.
std::string path(JNIEnv *env,jbyteArray bytes){
    if(!bytes)throw std::runtime_error("PSP path missing");
    auto length=env->GetArrayLength(bytes);
    if(length<=0||length>16384)throw std::runtime_error("PSP path invalid");
    std::string value(size_t(length),'\0');
    env->GetByteArrayRegion(bytes,0,length,reinterpret_cast<jbyte*>(value.data()));
    if(env->ExceptionCheck()||value[0]!='/'||value.find('\0')!=std::string::npos)throw std::runtime_error("PSP path invalid");
    return value;
}
Core141 &session(){
    if(!core||owner!=std::this_thread::get_id())throw std::runtime_error("PSP session/worker invalid");
    return *core;
}
void *buffer(JNIEnv *env,jobject dest,size_t minimum){
    if(!dest)throw std::runtime_error("PSP direct buffer missing");
    auto cap=env->GetDirectBufferCapacity(dest);
    void *addr=env->GetDirectBufferAddress(dest);
    if(!addr||cap<0||static_cast<uint64_t>(cap)<minimum)throw std::runtime_error("PSP direct buffer too small");
    return addr;
}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_open(
    JNIEnv *env,jclass,jbyteArray library,jbyteArray game,jbyteArray assets,jbyteArray memory,jboolean software){
    std::lock_guard<std::mutex> lock(gate);
    try{
        if(core)throw std::runtime_error("PSP session already active");
        auto next=std::make_unique<Core141>();
        next->open(path(env,library),path(env,game),path(env,assets),path(env,memory),software);
        owner=std::this_thread::get_id();core=std::move(next);
    }catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT jint JNICALL Java_com_mxlfall_forjaemulador_PspNative145_run(
    JNIEnv *env,jclass,jint keys,jint x,jint y,jboolean video,jobject pixels,jshortArray pcm,jintArray geometry){
    std::lock_guard<std::mutex> lock(gate);
    try{
        auto &c=session();
        auto *frame=static_cast<uint32_t*>(buffer(env,pixels,480u*272u*4u));
        if(!pcm||env->GetArrayLength(pcm)<8192||!geometry||env->GetArrayLength(geometry)<3)throw std::runtime_error("PSP audio/geometry arrays invalid");
        c.run(static_cast<unsigned>(keys),x,y,video);
        if(c.hasFrame())c.copyFrame(frame,480u*272u);
        jint shape[]={jint(c.width()),jint(c.height()),c.hasFrame()?1:0,c.hasGpuFrame()?1:0};
        env->SetIntArrayRegion(geometry,0,env->GetArrayLength(geometry)>=4?4:3,shape);
        auto count=c.audioFrames()*2;
        if(count){
            jshort *samples=env->GetShortArrayElements(pcm,nullptr);
            if(!samples)throw std::runtime_error("PSP audio storage unavailable");
            c.copyAudio(samples,8192);
            env->ReleaseShortArrayElements(pcm,samples,0);
        }
        return jint(count);
    }catch(const std::exception &e){error(env,e.what());return 0;}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_av(
    JNIEnv *env,jclass,jdoubleArray values){
    std::lock_guard<std::mutex> lock(gate);
    try{
        auto &c=session();if(!values||env->GetArrayLength(values)<2)throw std::runtime_error("PSP AV array invalid");
        jdouble result[]={c.fps(),c.sampleRate()};env->SetDoubleArrayRegion(values,0,2,result);
    }catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_mxlfall_forjaemulador_PspNative145_ready(
    JNIEnv *env,jclass){
    std::lock_guard<std::mutex> lock(gate);
    try{return session().ready()?JNI_TRUE:JNI_FALSE;}catch(const std::exception &e){error(env,e.what());return JNI_FALSE;}
}
extern "C" JNIEXPORT jint JNICALL Java_com_mxlfall_forjaemulador_PspNative145_stateSize(
    JNIEnv *env,jclass){
    std::lock_guard<std::mutex> lock(gate);
    try{return jint(session().stateSize());}catch(const std::exception &e){error(env,e.what());return 0;}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_capture(
    JNIEnv *env,jclass,jobject bytes,jint size){
    std::lock_guard<std::mutex> lock(gate);
    try{
        if(size<=0||static_cast<unsigned>(size)>Core141::MAX_STATE)throw std::runtime_error("PSP state invalid");
        session().capture(buffer(env,bytes,size),size);
    }catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_restore(
    JNIEnv *env,jclass,jobject bytes,jint size){
    std::lock_guard<std::mutex> lock(gate);
    try{
        if(size<=0||static_cast<unsigned>(size)>Core141::MAX_STATE)throw std::runtime_error("PSP state invalid");
        session().restore(buffer(env,bytes,size),size);
    }catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_close(
    JNIEnv *env,jclass){
    std::lock_guard<std::mutex> lock(gate);
    try{if(core){session().close();core.reset();owner={};}}
    catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_mxlfall_forjaemulador_PspNative145_present(
    JNIEnv *env,jclass,jobject surface){
    std::lock_guard<std::mutex> lock(gate);
    try{
        auto &c=session();
        std::unique_ptr<ANativeWindow,decltype(&ANativeWindow_release)> target(
            !c.attached()&&surface?ANativeWindow_fromSurface(env,surface):nullptr,ANativeWindow_release);
        return c.present(target.get())?JNI_TRUE:JNI_FALSE;
    }catch(const std::exception &e){error(env,e.what());return JNI_FALSE;}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_detach(
    JNIEnv *env,jclass){
    std::lock_guard<std::mutex> lock(gate);
    try{session().detach();}catch(const std::exception &e){error(env,e.what());}
}
extern "C" JNIEXPORT void JNICALL Java_com_mxlfall_forjaemulador_PspNative145_screenshot(
    JNIEnv *env,jclass,jobject pixels){
    std::lock_guard<std::mutex> lock(gate);
    try{session().screenshot(static_cast<uint32_t*>(buffer(env,pixels,480u*272u*4u)),480u*272u);}
    catch(const std::exception &e){error(env,e.what());}
}
