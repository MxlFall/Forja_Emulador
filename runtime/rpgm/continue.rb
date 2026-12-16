# mkxp-z preload. Standalone save stream, separate from the conventional
# SaveN files and from manual recovery sets. Never run in extraction mode.
module ForjaContinue
  class << self
    def install(graphics, home, generation, identity)
      @gen = generation
      @version = "forja-rgss-1/#{generation}/#{identity}"
      @path = File.join(home, "continue-#{generation}.state")
      @request = File.join(home,"checkpoint.flag")
      @reset = File.join(home,"restart.flag")
      @next_poll = @next_save = 0
      original = graphics.method(:update)
      graphics.define_singleton_method(:update) do |*args,&block|
        ForjaContinue.poll
        original.call(*args,&block)
      end
    end
    def scene
      @gen == 3 ? SceneManager.scene : $scene
    end
    def safe?
      return false unless scene.is_a?(Scene_Map) && $game_system && !$game_system.save_disabled
      return false if $game_temp && $game_temp.respond_to?(:in_battle) && $game_temp.in_battle
      return false if $game_message && $game_message.busy?
      interpreter = @gen == 1 ? $game_system.map_interpreter : $game_map.interpreter
      !interpreter.running? && !$game_player.moving?
    end
    def write
      temp = @path + ".tmp"
      File.open(temp,"wb") do |io|
        Marshal.dump(@version,io)
        if @gen == 3
          $game_system.on_before_save
          Marshal.dump(DataManager.make_save_contents,io)
        else
          Scene_Save.allocate.send(:write_save_data,io)
        end
        io.flush
        io.fsync
      end
      raise if File.size(temp) < 64
      File.rename(temp,@path)
    ensure
      File.delete(temp) if File.file?(temp)
    end
    def restore
      File.open(@path,"rb") do |io|
        raise unless Marshal.load(io) == @version
        if @gen == 3
          contents = Marshal.load(io)
          raise unless contents.is_a?(Hash) && contents[:map] && contents[:system]
          DataManager.extract_save_contents(contents)
          DataManager.reload_map_if_updated
          $game_system.on_after_load
          SceneManager.goto(Scene_Map)
        else
          Scene_Load.allocate.send(:read_save_data,io)
          $scene = Scene_Map.new
        end
      end
    end
    def poll
      now = Process.clock_gettime(Process::CLOCK_MONOTONIC)
      return if now < @next_poll || @busy
      @next_poll = now + 0.25
      return unless defined?(Scene_Map) && defined?(Scene_Title) && (@gen != 3 || defined?(SceneManager))
      return unless scene.is_a?(Scene_Map) || scene.is_a?(Scene_Title)
      @busy = true
      begin
        if File.file?(@reset)
          File.rename(@path,@path+".previous") if File.file?(@path)
          File.delete(@reset)
          @checked = true
          @next_save = now + 2
          return
        end
        unless @checked
          @checked = true
          if File.file?(@path)
            @next_save = now + 120
            restore
            return
          end
        end
        requested = File.file?(@request)
        File.delete(@request) if requested
        return unless (requested || now >= @next_save) && safe?
        @next_save = now + 120
        write
      ensure
        @busy = false
      end
    rescue StandardError
      @next_save = now + 120
      unless @warned
        @warned = true
        msgbox("Continuidade indisponível. Use o início normal ou um save.") if respond_to?(:msgbox,true)
      end
    end
  end
end
