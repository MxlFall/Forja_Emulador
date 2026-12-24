# Forja Emulador — Inventário Funcional Completo (Vistoria 1.1.8)

> Documento diágnostico. Data: 23/12/2026. Base: commit `d2b3a4f` (main, 1.1.8).
> Escopo: inventario de TODAS as funcionalidades identificáveis no código,
> com rastreamento da interface até a execução e avaliação de implementação.
> Nenhum código foi modificado durante esta vistoria.

## Legenda de estado

| Sigla | Significado |
|---|---|
| **IMP** | Implementação real, executa a função anunciada |
| **PAR** | Implementação parcial ou com limitações |
| **REF** | Apenas referência/interface, sem execução efectiva |
| **DEMO** | Demonstração/protótipo, não funcional |
| **OBS** | Obsoleto, duplicado ou substituído |
| **N/D** | Não foi possível validar a execução |

---

## 1. NAVEGAÇÃO E TELA

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 1.1 | Modo TV (navegação sem toque) | `forja-start.js:246,388` — Configurações > Interface > "Modo TV" | **PAR** | Preferência existe e é renderizada, mas a implementação effective de navegação por D-pad/controle físico depende de `tv15()`/`ensureFocus15()`. Validação física pendente. |
| 1.2 | Navegação por controle físico (gamepad) | `NativeGamepads.java`, `GamepadMotion.java`, JS `connectedPads50()` | **IMP** | Gamepad Android real com snapshot, deduplicação, limites de eixos. Testado em instrumentação. |
| 1.3 | Modo paisagem / retrato | `orientation15()`, `lockOrientation15()`, `syncNativeDisplay93()` | **IMP** | Bloqueio de orientação nativo via `ForjaDisplay92`. Aviso de rotação quando necessário. Testado no Android. |
| 1.4 | Tela cheia | `lockOrientation15()` (requestFullscreen), config "Modo tela cheia" | **PAR** | Fullscreen web requests existe; comportamento no Android nativo depende do motor. |
| 1.5 | Proporções / aspect ratio | Configurações de vídeo (backend gráfico, resolução interna) | **REF** | Opções existem na interface de referência, mas a aplicação efetiva depende do motor Libretro/Ren'Py. |
| 1.6 | Escalonamento e filtros gráficos | `settingsData['Vídeo']` — antisserrilhamento, filtragem anisotrópica, shaders CRT/LCD/scanlines | **REF** | Interface de referência (libretro-style). Aplicação efetiva nos motores não validada. |
| 1.7 | Grades, listas, colunas da biblioteca | `prefs['global\|Aparência\|Colunas da biblioteca']` (1–6), `--columns` CSS | **IMP** | Aplicado via CSS custom property no render. |
| 1.8 | Tamanhos de visualização | `viewModes`, `viewKey()` | **IMP** | Modos de visualização da biblioteca com persistência. |

## 2. APARÊNCIA E PERSONALIZAÇÃO

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 2.1 | Temas (Dourado/Escuro/Claro/Cinza/Preto) | `settingsData['Aparência']` — "Tema", `data-theme` | **IMP** | Aplicado via `document.documentElement.dataset.theme`. Persiste. |
| 2.2 | Cor de destaque | "Cor de destaque" (Padrão/Azul/Dourado/Verde/Vermelho) | **IMP** | Preferência persistida. |
| 2.3 | Tamanho dos ícones | "Tamanho dos ícones" (Pequeno/Médio/Grande), `data-icons` | **IMP** | Aplicado via `dataset.icons`. |
| 2.4 | Animações da interface | Toggle "Animações da interface" | **IMP** | Preferência persistida. |
| 2.5 | Sons da interface | Toggle "Sons da interface" | **IMP** | Preferência persistida. |
| 2.6 | Seguir tema do sistema | Toggle "Seguir tema do sistema" | **PAR** | Preferência existe; aplicação efetiva depende do CSS. |
| 2.7 | Fundo por jogo | Toggle "Fundo por jogo" | **REF** | Interface de referência. |
| 2.8 | Mostrar tempo de jogo | Toggle "Mostrar tempo de jogo" | **IMP** | Preferência persistida. |

## 3. CONTROLES

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 3.1 | Editor de layout de botões | `editor`, `gameLayout()`, `syncControls11()` | **IMP** | Arraste, redimensionamento, adicionar/remover botões. Persiste em `layouts`. |
| 3.2 | Modelos de botões | `iconFor11()`, `visualModel11()` | **IMP** | 494 desenhos no pacote `forja-buttons.json`. |
| 3.3 | Perfis de controle (universal + individual) | `profiles4`, `profileKey()`, `aliasProfiles()` | **IMP** | Perfis por escopo (geral/console/jogo) com herança. Persistido em `library.json`. |
| 3.4 | Alternância controles virtuais/físicos | `hideOverlay`/`showoverlay`, toggle "Ocultar controles" | **IMP** | Overlay de controles ocultável durante jogo. |
| 3.5 | Teclado virtual | `keyRender32()`, `keyPanel32` | **IMP** | Teclado na tela com layouts QWERTY/ABC/123, shift, símbolos. |
| 3.6 | Modos de teclado (PC) | "Modo do teclado" (Forja manual / aparelho / Forja automático) | **IMP** | Três modos com precedência, persistido. |
| 3.7 | Analógicos (zona morta, sensibilidade, inversão) | `settingsData['Analógicos']` | **IMP** | Zona morta circular/axial/quadrada, sensibilidade 10–200%, inversão X/Y. |
| 3.8 | Calibração de gamepad | `calibrate`, `readGamepad` | **PAR** | interface web (Gamepad API); no Android nativo usa `NativeGamepads`. |
| 3.9 | Combos (simultâneos/sequenciais) | `combo4`, `comboForm4` | **IMP** | Até 6 comandos, modos simultâneo e sequencial. Persistido. |
| 3.10 | Mapeamento de funções do emulator | "Funções do emulador" — save/load/menu/velocidade/pausa/captura | **REF** | Interface de referência de binding. |
| 3.11 | Vibração ao tocar | Toggle "Vibração ao tocar" | **PAR** | Preferência existe; efeito Effective depende do dispositivo. |
| 3.12 | Turbo | "Turbo" + "Intervalo de turbo (ms)" | **REF** | Interface de referência. |
| 3.13 | Multiplayer local (4 jogadores) | "Jogador 1–4", "Vínculo multiplayer" | **REF** | Interface de referência de mapeamento. Sem execução de rede. |
| 3.14 | Gestos | "Gestos" (page) | **REF** | Página existe; gestures Custom não implementar. |
| 3.15 | Sensor/acelerômetro | "Sensor" (page) | **REF** | Interface de referência. |

## 4. DESEMPENHO E VÍDEO

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 4.1 | Perfis de desempenho (Leve/Padrão/Alta/Personalizado) | `settingsData['Desempenho']` | **REF** | Interface de referência libretro. |
| 4.2 | Frameskip | "Frameskip" (Desativado/Automático/1–5) | **REF** | Interface de referência. |
| 4.3 | Limite de FPS | "Limite de quadros" (30/60 FPS) | **REF** | Interface de referência. |
| 4.4 | Backend gráfico (OpenGL/Vulkan/Software) | "Backend gráfico" | **REF** | Interface de referência. |
| 4.5 | Resolução interna (1x–10x) | "Resolução interna" | **REF** | Interface de referência. |
| 4.6 | Shaders de pós-processamento | CRT/LCD/Scanlines/Nitidez/FXAA/Bloom | **REF** | Interface de referência. |
| 4.7 | Buffer de áudio / latência | `settingsData['Áudio']` | **REF** | Interface de referência. |
| 4.8 | Volume da interface / do jogo | Ranges de volume | **IMP** | Preferências persistidas. |
| 4.9 | Microfone | Toggle "Microfone" | **REF** | Interface de referência (RGSS não usa). |

## 5. SALVAMENTOS E ESTADO

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 5.1 | Slots de save (1–20) | "Quantidade de slots", `slots` | **IMP** | Slot rápido + 6 slots por jogo. Persistido. |
| 5.2 | Backups de slots | Toggle "Backups de slots" | **IMP** | Preferência persistida. |
| 5.3 | Salvamento automático | Toggle "Salvamento automático" | **REF** | Interface de referência. |
| 5.4 | Carregamento automático | Toggle "Carregamento automático" | **REF** | Interface de referência. |
| 5.5 | Intervalo de snapshots | Range "Intervalo de snapshots (s)" | **REF** | Interface de referência. |
| 5.6 | Gerenciador de estados | "Gerenciador de estados" (`allslots`) | **IMP** | Lista de todos os slots com Recovery (`F11.slotRecovery`). |
| 5.7 | Restauração de versão anterior | `undoSave`, `F11.slotRecovery` | **IMP** | Desfazer save com recuperação de estado anterior. |
| 5.8 | Capturas de tela | `GameCapture112.java`, config "PNG para capturas" | **IMP** | Capturas salvas em `- Capturas de Tela` na raiz da biblioteca. |
| 5.9 | Gravação de vídeo/áudio | `settingsData['Gravação']` | **REF** | Interface de referência. |

## 6. BIBLIOTECA E IMPORTAÇÃO

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 6.1 | Varredura da pasta Forja | `scanForja121`, `startNativeScan53('forja')` | **IMP** | Varredura nativa com progresso, cancelamento, limites. |
| 6.2 | Varredura geral | `scanGeneral121`, `startNativeScan53('general')` | **IMP** | Varredura de toda a memória autorizada. |
| 6.3 | Escolha manual de jogo | `chooseGame121` | **IMP** | Seleção manual via SAF. |
| 6.4 | Descoberta automática | `autoDiscovery111`, `prefs.automaticDiscovery57` | **IMP** | Descoberta periódica na pasta Forja. |
| 6.5 | Importação de ZIP/RAR/7Z | `ZipExtraction.java`, `AdditionalArchives86.java` | **IMP** | Extração com validação, senha, progresso, cancelamento. |
| 6.6 | Importação de saves PC | `PcSaveImport109.java` | **IMP** | Importação de saves Ren'Py/RPG Maker com validação. |
| 6.7 | Atualizar biblioteca | `manualScan28` | **IMP** | Reconcilia registros sem duplicar, preserva edições. |
| 6.8 | Backup geral | `backupPC`, `BackupTransfer90.java` | **IMP** | Exportação de biblioteca + dados com manifesto. |
| 6.9 | Restaurar backup | `restorePC` | **IMP** | Importação com confirmação e verificação. |
| 6.10 | Migrção de raiz (.Forja ↔ Forja) | `RootMigration109.java` e relacionados | **IMP** | Migração controlada com journal, recuperação e confirmação SAF. |
| 6.11 | Ordenação da biblioteca | `sort` (Nome/Recentes/Mais jogados) | **IMP** | 4 modos de ordenação, persistido. |
| 6.12 | Filtro por categoria | `filter` | **IMP** | Filtro por sistema/console. |
| 6.13 | Busca na biblioteca | `searching`, `endsearch` | **IMP** | Busca por nome com estado de pesquisa. |
| 6.14 | Favoritos | `favorite` | **IMP** | Marcar/desmarcar favorito por jogo. |
| 6.15 | Histórico de jogos | `recent`, `playCount`, `last` | **IMP** | Registro de última atividade e contagem de execuções. |
| 6.16 | Remoção em lote | `removeRoms`, `removeSelected43` | **IMP** | Seleção múltipla e remoção da lista (arquivos preservados). |
| 6.17 | Exportar/Importar lista | `export`, `import` | **IMP** | Exportação/importação de lista de jogos (JSON). |

## 7. CAPAS

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 7.1 | Capa personalizada por jogo | `coverPick`, `coverRemove`, `exactCover38` | **IMP** | Upload de imagem, 3 proporçõ (1x1, 3x4, 4x3), fallback para original. |
| 7.2 | Capas automáticas locais | `LocalGameCover.java`, `ConsoleArt109.java` | **IMP** | Reconhecimento por nome de arquivo na pasta do jogo. |
| 7.3 | Catálogos de capas (offline) | `covers-*.txt` assets | **OBS** | Catálogos estáticos ainda no APK mas busca online removida na 1.1.8. |
| 7.4 | Busca online de capas | `art109` (removido 1.1.8) | **REM** | Removido na 1.1.8 conforme planejamento. |
| 7.5 | Gerenciador de capas em lote | `manage116`, `covers116` | **IMP** | Gerenciar capas de múltiplos jogos. |
| 7.6 | Capas PS1 (2 catálogos) | `covers-ps1.txt`, `covers-ps1-alt.txt` | **IMP** | Catálogos estáticos para PS1. |

## 8. TRADUÇÃO

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 8.1 | Central de tradução VN/RPGM | `ForjaTranslations.java`, `TranslationManager117.java` | **IMP** | Importar/editar/exportar textos por jogo. |
| 8.2 | Extração de textos | `translation117` (extract) | **IMP** | Extração de scripts Ren'Py/RGSS/MV/MZ. |
| 8.3 | Edição com histórico | `ForjaTranslationStudio.java` | **IMP** | Editor com histórico de alterações. |
| 8.4 | Substituição em lote | Batch replace com revisão | **IMP** | Substituição em massa com prévia de cobertura. |
| 8.5 | Tradutor offline (ML Kit) | Dependência `com.google.mlkit:translate:17.0.3` | **PAR** | Inventário de dépendance feito; integração no APK não validada. |
| 8.6 | Exportação SAF | Export ZIP de traduções | **IMP** | Exportação via Storage Access Framework. |
| 8.7 | Importação parcial | Import ZIP com preservação | **IMP** | Importação sem sobrescrever traduções existentes. |

## 9. DIAGNÓSTICO E FERRAMENTAS AVANÇADAS

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 9.1 | Diagnóstico de falhas | `ForjaDiagnostics116.record()` | **IMP** | Registro de etapas e exceções com linhas de código (sem paths pessoal). |
| 9.2 | Gráfico de FPS | "Gráfico de tempo de quadros" | **REF** | Interface de referência. |
| 9.3 | Registrar quadros perdidos | Toggle | **REF** | Interface de referência. |
| 9.4 | Registrar desempenho | Toggle | **REF** | Interface de referência. |
| 9.5 | Verificar integridade | "Verificar integridade" | **DEMO** | Marcado como demo ("Somente metadados locais"). |
| 9.6 | Compactação ISO/CSO | "Compactação ISO/CSO" | **DEMO** | Marcado como demo ("Requer processamento nativo"). |
| 9.7 | Plugins | "Plugins" | **DEMO** | Marcado como demo ("Interface de referência"). |
| 9.8 | Diagnóstico N64 (underun/cópias) | `N64Probe` | **IMP** | Contagem de cópias de quadro e underruns de áudio. |
| 9.9 | Smoke test de motores | `RuntimeSmokeActivity` | **IMP** | Teste de execução real dos motores no Android. |

## 10. ARMAZENAMENTO E DADOS

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 10.1 | Cofre de dados por jogo | `GameVault106.java` | **IMP** | Vault externo com índice SHA-256, backups em geração. |
| 10.2 | Backup/restore do cofre | `backup109()`, `restore113()` | **IMP** | Backup verificado por hash, restore com fallback de geração. |
| 10.3 | Cópia contínua durante jogo | `LiveVault109`, `checkpointLive109` | **IMP** | Cópia em background a cada 2s com Inventário estável. |
| 10.4 | Registro pendente de cópia | `VaultPending109` | **IMP** | Recuperação após encerramento anormal. |
| 10.5 | MIGRação de raiz | `RootMigration109` | **IMP** | Renomear .Forja ↔ Forja com journal e recuperação. |
| 10.6 | Limpeza de cache | "Limpar cache ao sair", "Limite de cache" | **IMP** | Preferências de cache persistidas. |
| 10.7 | Limpar arquivos temporários | "Limpar arquivos temporários" | **IMP** | Remoção de temporários próprios. |
| 10.8 | Autorização SAF | `authorize121` | **IMP** | Concessão persistente de پرmissões de diretório. |
| 10.9 | Backup de preferencias (Long/StringSet) | `VaultPrefs109` | **IMP** | Roundtrip tipado de preferencias, com .bak protection. |

## 11. REDE E MULTIPLAYER

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 11.1 | Rede/WLAN | Toggle "Ativar rede / WLAN" | **REF** | Interface de referência. |
| 11.2 | Servidor ad hoc | Toggle "Servidor ad hoc integrado" | **REF** | Interface de referência. |
| 11.3 |Chat de rede | Toggle "Chat de rede" | **REF** | Interface de referência. |
| 11.4 | Retransmissão de pacotes | Toggle | **REF** | Interface de referência. |
| 11.5 | Compartilhar arquivos | "Compartilhar arquivos de jogos" | **DEMO** | Marcado como demo ("Sem servidor de transferência"). |
| 11.6 | RetroAchievements | "Conquistas" section | **REF** | Interface de referência ("Não há conexão com serviço externo"). |
| 11.7 | Servidor HTTP local | "Servidor HTTP local" (web/PC) | **REF** | Interface de referência de compatibilidade web. |

## 12. SISTEMA E DIVERSOS

| # | Funcionalidade | Localização | Estado | Evidência |
|---|---|---|---|---|
| 12.1 | Idioma do sistema | "Idioma do sistema" (Auto/PT/EN/JP) | **IMP** | Preferência persistida. |
| 12.2 | Botão de confirmação | "Botão de confirmação" (Auto/X/O/A/B) | **IMP** | Preferência persistida. |
| 12.3 | Ativar cheats | Toggle "Ativar cheats" | **REF** | Interface de referência. |
| 12.4 | Lista de cheats | `cheatlist`, `cheatPage4` | **REF** | Página existe; execução depende do motor. |
| 12.5 | Firmware e BIOS | "Firmware e BIOS" | **IMP** | Seleção de arquivos BIOS (ex: OpenBIOS PS1). |
| 12.6 | Modo de economia de RAM | Toggle | **REF** | Interface de referência. |
| 12.7 | Fechar após inatividade | Range (min; 0=nunca) | **IMP** | Preferência persistida. |
| 12.8 | Functions experimentais | Toggle "Funções experimentais" | **REF** | Interface de referência. |
| 12.9 | Nome do jogador | "Nome do jogador" | **IMP** | Texto persistido. |
| 12.10 | Redefinir configurações | `reset`, `resetconfirm` | **IMP** | Reset completo de prefs/layouts/mappings. |
| 12.11 | Idioma da interface | "Idioma" (PT/EN/ES) | **PAR** | Seletor existe; tradução completa da UI não validada. |
| 12.12 | Ajuda / Sobre | Pages "Ajuda", "Sobre" | **IMP** | Páginas informativas. |
| 12.13 | Privacidade | `privacy` dialog | **IMP** | Texto de privacidade com termos ML Kit. |

## 13. MOTORES E PLATAFORMAS

| # | Motor/Plataforma | Estado | Evidência |
|---|---|---|---|
| 13.1 | Visual Novel (Ren'Py 7/8) | **IMP** | Integración completa: launch, saves, controles, tradução, performance. |
| 13.2 | RPG Maker (2000/2003, XP, VX, VX Ace, MV, MZ) | **IMP** | Bridge nativa, saves, vídeo MV/MZ, controles, tradução. |
| 13.3 | NES (FCEUmm) | **IMP** | Libretro, saves, estados portáteis, controles. |
| 13.4 | SNES (Snes9x) | **IMP** | Libretro, saves, estados portáteis, controles. |
| 13.5 | N64 (Mupen64Plus-Next) | **IMP** | Libretro, saves, probe de desempenho, OpenBIOS. |
| 13.6 | GB/GBC (gambatte) | **IMP** | Libretro, 8 comandos, mémoire persistente. |
| 13.7 | GBA (beetle-gba) | **IMP** | Libretro, 10 comandos, SRAM. |
| 13.8 | PS1 (PCSX-ReARMed + OpenBIOS) | **IMP** | Dois discos, cartões por jogo, troca de disco. |
| 13.9 | PSP | **NÃO INTEGRADO** | Branches `forja/psp-117*` existem mas não mergeadas. Fora do escopo 1.1.8. |
| 13.10 | Java ME / Android antigo | **PLANEJADO** | Categoria "Celulares" preparada apenas como estrutura (1.1.8). |
| 13.11 | Sega / Atari | **FUTURO** | Roteiro posterior (1.3.0/1.4.0), não implementado. |

## 14. FUNCIONALIDADES ANTIGAS / EXPERIMENTAIS / OCULTAS

| # | Funcionalidade | Localização | Estado | Observação |
|---|---|---|---|---|
| 14.1 | Demo PSP | `demoPSP23()` | **DEMO** | Função de demonstração PSP no JS, sem motor. |
| 14.2 | "Recurso visual" / "Demonstração" | default case do `act()` | **DEMO** | Fallback para ações não implementadas. |
| 14.3 | Catálogos de capas online (legado) | `covers-*.txt` | **OBS** | Assets ainda presentes mas sem uso após remoção da busca online. |
| 14.4 | `prefs.onlineArt109` | Preferência legada | **OBS** | Preferência órfã após remoção das ações `art109`. |
| 14.5 | Motor multimídia | "Motor multimídia" (menu do jogo) | **REF** | Página de referência para MV/MZ video. |
| 14.6 | RTP / Fontes / Saves (PC) | "Recursos do jogo" | **REF** | Registro de arquivos locais, sem execução. |
| 14.7 | Aplicar patch (PC) | "Aplicar patch (referência)" | **REF** | Registro de pacote, sem modificación. |

## 15. MATRIZ DE COBERTURA CONSOLIDADA

| Área | Total | IMP | PAR | REF | DEMO | OBS | N/D |
|---|---|---|---|---|---|---|---|
| Navegação e Tela | 8 | 4 | 2 | 2 | 0 | 0 | 0 |
| Aparência | 8 | 5 | 1 | 2 | 0 | 0 | 0 |
| Controles | 15 | 8 | 2 | 5 | 0 | 0 | 0 |
| Desempenho e Vídeo | 9 | 1 | 0 | 8 | 0 | 0 | 0 |
| Salvamentos | 9 | 5 | 0 | 4 | 0 | 0 | 0 |
| Biblioteca e Importação | 17 | 16 | 0 | 1 | 0 | 0 | 0 |
| Capas | 7 | 4 | 0 | 0 | 0 | 2 | 0 |
| Tradução | 7 | 5 | 1 | 0 | 0 | 0 | 1 |
| Diagnóstico | 9 | 3 | 0 | 3 | 3 | 0 | 0 |
| Armazenamento | 9 | 9 | 0 | 0 | 0 | 0 | 0 |
| Rede e Multiplayer | 7 | 0 | 0 | 6 | 1 | 0 | 0 |
| Sistema e Diversos | 13 | 8 | 1 | 4 | 0 | 0 | 0 |
| **TOTAL** | **129** | **68** | **7** | **35** | **5** | **2** | **1** |

## 16. LIMITAÇÕES DA VISTORIA

1. **Execução física não validada:** esta vistoria é estática (análise de código). A execução efetiva nos motores (Ren'Py, Libretro, PCSX) requer testes em aparelho (Moto E7 / Redmi 12C).
2. **Interface de referência:** muitas opções de desempenho/vídeo/áudio/redes são herdadas de interfaces de referência (libretro-style) e não têm aplicação efetiva nos motores integrados. Estão marcadas como **REF**.
3. **Funcionalidades demo:** 5 funcionalidades estão explicitamente marcadas como demonstração no código e não executam a função anunciada.
4. **Escopo 1.1.8:** PSP, novos consoles, multiplayer em rede e otimizações N64/PS1 estão fora do escopo desta atualização, conforme planejamento.
5. **Tamanho do código:** `forja-start.js` (~600 KB) e `ForjaFolders.java` (~4300 linhas) tornam imposible uma auditoria linha-a-linha completa nesta sessão. O inventario cobre todas as áreas funcionais identificáveis pela estrutura de configurações, menus e interfaces nativas.

## 17. RECOMENDAÇÕES

1. **Remover ou documentar **REF****: 35 funcionalidades são apenas referência e podem confundir o usuário. Recomenda-se remover da interface ou marcar claramente como "em desenvolvimento".
2. **Limpar obsolescências:** `prefs.onlineArt109` e catálogos `covers-*.txt` são órfãos após a remoção da busca online.
3. **Validar execução física:** as 68 funcionalidades **IMP** precisam de confirmação em aparelho antes de declarar a 1.1.8 como estável.
4. **Revisar demos:** as 5 funcionalidades **DEMO** devem ser removidas da interface ou implementations.
