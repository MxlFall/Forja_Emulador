# Forja RGSS text translation (XP/VX/VX Ace). Stock data fields only.
# Native load_data already deserializes the selected game's trusted resources.
# Imported text is plain UTF-8 hex; never Marshal.load/eval/require a patch.
module ForjaRpgTranslations
  EXT={1=>"rxdata",2=>"rvdata",3=>"rvdata2"}.freeze
  DB=%w[Actors Classes Skills Items Weapons Armors Enemies States Troops CommonEvents System MapInfos].freeze
  LIMIT=24*1024*1024
  ROWS=100000
  class << self
    def data_name(path)
      return nil unless @ext && path.is_a?(String)
      m=/\A(?:\.\/)?Data\/([A-Za-z0-9]+)\.#{Regexp.escape(@ext)}\z/i.match(path.tr("\\","/"))
      return nil unless m
      name=m[1]
      DB.include?(name) || /\AMap[0-9]{3,6}\z/.match?(name) ? name : nil
    end
    def utf(value)
      return nil unless value.is_a?(String) && !value.empty?
      value=value.dup
      value=value.force_encoding("UTF-8") if value.encoding==Encoding::ASCII_8BIT
      value=value.encode("UTF-8")
      value.valid_encoding? && !value.strip.empty? && value.bytesize<=65536 ? value : nil
    rescue EncodingError
      nil
    end
    def field(object,name,&text)
      return unless object && object.respond_to?(name) && object.respond_to?("#{name}=")
      value=object.public_send(name)
      replacement=transform(value,&text)
      object.public_send("#{name}=",replacement) unless replacement.equal?(value)
    end
    def transform(value)
      source=utf(value)
      return value unless source
      replacement=yield(source)
      replacement.is_a?(String) && replacement!=source ? replacement : value
    end
    def elements(list,&text)
      return unless list.is_a?(Array)
      list.each_index{|i| list[i]=transform(list[i],&text)}
    end
    def commands(list,&text)
      return unless list.is_a?(Array)
      list.each do |cmd|
        next unless cmd && cmd.respond_to?(:code) && cmd.respond_to?(:parameters)
        p=cmd.parameters
        next unless p.is_a?(Array)
        case cmd.code
        when 101,401,405
          # XP 101 contains text; VX/Ace 101 contains face asset filename.
          next if cmd.code==101 && @generation!=1
          p[0]=transform(p[0],&text) unless p.empty?
        when 102
          elements(p[0],&text)
        end
      end
    end
    def pages(list,&text)
      return unless list.is_a?(Array)
      list.each{|page| commands(page.list,&text) if page && page.respond_to?(:list)}
    end
    def walk(name,data,&text)
      return data unless data
      if name=="System"
        [:game_title,:currency_unit].each{|key|field(data,key,&text)}
        [:elements,:skill_types,:weapon_types,:armor_types].each{|key|elements(data.public_send(key),&text) if data.respond_to?(key)}
        if data.respond_to?(:terms)
          terms=data.terms
          [:basic,:params,:commands,:etypes].each{|key|elements(terms.public_send(key),&text) if terms && terms.respond_to?(key)}
          [:level,:level_a,:hp,:hp_a,:mp,:mp_a,:attack,:skill,:guard,:item,:equip,:status,:save,:game_end].each{|key|field(terms,key,&text)}
        end
        if data.respond_to?(:words)
          words=data.words
          [:gold,:hp,:sp,:str,:dex,:agi,:int,:atk,:pdef,:mdef,:weapon,:armor1,:armor2,:armor3,:armor4,:attack,:skill,:guard,:item,:equip].each{|key|field(words,key,&text)}
        end
      elsif name=="MapInfos"
        # Editor-only names are not changed.
      elsif name.start_with?("Map")
        field(data,:display_name,&text)
        if data.respond_to?(:events) && data.events.is_a?(Hash)
          data.events.each_value{|event|pages(event.pages,&text) if event && event.respond_to?(:pages)}
        end
      elsif data.is_a?(Array)
        data.each do |row|
          next unless row
          if name=="CommonEvents"
            commands(row.list,&text) if row.respond_to?(:list)
          elsif name=="Troops"
            pages(row.pages,&text) if row.respond_to?(:pages)
          else
            [:name,:description].each{|key|field(row,key,&text)}
            [:nickname,:profile].each{|key|field(row,key,&text)} if name=="Actors"
            [:message1,:message2,:message3,:message4].each{|key|field(row,key,&text)} if name=="States" || name=="Skills"
          end
        end
      end
      data
    end
    def install(generation,patch_path,catalog_path,extract,extract_only=false)
      @generation=generation
      @ext=EXT.fetch(generation)
      @patch={}
      @catalog_path=catalog_path
      @extract=extract
      @extract_only=extract_only
      @extracted=false
      @extracting=false
      if patch_path && File.file?(patch_path) && File.size(patch_path)<=64*1024*1024
        File.foreach(patch_path) do |line|
          a,b=line.chomp.split("\t",2)
          next unless a && b && /\A(?:[0-9a-f]{2})+\z/.match?(a) && /\A(?:[0-9a-f]{2})+\z/.match?(b)
          source=[a].pack("H*").force_encoding("UTF-8")
          target=[b].pack("H*").force_encoding("UTF-8")
          next unless source.valid_encoding? && target.valid_encoding?
          @patch[source]=target
        end
      end
      unless @installed
        Kernel.prepend(LoadMethods)
        Kernel.singleton_class.prepend(LoadMethods)
        @installed=true
      end
      true
    end
    def after_load(path,data)
      name=data_name(path)
      return data unless name
      walk(name,data){|s|@patch.fetch(s,s)} unless @patch.empty?
      data
    end
    # Only after the game's first stock load_data succeeds, when RPG classes
    # exist. Explicit extraction request; no scan on normal game launches.
    def extract_once
      return unless @extract && !@extracted && !@extracting && @catalog_path
      @extracting=true
      @extracted=true
      texts={}
      current_file=nil
      bytes=0
      skipped=0
      capture=proc do |source|
        unless texts.key?(source)
          bytes+=source.bytesize*2+1
          raise IOError,"Forja catalog limit" if texts.size>=ROWS || bytes>LIMIT
          texts[source]={}
        end
        unless texts[source].key?(current_file)
          bytes+=current_file.bytesize+1
          raise IOError,"Forja catalog limit" if bytes>LIMIT
          texts[source][current_file]=true
        end
        source
      end
      completed=false
      begin
        maps=nil
        DB.each do |name|
          begin
            data=yield("Data/#{name}.#{@ext}")
          rescue StandardError
            skipped+=1
            next
          end
          maps=data if name=="MapInfos"
          current_file="Data/#{name}.#{@ext}"
          walk(name,data,&capture)
        end
        if maps.is_a?(Hash)
          ids=maps.keys.select{|id|id.is_a?(Integer)&&id>0&&id<1000000}.sort
          raise IOError,"Forja map limit" if ids.size>2000
          ids.each do |id|
            name="Map%03d"%id
            begin
              data=yield("Data/#{name}.#{@ext}")
            rescue StandardError
              skipped+=1
              next
            end
            current_file="Data/#{name}.#{@ext}"
            walk(name,data,&capture)
          end
        end
        raise IOError,"Forja empty catalog" if texts.empty?
        tmp=@catalog_path+".tmp"
        File.open(tmp,"wb") do |out|
          out.write("FORJA-RGSS-CATALOG-2\t#{@generation}\t#{skipped}\n")
          texts.each{|text,files|out.write(text.unpack1("H*")+"\t"+files.keys.sort.join(",")+"\n")}
          out.flush
        end
        File.rename(tmp,@catalog_path)
        completed=true
        puts("FORJA_RGSS_TRANSLATION_CATALOG OK #{texts.size} skipped=#{skipped}")
      rescue StandardError => e
        puts("FORJA_RGSS_TRANSLATION_CATALOG FAIL #{e.class}: #{e.message}")
      ensure
        @extracting=false
      end
      # Stop the extraction-only session before returning the first database
      # object to the game. Active saves are isolated by the Android launcher.
      exit(completed ? 0 : 1) if @extract_only
    end
  end
  module LoadMethods
    def load_data(path,*args)
      data=super(path,*args)
      return data if args.first || !ForjaRpgTranslations.data_name(path)
      ForjaRpgTranslations.extract_once{|other|super(other)}
      ForjaRpgTranslations.after_load(path,data)
    end
    private :load_data
  end
end
