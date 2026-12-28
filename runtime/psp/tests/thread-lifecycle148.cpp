// Compile the actual replacement worker against a deterministic fake renderer.
#include <atomic>
#include <cassert>
#include <chrono>
#include <functional>
#include <iostream>
#include <thread>
enum class EmuThreadState { DISABLED, START_REQUESTED, RUNNING, PAUSE_REQUESTED, PAUSED, QUIT_REQUESTED, STOPPED };
static std::atomic<EmuThreadState> emuThreadState{EmuThreadState::DISABLED};
static std::thread emuThread;
static std::atomic<unsigned> pending{0}, frames{0};
static void SetCurrentThreadName(const char *) {}
static void sleep_ms(int ms,const char *) { std::this_thread::sleep_for(std::chrono::milliseconds(ms)); }
struct Renderer {
    unsigned starts=0,ends=0;
    void ThreadStart(){++starts;}
    void ThreadEnd(){assert(pending==0);++ends;}
    void ThreadFrameUntilCondition(const std::function<bool()> &done) {
        for (;;) {
            const bool stopped=done();
            if(pending.exchange(0)==0&&stopped)return;
            std::this_thread::yield();
        }
    }
};
static Renderer renderer;
static Renderer *ctx=&renderer;
static void EmuFrame(){
    ++frames;
    pending=1;
    while(pending.load())std::this_thread::yield();
}
#include "../emu-thread148.inc"
int main(){
    for(int i=0;i<200;i++){
        EmuThreadStart();
        if(i%4==0){EmuThreadStop();}
        else if(i%4==1){EmuThreadPause();assert(emuThreadState==EmuThreadState::PAUSED);EmuThreadStop();}
        else if(i%4==2){EmuThreadPause();EmuThreadStart();EmuThreadStop();}
        else{EmuThreadPause();EmuThreadStart();EmuThreadPause();EmuThreadStop();}
        assert(!emuThread.joinable());
        assert(emuThreadState==EmuThreadState::STOPPED);
        assert(renderer.starts==renderer.ends);
        EmuThreadStop();
    }
    std::cout<<"PASS 200 PSP worker lifecycle cycles (startup, pause, resume, close)\n";
}
