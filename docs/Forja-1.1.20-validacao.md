# Forja 1.1.20 em desenvolvimento

**Decisão de entrega** — validação incompleta. Nenhum dos 20 sistemas recebeu aprovação final no Android. Não instalar esta branch sobre dados únicos sem cópia de segurança. Não há APK de distribuição desta etapa.

Código avaliado em `58bd2da` na branch `forja/plataformas-120`. [Matriz com os 16 critérios por plataforma](Forja-1.1.20-matriz.csv) · [Validação interna no GitHub](https://github.com/MxlFall/Forja_Emulador/actions/runs/52930584836)

Na matriz, **NV** indica que o critério não foi validado. **Amostra** indica testes locais das regras de identificação, seleção e preparação com arquivos gerados. **Mapa** indica conferência do perfil e da máscara de botões. **Linux JNI** indica execução dos núcleos nativos pelo mesmo código de ponte do Forja. **JVM** indica o protótipo de desktop. Tocar, escutar e jogar no Android ainda exigem ensaio separado. Formatos encaminhados podem ter variantes incompatíveis.

## 1. Auditoria da base

A referência main consultada estava em `5d08120`, 46 commits atrás da 1.1.19 `469951b`. A branch preserva essa 1.1.19 e incorpora os ajustes de desempenho, diagnóstico e configurações de PSP de `32bed6e`. Os 17 cadastros anteriores entre os 20 pedidos não comprovavam execução. Entraram SG-1000, Intellivision e uma identificação própria para PC Engine CD. Os sistemas excluídos do escopo mantêm seus cadastros anteriores.

Em GameVault106, a revisão confirmou que motores com identidade na raiz podiam escrever em .forja-meta, enquanto o aplicativo publicava outros arquivos em Saves e Slots. A abertura podia exigir a restauração de um índice. A auditoria do código não determina a causa de uma falha específica de aparelho sem seus registros. A mudança de armazenamento está detalhada na etapa 5.

## 2 e 3. Consoles clássicos

A integração parcial de 19 plataformas usa 14 núcleos Libretro. Os arquivos principais são runtime/retro/classics158.json, classics158.py, build.py, frontend.cpp, RetroNative, RetroSession, RetroActivity, Classic158, Cartridge105, ScanRules e LocalGameDiscovery121. A lista completa de revisões e licenças declaradas está no [arquivo de dependências](../runtime/retro/classics158.json).

| Grupo | Núcleo | Evidência e limite |
|---|---|---|
| Sega | Genesis Plus GX | SG-1000, Master System, Mega Drive e Game Gear executados em Linux. Sega CD só teve teste de mídia. |
| Sega | PicoDrive | Programa de 32X com ativação do adaptador e laços simples de SH-2. Cerca de 0,5 ms por quadro no computador, sem carga de jogo comercial. |
| Atari | Atari800, Stella 2014, ProSystem e Handy | Execução em Linux de programas para 8-bit, 2600, 7800 e Lynx. O teste Lynx usa BLL. Outros formatos e exigências de firmware seguem pendentes. |
| NEC | Beetle PCE Fast | PC Engine executado com SRAM. PC Engine CD só teve teste de mídia. |
| SNK | Geolith, Beetle NGP | Neo Geo AES/MVS usa .neo. Falta testar os dois modos. Neo Geo Pocket foi ensaiado com .ngc, sem comprovação separada da versão monocromática. |
| Outros | Beetle WonderSwan, PokeMini | Execução em Linux de .ws e .min. Conferir Color, rotação, controles e sensores em aparelho. |
| Outros | Gearcoleco, FreeIntv, PX68K | ColecoVision, Intellivision e X68000 com integração de código e arquivos. Falta abrir software autorizado, conferir teclado numérico, teclado físico, mouse, discos, som e saves. |

O NDK r27c produziu 42 bibliotecas de núcleos e três da ponte JNI nas ABI armeabi-v7a, arm64-v8a e x86_64. Houve verificação ELF, símbolos, dependências e alinhamento para páginas de 16 KiB. A distribuição exige revisão das condições não comerciais de Genesis Plus GX e PicoDrive e das obrigações dos demais componentes, inclusive disponibilização do código correspondente quando aplicável.

Os testes ClassicProbe158 e ClassicPersistence159 usaram programas próprios. Para cada um dos 13 casos, dois ciclos de 240 quadros verificaram mudança de cor, PCM não nulo, serialização, reaplicação de estado e reset. Outra abertura conferiu checkpoint, importação de estado, retomada, leitura e exclusão de slot com RetroSaves. Só o diagnóstico de PC Engine disponibilizou SRAM para o teste de 2 KiB. A imagem de prévia de slot foi simulada. Sem medição de jogo real ou latência no Moto E7.

### Material que ainda falta

Usar programas próprios ou autorizados e firmware obtido legalmente. O aplicativo consulta a pasta BIOS do respectivo console. Não há firmware proprietário novo nos artefatos deste trabalho.

| Sistema | Arquivos indicados pelo código |
|---|---|
| Sega CD | Mídia compatível e bios_CD_U.bin, bios_CD_E.bin ou bios_CD_J.bin da região |
| PC Engine CD | Mídia e syscard3.pce |
| Neo Geo | Conjunto .neo compatível e neogeo.zip para MVS ou aes.zip para AES |
| ColecoVision | Cartucho e colecovision.rom, coleco.rom ou os7.u2 de 8192 bytes |
| Intellivision | Cartucho, exec.bin e grom.bin |
| Sharp X68000 | Disquetes DIM/XDF, keropi/iplrom.dat e keropi/cgrom.dat |

A detecção usa assinaturas, extensões, contexto e limites de tamanho. Não cobre todo ROM set. CHD requer contexto em casos ambíguos. Os testes com M3U em Sega CD, PC Engine CD e X68000 cobrem preparação de duas mídias e recusa de caminhos inseguros. Falta conferir troca efetiva durante a partida, escrita de disquetes de trabalho e custo de cópias temporárias em aparelhos com pouco espaço.

## 4. Java ME

Midlet158 e Midlet158Test verificam manifesto, classe inicial, vínculo de JAD com JAR local e rejeição de endereços remotos e caminhos fora da pasta. O ensaio de runtime/j2me/test-host158.sh usou FreeJ2ME-Plus em JVM de computador. O programa próprio desenhou em 240 × 307 e 320 × 227, recebeu a tecla 53 e releu o valor 42 em RMS. Nenhum jogo comercial foi testado.

**Bloqueio** — o protótipo depende de APIs de desktop e transformação de bytecode. A execução de código de jogos dentro do processo com acesso à biblioteca exige isolamento. Faltam o runtime para Android, integração de teclado e perfis, áudio, vibração, gamepad, persistência dentro do aplicativo e testes individuais de MIDP, CLDC e APIs de fabricantes.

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

- 75 comandos locais de compilação e testes da rotina Android passaram. Essa contagem inclui compiladores. A compilação Java parcial usou android.jar e substituto do centro de tradução. A validação de todo o aplicativo depende do Gradle e do dispositivo Android.
- NES, SNES, GB, GBC, GBA e N64 passaram por ensaios nativos em computador. PS1 executou dois discos de teste e verificou cartões de memória. PSP passou por testes de ciclo de vida, apresentação, entrada, áudio e persistência com núcleo simulado. Não há uma nova medição de PPSSPP no celular.
- RPG Maker passou pelos testes locais de preparação, continuidade e regressão. Ren'Py e RPG Maker também passaram pelos cenários de dados. Ainda faltam sessões completas, traduções e controles em Android.
- A revisão encontrou uma rejeição dos identificadores novos na validação dos caminhos, testes que exigiam a antiga cópia e expectativas desatualizadas da interface. Corrigidos no código e nas verificações locais. O teste de reinstalação preserva a leitura de conteúdo, capas, configurações e controles. A aprovação do procedimento real segue pendente.

## 7. Validação de entrega

O fluxo interno android-validation.yml inclui Android 10, 13 programas em processos separados e atualização em Android 13 com dados semeados pelo código arquivado de 1.1.19. O instalador anterior é recompilado em debug com dependências de teste. Isso não comprova a compatibilidade com o certificado original. A etapa final precisa de validação funcional em ARM, cobertura dos seis sistemas com firmware e do Java ME, atualização assinada sobre a versão anterior e revisão de licenças. O identificador, versionCode 30 e versionName 1.1.19 foram preservados na base de trabalho até a liberação. Nenhuma chave é necessária para reproduzir os testes locais.
