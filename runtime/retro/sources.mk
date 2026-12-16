# Read upstream source lists with their Android flags. No downloads in make.
ifeq ($(CORE),nes)
CORE_DIR := $(SRC)/src
HAVE_NTSC := 1
include $(SRC)/Makefile.common
FLAGS := $(INCFLAGS) $(COREDEFINES) -DPSS_STYLE=1
else
CORE_DIR := $(SRC)
include $(SRC)/libretro/Makefile.common
FLAGS := $(INCFLAGS) -D__LIBRETRO__ -DSKIP_STDIO_REDEFINES -DHAVE_STRINGS_H
endif
list:
	@echo $(FLAGS)
	@echo $(SOURCES_C) $(SOURCES_CXX)
