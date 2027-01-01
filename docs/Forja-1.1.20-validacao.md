# Forja 1.1.20 em desenvolvimento

**Decisão de entrega** — validação incompleta. Nenhum dos 20 sistemas recebeu aprovação final no Android. Não instalar esta branch sobre dados únicos sem cópia de segurança. Não há APK de distribuição desta etapa.

Validação anterior iniciada em `2a6d9e1` na branch `forja/plataformas-120`. [Matriz com os 16 critérios por plataforma](Forja-1.1.20-matriz.csv) · [Validação interna no GitHub](https://github.com/MxlFall/Forja_Emulador/actions/runs/52980449985)

Na matriz, **NV** indica que o critério não foi validado. **Amostra** indica testes locais das regras de identificação, seleção e preparação com arquivos gerados. **Mapa** indica conferência do perfil e da máscara de botões. **Linux JNI** indica execução dos núcleos nativos pelo mesmo código de ponte do Forja. **JVM** indica o protótipo de desktop. Tocar, escutar e jogar no Android ainda exigem ensaio separado. Formatos encaminhados podem ter variantes incompatíveis.

## Evidências da revisão 613127a

A [execução 53024511332](https://github.com/MxlFall/Forja_Emulador/actions/runs/53024511332) passou pela compilação, Lint, auditoria de dependências, bloco 7, testes dos 13 núcleos com programas próprios e pelo teste integrado midp-161. O Java ME agora apresenta a imagem pela Activity do Forja usando memória compartilhada com o serviço isolado. O [teste isolado](https://github.com/MxlFall/Forja_Emulador/actions/runs/53024279585) e o integrado verificaram o primeiro quadro, a tecla 5 e a recuperação do RMS na segunda sessão. O integrado confirmou a rota Saves/RMS do jogo de teste. A execução dos jogos comerciais continua sem validação individual.

No Android 13 passaram os cenários de atualização da 1.1.9 e da 1.1.12. Também passaram a preparação dos dados na 1.1.19 e a verificação desses dados após a instalação da 1.1.20. O cenário seguinte esperava uma pasta ausente, mas o próprio teste da 1.1.19 havia criado Documents/.Forja. Isso bloqueou a assinatura. scripts/storage-route149.sh e scripts/relocate-fixture163.sh agora mantêm os dados na pasta original até confirmar a atualização. Em seguida, apenas no emulador descartável, movem a biblioteca de teste e verificam o save e o slot antes de exigir a recuperação do caminho. scripts/test-storage-fixture163.py cobre a preservação e a recusa de cenários inválidos. Os testes do aplicativo permanecem obrigatórios.

## Revisão da PR 33 • candidata 1.1.20 (31)

Na execução [53035252435](https://github.com/MxlFall/Forja_Emulador/actions/runs/53035252435), o teste da atualização da 1.1.12 chegou ao retorno do Ren’Py 7. O Android 13 iniciou outro processo para RuntimeSmokeActivity e o teste recusou o estado salvo. A execução [53065553740](https://github.com/MxlFall/Forja_Emulador/actions/runs/53065553740) registrou abertura COLD e falha em onCreate. O log também mostra a janela do Ren’Py saindo. COLD descreve o lançamento solicitado pelo adb. Não identifica qual chamada de onCreate falhou nem prova a causa da recriação. Os registros são insuficientes para atribuir a falha a flags de configuração, memória ou tarefa residual.

A PR acrescenta screenLayout e smallestScreenSize, inicia uma tarefa limpa e permite retomar a sequência de teste. A retomada agora confere o identificador da execução, diretório temporário, fase, marcadores de etapas já verificadas, orientação e prazo original. As sete verificações de motores continuam obrigatórias. Os scripts conferem o identificador no resultado e rejeitam eventos de falha e ANR do Forja durante o teste.

### Falha de memória do PSP no Android 10

A [execução 53072273963](https://github.com/MxlFall/Forja_Emulador/actions/runs/53072273963/job/164342283635) de 646d70d passou pela compilação debug. A sessão gamepad-EBOOT.PBP informou 41.943.040 bytes para a captura. O log registrou OutOfMemoryError antes de concluir a captura e a instrumentação detectou a ausência de continue.state. Os cenários Android 13 dessa execução ficaram sem resultado.

A Activity usa um mapeamento anônimo SharedMemory por operação de captura ou restauração. O gravador assíncrono libera o mapeamento depois da escrita. O estado ainda requer memória física. Permanecem o limite de 128 MiB, formato do arquivo, validação de jogo e núcleo, digest, publicação atômica e verificação de confiança.

O teste JVM PspMapped164Test passou com mapeamento de arquivo de 40 MiB, heap de 24 MiB e limite de 8 MiB para buffers diretos. Cobriu gravação, substituição, leitura, recusa de memória insuficiente e corrupção. SmokeProgress164Test passou para as 15 fases e estados inválidos. A implementação Android de SharedMemory e a restauração via PPSSPP dependem do teste integrado no emulador.

A etapa 8 continua aberta. Exigir validação completa do commit de entrega, revisão e autorização antes da assinatura. A validação da PR é preliminar. Permanecem pendentes o APK pessoal protegido, a conferência do artefato e os testes físicos no Moto E7 e no Redmi 12C.

As seções abaixo registram as etapas anteriores e seus resultados na época de cada revisão.

## 1. Auditoria da base

A referência main consultada estava em `5d08120`, 46 commits atrás da 1.1.19 `469951b`. A branch preserva essa 1.1.19 e incorpora os ajustes de desempenho, diagnóstico e configurações de PSP de `32bed6e`. Os 17 cadastros anteriores entre os 20 pedidos não comprovavam execução. Entraram SG-1000, Intellivision e uma identificação própria para PC Engine CD. Os sistemas excluídos do escopo mantêm seus cadastros anteriores.

Em GameVault106, a revisão confirmou que motores com identidade na raiz podiam escrever em .forja-meta, enquanto o aplicativo publicava outros arquivos em Saves e Slots. A abertura podia exigir a restauração de um índice. A auditoria do código não determina a causa de uma falha específica de aparelho sem seus registros. A mudança de armazenamento está detalhada na etapa 5.

## 2 e 3. Consoles clássicos

A integração parcial de 19 plataformas usa 14 núcleos Libretro. Os arquivos principais são runtime/retro/classics158.json, classics158.py, build.py, frontend.cpp, RetroNative, RetroSession, RetroActivity, Classic158, Cartridge105, ScanRules e LocalGameDiscovery121. A lista completa de revisões e licenças declaradas está no [arquivo de dependências](../runtime/retro/classics158.json).

| Grupo | Núcleo | Evidência e limite |
|---|---|---|
| Sega | Genesis Plus GX | SG-1000, Master System, Mega Drive e Game Gear executados em Linux. Sega CD executou um CHD americano no Linux. |
| Sega | PicoDrive | Programa de 32X com ativação do adaptador e laços simples de SH-2. Cerca de 0,5 ms por quadro no computador, sem carga de jogo comercial. |
| Atari | Atari800, Stella 2014, ProSystem e Handy | Execução em Linux de programas para 8-bit, 2600, 7800 e Lynx. O teste Lynx usa BLL. Outros formatos e exigências de firmware seguem pendentes. |
| NEC | Beetle PCE Fast | PC Engine executado com SRAM. PC Engine CD executou um diagnóstico próprio em CUE/BIN. |
| SNK | Geolith, Beetle NGP | Neo Geo AES/MVS usa .neo. MVS e AES executados com um único conjunto combinado. Neo Geo Pocket foi ensaiado com .ngc, sem comprovação separada da versão monocromática. |
| Outros | Beetle WonderSwan, PokeMini | Execução em Linux de .ws e .min. Conferir Color, rotação, controles e sensores em aparelho. |
| Outros | Gearcoleco, FreeIntv, PX68K | ColecoVision, Intellivision e X68000 executados no Linux. Conferir os controles em aparelho, discos graváveis e saves internos dos jogos. |

O NDK r27c produziu 42 bibliotecas de núcleos e três da ponte JNI nas ABI armeabi-v7a, arm64-v8a e x86_64. Houve verificação ELF, símbolos, dependências e alinhamento para páginas de 16 KiB. A distribuição exige revisão das condições não comerciais de Genesis Plus GX e PicoDrive e das obrigações dos demais componentes, inclusive disponibilização do código correspondente quando aplicável.

Os testes ClassicProbe158 e ClassicPersistence159 usaram programas próprios. Para cada um dos 13 casos, dois ciclos de 240 quadros verificaram mudança de cor, PCM não nulo, serialização, reaplicação de estado e reset. Outra abertura conferiu checkpoint, importação de estado, retomada, leitura e exclusão de slot com RetroSaves. Só o diagnóstico de PC Engine disponibilizou SRAM para o teste de 2 KiB. A imagem de prévia de slot foi simulada. Sem medição de jogo real ou latência no Moto E7.

### Validação complementar dos seis sistemas com firmware

Há evidência de execução local nos 19 sistemas clássicos. O ensaio complementar usou a ponte JNI em Linux, os arquivos do titular para testes e um programa próprio. Nenhuma ROM ou BIOS foi incluída no código ou no relatório. Os arquivos originais no Drive não foram modificados.

Em nove casos, a preparação conferiu o hash da mídia, o núcleo produziu vídeo e PCM não nulo na primeira sessão e o teste gravou um estado, encerrou, reabriu, carregou o slot, avançou mais 100 quadros de emulação e excluiu o slot. O teste usa uma miniatura simulada. As verificações cobrem a chamada de carregamento e a continuidade da execução. Não comparam a cena restaurada pixel a pixel nem confirmam áudio em cada instante. Abertura, reinício e save interno são critérios distintos na matriz.

| Sistema | Material e resultado |
|---|---|
| Sega CD | The Terminator em CHD. Sonic CD europeu excedeu o limite do conector e ficou sem teste. |
| PC Engine CD | Programa HuC6280 próprio, montado com isoLINK de pce-devel/huc e carregado pela System Card 3. A troca do código por um laço inativo zerou o áudio. Falta teste comercial. |
| Neo Geo | Metal Slug com teste de slot em MVS e AES. The King of Fighters 2002 também abriu nos dois modos. Geolith tenta o conjunto combinado quando falta aes.zip. |
| ColecoVision | Gateway to Apshai e Donkey Kong em BIN. A primeira sequência de entrada não produziu áudio. Pressionar a tecla 1 e o botão de ação permitiu confirmar o sinal nos dois jogos. Decathlon permanece vazio no Drive. |
| Intellivision | 4-TRIS de 2001 funcionou com o cabeçalho Intellicart e a extensão original .int. A versão de 2000 e Treasure of Tarmin também abriram. |
| Sharp X68000 | Pac-Mania em DIM e Akumajou Dracula em M3U com dois DIM. Ambos os disquetes foram montados. As duas cópias sem sufixo de variante do primeiro disco têm o mesmo conteúdo. A SRAM e a configuração ficaram separadas por jogo. Não foi comprovada a gravação permanente de mudanças nos disquetes. |

Sharp passou por uma execução com entrada de teclado simulada após o primeiro ensaio silencioso. O custo no computador variou com a carga e por vezes excedeu 16,7 ms por quadro. Verificar com jogos longos em ARM, inclusive a apresentação após restaurar o estado do jogo de dois discos. O ensaio observou uma só cor nos 100 quadros seguintes à recarga desse slot, com áudio presente. Não há comprovação de fluidez no Moto E7.

### Importação de BIOS

Em Opções do jogo, abrir **Firmware e BIOS → Importar BIOS ou pacote ZIP**. O seletor nativo recebe um arquivo de cada vez. O Forja guarda as BIOS reconhecidas em `.Forja/BIOS` e prioriza o diretório BIOS do console quando encontra o conjunto local. O limite de entrada para pacotes é 128 MiB. A validação de nome, tamanho e estrutura não certifica a autenticidade.

O pacote de 93.751.674 bytes forneceu nove arquivos reconhecidos. A segunda importação com as duas BIOS de Intellivision adicionou zero arquivos. O ZIP também continha memória e configuração do Sharp, ignoradas pelo importador. A BIOS original do ColecoVision veio de outro arquivo. Para um pacote 7z, selecionar a ROM da BIOS já extraída. O importador preserva arquivos diferentes que tenham o mesmo nome e recusa o conflito. Uma falha de escrita em lote pode deixar os arquivos já confirmados. Repetir a importação aproveita os arquivos iguais.

| Sistema | Arquivos indicados pelo código |
|---|---|
| Sega CD | Mídia compatível e bios_CD_U.bin, bios_CD_E.bin ou bios_CD_J.bin da região |
| PC Engine CD | Mídia e syscard3.pce |
| Neo Geo | Conjunto .neo compatível e neogeo.zip para MVS ou aes.zip ou conjunto combinado para AES |
| ColecoVision | Cartucho e colecovision.rom, coleco.rom ou os7.u2 de 8192 bytes |
| Intellivision | Cartucho, exec.bin e grom.bin |
| Sharp X68000 | Disquetes DIM/XDF, keropi/iplrom.dat e keropi/cgrom.dat |

A detecção usa assinaturas, extensões, contexto e limites de tamanho. Não cobre todo ROM set. CHD requer contexto em casos ambíguos. Os testes com M3U em Sega CD, PC Engine CD e X68000 cobrem preparação de duas mídias e recusa de caminhos inseguros. Falta conferir troca efetiva durante a partida, escrita de disquetes de trabalho e custo de cópias temporárias em aparelhos com pouco espaço.

## 4. Java ME

Midlet158 e Midlet158Test verificam manifesto, classe inicial, vínculo de JAD com JAR local e rejeição de endereços remotos e caminhos fora da pasta. O ensaio de runtime/j2me/test-host158.sh usou FreeJ2ME-Plus em JVM de computador. O programa próprio desenhou em 240 × 307 e 320 × 227, recebeu a tecla 53 e releu o valor 42 em RMS. Nenhum jogo comercial foi testado.

O inventário estático de runtime/j2me/audit160.py encontrou 55 classes em Shrek Para Sempre, 11 em Gangstar 2 e 18 em Dragon Ball Z. Os nomes de classes externas fora de java/ tinham arquivos correspondentes no código do FreeJ2ME-Plus. Shrek referencia também Nokia UI e M3G. A análise não verifica métodos, implementações incompletas ou carregamento por reflexão. Nenhum dos três JAR comerciais foi executado.

### Integração Android 161 em validação

O motor Android é uma implementação parcial de MIDP com conversão de classes para DEX pelo dalvik-dx 14.0.0_r21 (Apache 2.0). FreeJ2ME-Plus ficou restrito ao ensaio em computador. O aplicativo abre o JAR local em modo de leitura e envia um descritor ao serviço isolado. O serviço verifica o conteúdo por SHA-256 antes de converter e carregar as classes em memória. O aplicativo recebe apenas eventos definidos e registros limitados a 192 KiB por jogo, gravados atomicamente em `Saves/RMS/records.dat`. O teclado oferece direcionais, OK, números, asterisco, cerquilha e seleções esquerda e direita. Resolução, tamanho e opacidade usam `Controles/midp.dat`. Há entradas para gamepad, toque, vibração e áudio via MediaPlayer.

Foram modificados o lançamento e a atualização da biblioteca em ForjaFolders e forja-start.js, a rota em GameVault106, GameStorage159 e LibraryData109, a leitura de manifesto em Midlet158, o manifesto Android, o Gradle, o inventário de dependências e a validação no GitHub. O código novo fica em runtime/j2me/android. A compilação parcial com android.jar passou. MidletPackage161Test converteu os três JARs acima e os dois programas próprios em DEX. Um manifesto com BOM foi corrigido no leitor. Rms161Test passou em reabertura, substituição, remoção, rejeição de dados truncados e reversão por erro de escrita.

O teste Android MidletAndroid161 usa Probe161 gerado em tempo de teste e exige acesso a recurso, primeira imagem, tecla 5, um único arquivo de progresso e nova execução com leitura do valor anterior. Falta obter o resultado no Android. Os jogos comerciais não são incorporados ao aplicativo. Conversão bem-sucedida não garante execução. Faltam validação individual dos três títulos, APIs específicas como M3G, perfis completos, medições em ARM, toque, controle físico, vibração e áudio reais. O motor ainda não oferece estados instantâneos. O leitor usa o JAD local para associar o JAR e não baixa jogos. Títulos que dependem de atributos exclusivos do JAD não estão validados.

## 5. Armazenamento, controles e biblioteca

A gravação ativa passou para a pasta de dados do jogo. GameStorage159 e GameVault106 validam identidade, caminhos, colisões e conteúdo antes de descartar uma duplicata conhecida. A migração registra uma operação pendente e pode retomar movimentos interrompidos. A troca de arquivos de controle usa gravação temporária com verificação. Arquivos nativos ainda dependem das garantias de cada motor.

| Motor | Save ativo | Slot |
|---|---|---|
| Cartuchos e PS1 | Saves/Retro | Slots |
| PSP | Saves/PSP/MemoryStick/PSP/SAVEDATA | Slots |
| Visual Novel | Saves/RenPy7 ou Saves/RenPy8 | Slots/RenPy7 ou Slots/RenPy8 |
| RPG Maker | Saves, conforme a geração | Slots, conforme a geração |

As subdivisões separam formatos nativos. O rótulo do slot fica nos metadados. O identificador físico permanece estável para o motor. Miniaturas, apontadores, identidade, dados temporários de continuidade e arquivos divergentes podem continuar presentes. A rotina não apaga arquivos desconhecidos para liberar espaço. Uma divergência no destino interrompe a migração para impedir sobrescrita. Um vínculo inválido ou uma pasta sem permissão continuam podendo impedir a abertura.

O índice anterior serve para importação quando necessário. Depois da migração, o jogo abre os arquivos ativos diretamente. A opção de conferência da biblioteca consulta esses arquivos. A escrita de cópias no formato antigo ficou restrita ao gerador LegacyVault119 dos testes. Foram revisados ForjaFolders, VnLaunchSource, ForjaDiagnostics116, PcSaveImport109, RetroSession, RetroSaves, RecoveryScope147, RpgRuntimePaths113, PspStorage140, LibraryData109 e o preparo do Ren'Py.

**Resultados locais** — GameStorage159Test aprovou colisão, link simbólico, interrupção, retomada e rotas. StorageUpgrade159Test passou em 29 cenários sintéticos sobre JVM com substitutos de contexto Android. Em cada cenário, a migração preservou um arquivo manual, removeu a duplicata comprovada e fez três sobrescritas. A reabertura suportou índice antigo corrompido e perda do marcador. A exclusão não ressuscitou o slot. Só os dez motores anteriores têm histórico de uso real na base. Os 19 casos novos exercitam o contrato de arquivos.

Os testes do Chromium passaram em 14 fabricantes, 46 plataformas, temas, navegação, tags, reinício e orientação. As 13 capas originais foram mantidas. Mattel usa texto por enquanto. O teste usa dados simulados. A preparação dos controles verificou 27 projeções de perfis e máscaras. Restam testes com toque, gamepad, sobreposição, rótulos e teclas especiais.

## 6. Regressão e desempenho

- 77 comandos locais de compilação e testes da rotina Android passaram. Essa contagem inclui compiladores. A compilação Java parcial usou android.jar e substituto do centro de tradução. A validação de todo o aplicativo depende do Gradle e do dispositivo Android.
- NES, SNES, GB, GBC, GBA e N64 passaram por ensaios nativos em computador. PS1 executou dois discos de teste e verificou cartões de memória. PSP passou por testes de ciclo de vida, apresentação, entrada, áudio e persistência com núcleo simulado. Não há uma nova medição de PPSSPP no celular.
- RPG Maker passou pelos testes locais de preparação, continuidade e regressão. Ren'Py e RPG Maker também passaram pelos cenários de dados. Ainda faltam sessões completas, traduções e controles em Android.
- A revisão encontrou uma rejeição dos identificadores novos na validação dos caminhos, testes que exigiam a antiga cópia e expectativas desatualizadas da interface. Corrigidos no código e nas verificações locais. O teste de reinstalação preserva a leitura de conteúdo, capas, configurações e controles. A aprovação do procedimento real segue pendente.

## 7. Validação de entrega

A [execução anterior](https://github.com/MxlFall/Forja_Emulador/actions/runs/52930584836) falhou na compilação da instrumentação. No teste 32X, position() retornava Buffer e a chamada encadeada putInt não compilava com a API usada. As chamadas foram separadas. A nova verificação javac --release 8 passou localmente. A execução [52980449985](https://github.com/MxlFall/Forja_Emulador/actions/runs/52980449985) compilou, passou pela verificação do pacote, auditoria de dependências e instrumentação do PSP e do bloco 7. No emulador Android 10 x86_64, 13 de 13 programas clássicos passaram tanto em ClassicProbe158 (vídeo, áudio com sinal e estado) quanto em ClassicPersistence159 (duas sessões, slot, continuidade e SRAM quando exposta). Isso não comprova jogabilidade nem velocidade no Moto E7. Esses resultados são da revisão 2a6d9e1, anterior à integração Android de Java ME.

O mesmo fluxo falhou mais adiante em RuntimeSmokeActivity, no primeiro cenário RGSS, com “Unexpected empty Confs”. Não chegou às atualizações no Android 13. RpgClassicPerformance e RpgControlSettingsStore criavam Confs ao consultar valores padrão. O adaptador em runtime/rpgm/stage-integrated.py agora monta caminhos sem criar pastas ao ler configurações de XP/VX/VX Ace e MV/MZ. A criação ocorre na escrita em RpgRuntimePaths113.java. PluginData também espera a primeira escrita. O teste scripts/test-rpgm-lazy161.py passou, incluindo reabertura e substituição sem duplicar os dados. Os testes de runtime/rpgm/validate-port.py passaram. A asserção Android original continua obrigatória na próxima execução.

O fluxo interno android-validation.yml inclui Android 10, 13 programas em processos separados e atualização em Android 13 com dados semeados pelo código arquivado de 1.1.19. O instalador anterior é recompilado em debug com dependências de teste. Isso não comprova a compatibilidade com o certificado original. A etapa final precisa de validação funcional em ARM, cobertura dos seis sistemas com firmware em Android e validação do Java ME, atualização assinada sobre a versão anterior e revisão de licenças. A candidata usa versionCode 31 e versionName 1.1.20, mantendo o mesmo identificador. A alteração permite testar a atualização a partir da 1.1.19, código 30. Nenhuma chave é necessária para reproduzir os testes locais.

A [validação da candidata e636ca5](https://github.com/MxlFall/Forja_Emulador/actions/runs/52986689105) foi iniciada com o teste isolado Java ME e a correção do RPG Maker. O fluxo de assinatura em android-personal.yml ainda apontava para a versão 1.1.18. A referência agora é o artefato protegido 18284154317 da [execução da 1.1.19](https://github.com/MxlFall/Forja_Emulador/actions/runs/52843666022), com commit 469951bb e código 30. A validação de atualização usa a base de teste dessa versão sem alterar seus dados de origem. Foram verificadas a sintaxe dos fluxos e as regras de instrumentação. Nenhum certificado foi lido ou confirmado localmente e nenhuma assinatura foi disparada.

A execução 52986689105 parou no teste de integridade de RpgModernConfig antes de iniciar o emulador. A adaptação da leitura passou para o chamador em RpgModernActivity. A classe RpgModernConfig voltou a ser copiada byte por byte e o teste de igualdade foi preservado. Foram acrescentadas verificações das duas consultas sem criação de pasta. runtime/rpgm/preflight.py e scripts/test-rpgm-lazy161.py passaram localmente após a correção.
