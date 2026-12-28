// SPDX-License-Identifier: GPL-2.0-or-later
// Based on PPSSPP Libretro; Forja fixes the owner/worker transition protocol.
// Only the frontend owner calls Start/Pause/Stop; the guest thread runs Func.
static void EmuThreadFunc()
{
   SetCurrentThreadName("EmuThread");
   for (;;) {
      switch (emuThreadState.load()) {
      case EmuThreadState::START_REQUESTED: {
         auto expected = EmuThreadState::START_REQUESTED;
         emuThreadState.compare_exchange_strong(expected, EmuThreadState::RUNNING);
         break;
      }
      case EmuThreadState::RUNNING:
         EmuFrame();
         break;
      case EmuThreadState::PAUSE_REQUESTED: {
         auto expected = EmuThreadState::PAUSE_REQUESTED;
         emuThreadState.compare_exchange_strong(expected, EmuThreadState::PAUSED);
         break;
      }
      case EmuThreadState::PAUSED:
         sleep_ms(1, "libretro-paused");
         break;
      default:
      case EmuThreadState::QUIT_REQUESTED:
         emuThreadState = EmuThreadState::STOPPED;
         return;
      }
   }
}

void EmuThreadStart()
{
   auto state = emuThreadState.load();
   bool wasPaused = state == EmuThreadState::PAUSED;
   if (state == EmuThreadState::RUNNING || state == EmuThreadState::START_REQUESTED ||
       (emuThread.joinable() && !wasPaused))
      return;
   emuThreadState = EmuThreadState::START_REQUESTED;
   if (!wasPaused) {
      ctx->ThreadStart();
      emuThread = std::thread(&EmuThreadFunc);
   }
}

void EmuThreadStop()
{
   // A paused, starting or pause-requested thread is still joinable.
   if (!emuThread.joinable())
      return;
   auto state = emuThreadState.load();
   while (state != EmuThreadState::STOPPED && state != EmuThreadState::QUIT_REQUESTED &&
          !emuThreadState.compare_exchange_weak(state, EmuThreadState::QUIT_REQUESTED)) {}
   ctx->ThreadFrameUntilCondition([] {
      return emuThreadState == EmuThreadState::STOPPED;
   });
   emuThread.join();
   ctx->ThreadEnd();
}

void EmuThreadPause()
{
   if (!emuThread.joinable())
      return;
   auto state = emuThreadState.load();
   while (state == EmuThreadState::RUNNING || state == EmuThreadState::START_REQUESTED) {
      if (emuThreadState.compare_exchange_weak(state, EmuThreadState::PAUSE_REQUESTED))
         break;
   }
   // Drain any pending graphics work without blocking on a nonexistent frame.
   ctx->ThreadFrameUntilCondition([] {
      return emuThreadState == EmuThreadState::PAUSED ||
             emuThreadState == EmuThreadState::STOPPED;
   });
}
