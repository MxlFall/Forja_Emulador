require 'tmpdir'
require 'fileutils'
# Stand-ins for native RGSS bindings; the Android smoke test exercises the real bindings.
module Kernel
  def save_data(obj, path)
    File.binwrite(path, Marshal.dump(obj))
    nil
  end
  def load_data(path, raw=false)
    data = File.binread(path)
    raw ? data : Marshal.load(data)
  end
end
require_relative '../runtime/forja_rpg_saves'

def check(condition, message)
  raise message unless condition
end
Dir.mktmpdir('forja-rgss-') do |base|
  [ [1,'rxdata'],[2,'rvdata'],[3,'rvdata2'] ].each do |version, ext|
    game = File.join(base,"game#{version}")
    # Replicate the actual Forja storage layout: spaces, accents and [ID].
    saves = File.join(base,"- Dados dos Jogos","Jogo de Teste #{version} [a1b2c3d4]","Saves")
    FileUtils.mkdir_p([game,saves])
    name = "Save01.#{ext}"
    original = File.join(game,name)
    # Create original through an unredirected path before installing for this root.
    File.binwrite(original, "original must remain")
    File.binwrite(File.join(game,"Actors.#{ext}"), "asset")
    Dir.chdir(game) do
      ForjaRpgSaves.install(game,saves,version)
      check(!File.exist?(name), "old original silently imported")
      File.open(name,'wb') { |f| f.write("new save") }
      check(FileTest.exist?(name), "redirected save missing")
      check(File.binread(name) == "new save", "read routing")
      check(File.binread(File.join(saves,name)) == "new save", "destination wrong")
      check(Dir.glob("Save*.#{ext}") == [name], "glob routing with literal [ID] directory")
      check(Dir.glob("Save[0-9]*.#{ext}") == [name], "numeric glob routing")
      found=[]
      result = Dir.glob("Save*.#{ext}") { |entry| found << entry }
      check(found == [name] && result.nil?, "glob block routing and return")
      found.clear
      result = Dir.glob("Save[0-9]*.#{ext}") { |entry| found << entry }
      check(found == [name] && result.nil?, "numeric glob block routing and return")
      check(File.binread("Actors.#{ext}") == "asset", "asset altered")
      save_data([version],name)
      check(load_data(name)==[version], "RGSS marshal route")
      File.delete(name)
      check(!File.exist?(name), "deleted save resurrected")
      check(ForjaRpgSaves.destination("../Save01.#{ext}").nil?, "traversal routed")
    end
    # Read via a pre-opened IO? Route intentionally applies to absolute original
    # path too; inspect disk via a separate subprocess, not the patched File API.
    check(IO.popen(["cat",original], &:read) == "original must remain", "original overwritten")
    ForjaRpgSaves.deactivate
  end
ensure
  ForjaRpgSaves.deactivate
end
puts "RGSS standard-save routing tests passed (host Ruby)."
