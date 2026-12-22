# Read upstream source lists with their Android flags. No downloads in make.
ifeq ($(CORE),nes)
CORE_DIR := $(SRC)/src
HAVE_NTSC := 1
include $(SRC)/Makefile.common
FLAGS := $(INCFLAGS) $(COREDEFINES) -DPSS_STYLE=1
else ifeq ($(CORE),gb)
CORE_DIR := $(SRC)/libgambatte/src
include $(SRC)/Makefile.common
# Gambatte packs 5-bit channels in its XRGB8888 path. Use upstream RGB565.
FLAGS := $(INCFLAGS) -D__LIBRETRO__ -DHAVE_STRINGS_H -DVIDEO_RGB565
else ifeq ($(CORE),gba)
CORE_DIR := $(SRC)
FRONTEND_SUPPORTS_RGB565 = 1
TILED_RENDERING = 1
NEED_BPP = 32
NEED_BLIP = 1
NEED_STEREO_SOUND = 1
NEED_CRC32 = 0
include $(SRC)/Makefile.common
FLAGS += $(INCFLAGS) -D__LIBRETRO__ -DHAVE_STRINGS_H -DSIZEOF_DOUBLE=8 -DMEDNAFEN_VERSION=\"0.9.31\" -DPACKAGE=\"mednafen\" -DMEDNAFEN_VERSION_NUMERIC=931 -DMPC_FIXED_POINT -DSTDC_HEADERS -D__STDC_LIMIT_MACROS -D_LOW_ACCURACY_
else
CORE_DIR := $(SRC)
include $(SRC)/libretro/Makefile.common
FLAGS := $(INCFLAGS) -D__LIBRETRO__ -DSKIP_STDIO_REDEFINES -DHAVE_STRINGS_H
endif
list:
	@echo $(FLAGS)
	@echo $(SOURCES_C) $(SOURCES_CXX)
