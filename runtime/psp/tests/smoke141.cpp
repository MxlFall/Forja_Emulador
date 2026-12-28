#include "../core141.h"
#include <fstream>
#include <iostream>
#include <iterator>
#include <sys/stat.h>
using forja_psp::Core141;
static const char marker[]="FORJA-PSP-141\n";
static const char bootMarker[]="FORJA-BOOT-143\n";
static std::string bytes(const std::string &p){std::ifstream in(p,std::ios::binary);return std::string(std::istreambuf_iterator<char>(in),{});}
static bool color(uint32_t pixel,bool green){unsigned r=pixel&255,g=(pixel>>8)&255,b=(pixel>>16)&255;return green?g>180&&r<80&&b<80:r>180&&g<80&&b<80;}
static void waitColor(Core141 &core,bool green,unsigned input,const std::string &saved,const std::string &boot,size_t &audio){
    unsigned rendered=0;
    bool bootSeen=false;
    for(int i=0;i<600;i++){
        core.run(input);audio+=core.audioFrames();
        if(core.hasFrame())rendered++;
        if(!bootSeen&&bytes(boot)==bootMarker){
            bootSeen=true;std::cout<<"PASS PSP guest entry wrote boot marker"<<std::endl;
        }
        if(bootSeen&&core.hasFrame()&&core.width()==480&&core.height()==272&&color(core.centerPixel(),green)&&
          (!green||bytes(saved)==marker))return;
        if(i==0||(i+1)%100==0){
            std::cout<<"PSP probe frame="<<(i+1)<<" rendered="<<rendered<<" size="<<core.width()<<"x"<<core.height()
                     <<" rgba=0x"<<std::hex<<core.centerPixel()<<std::dec<<" audio="<<audio
                     <<" boot="<<bootSeen<<" crossSave="<<(bytes(saved)==marker)<<std::endl;
        }
    }
    throw std::runtime_error(green?"PSP cross input did not draw green and save":
        bootSeen?"PSP guest entry confirmed but no red framebuffer":"PSP guest entry marker missing; inspect loader and Memory Stick");
}
int main(int argc,char **argv){
    try{
        if(argc!=5&&argc!=6)throw std::runtime_error("usage: smoke core PBP system-root MemoryStick [software]");
        bool software=argc==6&&std::string(argv[5])=="software";
        if(argc==6&&!software)throw std::runtime_error("unknown proof backend");
        std::string dir=std::string(argv[4])+"/PSP/SAVEDATA/FORJA0141";
        std::string save=dir+"/probe.bin",boot=dir+"/boot.bin";
        struct stat st{};if(stat(save.c_str(),&st)==0||stat(boot.c_str(),&st)==0)throw std::runtime_error("test save unexpectedly exists");
        size_t audio=0;
        std::cout<<"PSP proof: "<<(software?"software":"GLES3 FBO")<<std::endl;
        {
            Core141 c;c.open(argv[1],argv[2],argv[3],argv[4],software);
            waitColor(c,false,0,save,boot,audio);std::cout<<"PASS PSP boot red framebuffer"<<std::endl;
            waitColor(c,true,1,save,boot,audio);std::cout<<"PASS cross button green frame and Memory Stick write"<<std::endl;
            c.run(0);c.close();
        }
        if(bytes(save)!=marker)throw std::runtime_error("PSP data lost after close");
        if(!audio)throw std::runtime_error("PSP audio callback not delivered");
        std::cout<<"PASS audio callback frames="<<audio<<" and save after close"<<std::endl;
        if(std::remove(boot.c_str())!=0)throw std::runtime_error("Cannot reset disposable boot marker");
        {
            Core141 c;c.open(argv[1],argv[2],argv[3],argv[4],software);
            waitColor(c,false,0,save,boot,audio);c.close();
        }
        if(bytes(save)!=marker)throw std::runtime_error("PSP data lost after reopening");
        std::cout<<"PASS PSP close/reopen and preserved save"<<std::endl;
        return 0;
    }catch(const std::exception &e){std::cerr<<"FAIL PSP native smoke: "<<e.what()<<std::endl;return 1;}
}
