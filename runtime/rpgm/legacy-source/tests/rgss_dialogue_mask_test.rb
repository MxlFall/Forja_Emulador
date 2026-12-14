require_relative "../runtime/rpgm/forja_dialogue_mask_experiment"
WindowFixture = Struct.new(:visible, :disposed) do
  def disposed?; disposed; end
end
a=WindowFixture.new(true,false)
b=WindowFixture.new(false,false)
c=WindowFixture.new(true,true)
d=WindowFixture.new(true,false)
background=WindowFixture.new(true,false)
result=ForjaRgssDialogueMask.render([a,b,c,a,d,nil,Object.new]) do
  raise "message visible" if a.visible || d.visible
  raise "unrelated window changed" unless background.visible
  raise "disposed window changed" unless c.visible
  raise "originally hidden window changed" if b.visible
  :frame
end
raise "render result lost" unless result==:frame
raise "visibility not restored" unless a.visible && d.visible && !b.visible && c.visible
begin
  ForjaRgssDialogueMask.render([a,d]){raise "render failed"}
rescue RuntimeError => e
  raise unless e.message=="render failed"
end
raise "exception prevented restoration" unless a.visible && d.visible
ForjaRgssDialogueMask.render([a,d]){d.disposed=true}
raise "disposed window restored" if d.visible
raise "other window not restored" unless a.visible
puts "RGSS dialogue mask experiment: OK"

# Stock-shaped scene fixtures: unrelated windows, and unknown/custom
# objects without an identified message window, must not be touched.
class StockWindow < WindowFixture; end
class StockMessage < StockWindow; end
scene = Object.new
message = StockMessage.new(true,false)
choice = StockWindow.new(true,false)
gold = StockWindow.new(false,false)
menu = StockWindow.new(true,false)
unknown = StockWindow.new(true,false)
scene.instance_variable_set(:@message_window,message)
scene.instance_variable_set(:@menu_window,menu)
message.instance_variable_set(:@choice_window,choice)
message.instance_variable_set(:@gold_window,gold)
message.instance_variable_set(:@other_window,unknown)
message.instance_variable_set(:@name_window,Object.new)
raise "wrong selection" unless ForjaRgssDialogueMask.windows_for(scene,StockMessage,StockWindow)==[message,choice,gold]
ForjaRgssDialogueMask.render_scene(scene,true,StockMessage,StockWindow) do
  raise "dialogue still visible" if message.visible || choice.visible || gold.visible
  raise "unrelated window hidden" unless menu.visible && unknown.visible
end
raise "stock visibility not restored" unless message.visible && choice.visible && !gold.visible
ForjaRgssDialogueMask.render_scene(scene,false,StockMessage,StockWindow) do
  raise "mask active while disabled" unless message.visible && choice.visible
end
scene.instance_variable_set(:@message_window,menu)
ForjaRgssDialogueMask.render_scene(scene,true,StockMessage,StockWindow) do
  raise "unknown message class hidden" unless menu.visible
end
raise "missing scene accepted" unless ForjaRgssDialogueMask.windows_for(nil,StockMessage,StockWindow).empty?
puts "RGSS dialogue scene selection: OK"

require "tmpdir"
Window = StockWindow
Window_Message = StockMessage
scene.instance_variable_set(:@message_window,message)
$scene = scene
clock = 0.0
frames = []
graphics = Module.new
graphics.define_singleton_method(:update) { frames << [message.visible, choice.visible]; :frame }
Dir.mktmpdir do |dir|
  flag = File.join(dir,"hide-dialogue.flag")
  ForjaRgssDialogueMask.install(graphics,flag,-> { clock })
  raise "default changed" unless graphics.update == :frame && frames.last == [true,true]
  File.write(flag,"")
  clock = 0.11
  raise "frame not masked" unless graphics.update == :frame && frames.last == [false,false]
  raise "visibility leaked into game state" unless message.visible && choice.visible
  # Emulate a game script that aliases the stock Graphics.update method.
  graphics.singleton_class.class_eval do
    alias_method :game_original_update, :update
    define_method(:update) { game_original_update }
  end
  clock = 0.12
  raise "game alias broke rendering" unless graphics.update == :frame && frames.last == [false,false]
  raise "alias leaked visibility" unless message.visible && choice.visible
  File.delete(flag)
  clock = 0.22
  graphics.update
  raise "restore failed" unless frames.last == [true,true]
end
puts "RGSS graphics hook: OK"
