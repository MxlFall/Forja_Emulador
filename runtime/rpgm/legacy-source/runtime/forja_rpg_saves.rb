# Forja RGSS save routing, experimental. Ruby 3.1 (mkxp-z).
# Redirect only conventional root-level XP/VX/VX Ace save filenames.
# No migration, copying or deletion of files in the original game directory.
module ForjaRpgSaves
  EXT = {1 => "rxdata", 2 => "rvdata", 3 => "rvdata2"}.freeze
  class << self
    def install(game, saves, version)
      raise ArgumentError, "Invalid generation" unless EXT.key?(version)
      @game = File.realpath(game)
      @saves = File.realpath(saves)
      raise ArgumentError, "Save folder must be separate" if @saves == @game || @saves.start_with?(@game + "/") || @game.start_with?(@saves + "/")
      raise ArgumentError, "Not directories" unless File.directory?(@game) && File.directory?(@saves)
      @extension = EXT.fetch(version)
      unless @installed
        File.singleton_class.prepend(FileMethods)
        FileTest.singleton_class.prepend(TestMethods)
        Dir.singleton_class.prepend(DirMethods)
        Kernel.prepend(KernelMethods)
        Kernel.singleton_class.prepend(KernelMethods)
        @installed = true
      end
      true
    end
    # Used by the host tests before deleting their temporary trees.
    # Production uses one game per process.
    def deactivate
      @game = @saves = @extension = nil
    end
    def destination(path)
      return nil unless @game && path.is_a?(String)
      # No traversal, other subdirectories or absolute path outside game.
      return nil if path.split(/[\/\\]/).include?("..")
      absolute = File.expand_path(path)
      return nil unless File.dirname(absolute) == @game
      name = File.basename(absolute)
      return nil unless /\ASave[0-9]{1,6}\.#{Regexp.escape(@extension)}\z/i.match?(name)
      result = File.join(@saves, name)
      raise IOError, "Unsafe save destination" if File.symlink?(result)
      raise IOError, "Save destination is not a regular file" if File.exist?(result) && !File.file?(result)
      result
    end
    def route(path)
      destination(path) || path
    end
    def glob_pattern(pattern)
      return nil unless @game && pattern.is_a?(String)
      return nil unless File.realpath(Dir.pwd) == @game
      return nil unless ["Save*.#{@extension}", "Save[0-9]*.#{@extension}"].include?(pattern)
      # Keep the directory literal: Forja data names contain [ID], which
      # Ruby would interpret as a character class in an absolute glob.
      @saves
    end
  end
  module FileMethods
    [:open, :new, :read, :binread, :write, :binwrite, :exist?, :exists?, :file?, :size, :size?, :mtime, :stat, :readable?, :writable?].each do |method|
      define_method(method) do |path, *args, **kwargs, &block|
        super(ForjaRpgSaves.route(path), *args, **kwargs, &block)
      end
    end
    def delete(*paths)
      super(*paths.map { |path| ForjaRpgSaves.route(path) })
    end
    alias unlink delete
    def rename(from, to)
      a = ForjaRpgSaves.destination(from)
      b = ForjaRpgSaves.destination(to)
      # Avoid implicitly moving game assets to the save directory or vice versa.
      raise IOError, "Cross-directory save rename unsupported" if (!!a) != (!!b)
      super(a || from, b || to)
    end
  end
  module TestMethods
    [:exist?, :exists?, :file?, :size, :size?, :readable?, :writable?].each do |method|
      define_method(method) do |path, *args|
        super(ForjaRpgSaves.route(path), *args)
      end
    end
  end
  module DirMethods
    def glob(pattern, *args, **kwargs, &block)
      redirected = kwargs.empty? && ForjaRpgSaves.glob_pattern(pattern)
      return super(pattern, *args, **kwargs, &block) unless redirected
      # Explicitly suppress implicit block forwarding: collect/filter first,
      # then yield only the routed filenames, preserving Dir.glob semantics.
      names = super(pattern, *args, base: redirected, &nil)
      names.select! { |name| ForjaRpgSaves.destination(name) }
      if block
        names.each(&block)
        nil
      else
        names
      end
    end
  end
  module KernelMethods
    def save_data(object, path)
      dest = ForjaRpgSaves.destination(path)
      return super(object, path) unless dest
      # Native save_data writes through rb_file_open_str; route before it.
      super(object, dest)
    end
    def load_data(path, *args)
      dest = ForjaRpgSaves.destination(path)
      return super(path, *args) unless dest
      bytes = File.binread(dest)
      args.first ? bytes : Marshal.load(bytes)
    end
    private :save_data, :load_data
  end
end
