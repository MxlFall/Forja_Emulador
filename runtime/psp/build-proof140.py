#!/usr/bin/env python3
"""Isolated source-only feasibility build of upstream PPSSPP Libretro.
Does not modify Forja, generate an APK, upload a binary, or enable PSP in the UI.
Use a fresh build directory for each ABI; never consume the XAPK or old PSP branches.
"""
import argparse, hashlib, json, os, re, subprocess
from pathlib import Path

ROOT=Path(__file__).resolve().parent
LOCK=json.loads((ROOT/"sources140.json").read_text())
TARGETS={
    "armeabi-v7a": ("armv7a-linux-androideabi","arm","ARM"),
    "arm64-v8a": ("aarch64-linux-android","aarch64","AArch64"),
    "x86_64": ("x86_64-linux-android","x86_64","Advanced Micro Devices X86-64"),
}
# Minimum set used by the pinned upstream Android PPSSPP recipe. Initially
# disable FFmpeg asm only for feasibility; evaluate tuning after functional proof.
COMPONENTS={
    "decoder": "h264,mpeg4,mpeg2video,mjpeg,mjpegb,aac,aac_latm,atrac3,atrac3p,mp3,pcm_s16le,pcm_s8",
    "demuxer": "h264,m4v,mpegvideo,mpegps,mp3,avi,aac,pmp,oma,pcm_s16le,pcm_s8,wav",
    "encoder": "huffyuv,ffv1,pcm_s16le",
    "muxer": "avi",
    "parser": "h264,mpeg4video,mpegaudio,mpegvideo,aac,aac_latm",
    "protocol": "file",
}
REQUIRED_EXPORTS="retro_api_version retro_get_system_info retro_get_system_av_info retro_set_environment retro_set_video_refresh retro_set_audio_sample retro_set_audio_sample_batch retro_set_input_poll retro_set_input_state retro_set_controller_port_device retro_init retro_deinit retro_load_game retro_unload_game retro_run retro_reset retro_serialize_size retro_serialize retro_unserialize retro_get_memory_data retro_get_memory_size retro_get_region retro_forja_ready148".split()
SYSTEM_LIBS=set("libc.so libm.so libdl.so liblog.so libandroid.so libz.so libEGL.so libGLESv2.so libGLESv3.so libOpenSLES.so libaaudio.so libvulkan.so libjnigraphics.so".split())

def run(*args,cwd=None,env=None):
    subprocess.run([str(a) for a in args],cwd=cwd,env=env,check=True)
def out(*args,cwd=None):
    return subprocess.check_output([str(a) for a in args],cwd=cwd,text=True).strip()
def git(src,*args):
    return out("git","-C",src,*args)
def checkout(src):
    src.mkdir()
    run("git","init","-q",src)
    run("git","-C",src,"fetch","--depth=1",LOCK["repository"],LOCK["revision"])
    run("git","-C",src,"checkout","--detach","FETCH_HEAD")
    if git(src,"rev-parse","HEAD")!=LOCK["revision"] or git(src,"rev-parse","HEAD^{tree}")!=LOCK["tree"]:
        raise RuntimeError("PPSSPP source lock mismatch")
    # Explicit paths: omit the external autotest collection, mac/iOS payloads
    # and optional debugger web assets, which are not needed for this build.
    paths=[]
    for line in git(src,"ls-files","--stage").splitlines():
        header,path=line.split("\t",1)
        if header.startswith("160000 ") and (path in ("ffmpeg","libretro/libretro-common") or path.startswith("ext/")):
            paths.append(path)
    if "ffmpeg" not in paths or "libretro/libretro-common" not in paths:
        raise RuntimeError("Required gitlinks missing")
    run("git","-C",src,"submodule","update","--init","--recursive","--depth=1","--",*paths)
    if git(src/"ffmpeg","rev-parse","HEAD")!=LOCK["ffmpegRevision"]:
        raise RuntimeError("FFmpeg source lock mismatch")
    # Gitlinks pin every initialized nested dependency. No branch-tip builds.
    state=git(src,"submodule","status","--recursive")
    for line in state.splitlines():
        if line.startswith(("+","U")):
            raise RuntimeError("Divergent submodule: "+line)
    for path in paths:
        row=git(src,"ls-tree","HEAD","--",path).split()
        if len(row)<4 or git(src/path,"rev-parse","HEAD")!=row[2]:
            raise RuntimeError("Divergent dependency: "+path)
    run("git","-C",src,"diff","--exit-code","--ignore-submodules=dirty")
    print("Pinned source and gitlinks verified",flush=True)
    return state

def build_ffmpeg(src,work,tools,abi,jobs):
    triple,arch,_=TARGETS[abi];api=LOCK["minApi"]
    prefix=work/"ffmpeg-install";build=work/"ffmpeg-build";build.mkdir()
    configure=src/"ffmpeg/configure"
    cc=tools/(triple+str(api)+"-clang")
    args=[
        configure,"--prefix="+str(prefix),"--target-os=linux","--arch="+arch,"--enable-cross-compile",
        "--cc="+str(cc),"--ld="+str(cc),"--ar="+str(tools/"llvm-ar"),
        "--nm="+str(tools/"llvm-nm"),"--ranlib="+str(tools/"llvm-ranlib"),"--strip="+str(tools/"llvm-strip"),
        "--enable-pic","--enable-static","--disable-shared","--disable-everything",
        "--disable-avdevice","--disable-filters","--disable-programs","--disable-network",
        "--disable-avfilter","--disable-postproc","--disable-encoders","--disable-protocols",
        "--disable-hwaccels","--disable-doc","--disable-asm","--disable-iconv","--disable-lzma","--disable-bzlib",
        "--enable-zlib",
        "--extra-cflags=-O2 -fPIC -DANDROID -Dipv6mr_interface=ipv6mr_ifindex -fno-short-enums -fno-strict-aliasing -Wno-missing-prototypes",
        "--extra-ldflags=-Wl,-z,max-page-size=16384","--extra-libs=-latomic",
    ]
    for kind,names in COMPONENTS.items():
        args+=["--enable-"+kind+"="+name for name in names.split(",")]
    run(*args,cwd=build)
    run("make","-j"+str(jobs),cwd=build)
    run("make","install",cwd=build)
    for name in ("avcodec","avformat","avutil","swresample"):
        artifact=prefix/"lib"/("lib"+name+".a")
        if not artifact.is_file() or artifact.stat().st_size==0:raise RuntimeError("FFmpeg build missing: "+name)
    return prefix

def build_core(src,work,ndk,prefix,abi,jobs):
    build=work/"core-build"
    env=os.environ.copy();env.pop("FFMPEG_DIR",None)
    run("cmake","-S",src,"-B",build,"-G","Ninja",
        "-DCMAKE_BUILD_TYPE=Release","-DCMAKE_TOOLCHAIN_FILE="+str(ndk/"build/cmake/android.toolchain.cmake"),
        "-DANDROID_ABI="+abi,"-DANDROID_PLATFORM=android-"+str(LOCK["minApi"]),"-DANDROID_STL=c++_static",
        "-DCMAKE_SHARED_LINKER_FLAGS=-Wl,-z,max-page-size=16384 -Wl,--no-undefined",
        "-DLIBRETRO=ON","-DUSING_GLES2=ON","-DUSING_EGL=ON","-DUSE_FFMPEG=ON",
        "-DUSE_SYSTEM_FFMPEG=OFF","-DFFMPEG_DIR="+str(prefix),
        "-DUSE_DISCORD=OFF","-DUSE_MINIUPNPC=OFF","-DUSE_SYSTEM_LIBPNG=OFF",
        "-DUSE_SYSTEM_FREETYPE=OFF","-DUSE_SYSTEM_LIBSDL2=OFF","-DUSE_SYSTEM_LIBCHDR=OFF",
        "-DUSE_SYSTEM_ZSTD=OFF","-DUSE_SYSTEM_LIBZIP=OFF","-DUSE_SYSTEM_SNAPPY=OFF",
        "-DUSE_SYSTEM_RAPIDJSON=OFF","-DUSE_CCACHE=OFF","-DOPENXR=OFF",env=env)
    cache=(build/"CMakeCache.txt").read_text()
    for name in ("avcodec","avformat","avutil","swresample"):
        m=re.search(r"^FFmpeg_LIBRARY_"+name+r":[^=]*=(.*)$",cache,re.M)
        if not m or Path(m.group(1)).resolve()!=prefix/"lib"/("lib"+name+".a"):
            raise RuntimeError("CMake used unexpected FFmpeg: "+name)
    run("cmake","--build",build,"--target","ppsspp_libretro","--parallel",jobs,env=env)
    matches=list(build.rglob("ppsspp_libretro_android.so"))
    if len(matches)!=1:raise RuntimeError("Missing/ambiguous Libretro core")
    return matches[0]

def verify(lib,tools,abi):
    info=out(tools/"llvm-readelf","-W","-h","-l","-d","--dyn-syms",lib)
    machine=TARGETS[abi][2]
    if not re.search(r"Machine:\s+"+re.escape(machine)+r"\s*$",info,re.M):
        raise RuntimeError("Incorrect ELF architecture")
    loads=[line for line in info.splitlines() if line.strip().startswith("LOAD ")]
    if not loads or any(int(line.split()[-1],16)<16384 for line in loads):
        raise RuntimeError("ELF not aligned for 16 KiB pages")
    deps=set(re.findall(r"NEEDED.*?\[(.*?)\]",info))
    if deps-SYSTEM_LIBS:raise RuntimeError("Unexpected dynamic dependencies: "+str(deps-SYSTEM_LIBS))
    for symbol in REQUIRED_EXPORTS:
        if not re.search(r"\b"+re.escape(symbol)+r"\b",info):raise RuntimeError("Missing "+symbol)
    with lib.open("rb") as f:digest=hashlib.file_digest(f,"sha256").hexdigest()
    print(json.dumps({"abi":abi,"size":lib.stat().st_size,"sha256":digest,"needed":sorted(deps),"result":"ELF proof only; runtime not tested"},indent=2),flush=True)

def main():
    p=argparse.ArgumentParser();p.add_argument("--abi",choices=TARGETS,required=True)
    p.add_argument("--work",type=Path,required=True);p.add_argument("--ndk",type=Path,required=True)
    p.add_argument("--jobs",type=int,default=2);args=p.parse_args()
    if not 1<=args.jobs<=8:raise SystemExit("Invalid parallelism")
    ndk=args.ndk.resolve();work=args.work.resolve()
    properties=(ndk/"source.properties").read_text()
    if not re.search(r"^Pkg.Revision\s*=\s*"+re.escape(LOCK["ndk"])+r"\s*$",properties,re.M):
        raise SystemExit("Incorrect NDK")
    work.mkdir(parents=True,exist_ok=False)
    tools=ndk/"toolchains/llvm/prebuilt/linux-x86_64/bin"
    src=work/"upstream"
    state=checkout(src);(work/"gitlinks.txt").write_text(state+"\n")
    run("python3",ROOT/"patch-libretro148.py",src)
    prefix=build_ffmpeg(src,work,tools,args.abi,args.jobs)
    lib=build_core(src,work,ndk,prefix,args.abi,args.jobs)
    verify(lib,tools,args.abi)

if __name__=="__main__":main()
