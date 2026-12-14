# Original minimal RGSS smoke test: no RPG Maker RTP or copyrighted game assets.
# Generates archives using Ruby's own Marshal and zlib.
require 'zlib'
require 'fileutils'
require 'json'

class ForjaSmokeItem
  attr_accessor :name, :description, :note
  def initialize
    @name="Potion"
    @description="Restore HP"
    @note="Potion"
  end
end

out = File.expand_path(ARGV.fetch(0))
[ [1, 'rxdata'], [2, 'rvdata'], [3, 'rvdata2'] ].each do |version, extension|
  root = File.join(out, "rgss#{version}")
  FileUtils.mkdir_p(File.join(root, 'Data'))
  # Ordinary Marshal resources, not externally supplied data.
  %w[Actors Classes Skills Weapons Armors Enemies States Troops CommonEvents].each do |name|
    File.binwrite(File.join(root,"Data/#{name}.#{extension}"),Marshal.dump([]))
  end
  File.binwrite(File.join(root,"Data/System.#{extension}"),Marshal.dump(nil))
  File.binwrite(File.join(root,"Data/MapInfos.#{extension}"),Marshal.dump({}))
  File.binwrite(File.join(root,"Data/Items.#{extension}"),Marshal.dump([nil,ForjaSmokeItem.new]))
  code = <<~RUBY
    class ForjaSmokeItem
      attr_accessor :name, :description, :note
    end
    # Forja RGSS#{version} smoke test
    sprite = Sprite.new
    sprite.bitmap = Bitmap.new(320, 160)
    sprite.bitmap.fill_rect(0, 0, 320, 160, Color.new(32, 32, 32))
    sprite.bitmap.font.color = Color.new(215, 182, 109)
    sprite.bitmap.draw_text(0, 20, 320, 40, "FORJA RGSS#{version}", 1)
    sprite.bitmap.draw_text(0, 70, 320, 40, "Pressione OK / Enter", 1)
    Graphics.update
    File.open("forja-smoke-started.txt", "w") { |f| f.write("RGSS#{version}: graphics initialized") }
    begin
      name = "Save01.#{extension}"
      File.open(name, "wb") { |f| f.write("file route") }
      raise "File read routing failed" unless File.binread(name) == "file route"
      save_data([#{version}, "Forja"], name)
      raise "RGSS save route failed" unless load_data(name) == [#{version}, "Forja"]
      raise "Save FileTest lookup failed" unless FileTest.exist?(name)
      raise "Save glob lookup failed" unless Dir.glob("Save*.#{extension}").include?(name)
      File.open("forja-smoke-saves.txt", "w") { |f| f.write("save routing confirmed") }
      if defined?(ForjaRpgTranslations)
        item = load_data("Data/Items.#{extension}")[1]
        raise "RGSS translation hook failed" unless item.name == "Poção" && item.description == "Restore HP" && item.note == "Potion"
        File.open("forja-smoke-translation.txt","w") { |f| f.write("translation confirmed") }
      end
    rescue StandardError => e
      File.open("forja-smoke-error.txt", "w") { |f| f.write(e.class.to_s + ": " + e.message) }
    end
    loop do
      Graphics.update
      Input.update
      break if Input.trigger?(Input::C)
    end
    File.open("forja-smoke-input.txt", "w") { |f| f.write("RGSS#{version}: input received") }
    # Keep the synthetic scene running so the private observer can record
    # input before the test harness stops the process.
    loop do
      Graphics.update
      Input.update
    end
  RUBY
  archive = [[1, "Forja Smoke", Zlib::Deflate.deflate(code)]]
  scripts = "Data/Scripts.#{extension}"
  File.binwrite(File.join(root, scripts), Marshal.dump(archive))
  File.write(File.join(root,'Game.ini'), "[Game]\nTitle=Forja RGSS#{version} Test\nScripts=#{scripts}\n")
  File.write(File.join(root,'mkxp.json'), JSON.pretty_generate({"rgssVersion"=>version,"execName"=>"Game","gameScripts"=>scripts}))
  # Validate serialization on the build host, not engine execution.
  roundtrip = Marshal.load(File.binread(File.join(root,scripts)))
  # zlib returns ASCII-8BIT; verify the exact bytes, including UTF-8 accents.
  restored = Zlib::Inflate.inflate(roundtrip[0][2])
  raise 'Smoke archive failed roundtrip' unless restored.b == code.b
  raise 'Invalid UTF-8 fixture source' unless restored.dup.force_encoding('UTF-8').valid_encoding?
end
puts "Generated 3 original RGSS script fixtures; engine execution not tested."
