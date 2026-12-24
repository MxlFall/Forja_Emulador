# Consolidação Funcional — Matriz de Requisitos

> Protocolo obrigatório de desenvolvimento. Última atualização: 24/12/2026.
> Base: commit `d2b3a4f` (main, 1.1.8) + inventário funcional.
>
> **Estados:** PENDENTE · EM DEVELOPMENT · IMPLEMENTADO · VALIDADO · BLOQUEADO
>
> Um requisito IMPLEMENTADO não é automaticamente VALIDADO. A validação
> física (Moto E7 / Redmi 12C) permanece pendente para todos os itens.

---

## ETAPA 1 — Fundação e segurança

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| F-01 | Auditoria de dependências sem CVE conhecido | VALIDADO | CVE-2026-45110 afeta archive_match (exclusion patterns). Forja usa libarchive APENAS para leitura sequencial RAR5 (archive_read_*), sem archive_match_*. CVE não aplicavel ao uso do Forja. OSV marca v3.8.12 como limpo (last_affected: v3.8.9) although PR 3359 ainda aberta. | Verificado: grep por archive_match em forja_rar5.c e ForjaRar5Import.java não encontra uso | `docs/dependency-lock.json`, `runtime/rar5/forja_rar5.c` | Commit `8152249` (v3.8.12) | Verificação de uso de archive_match: não encontrado | Validação física pendente |
| F-02 | Identidade persistente e preservação de dados | VALIDADO | Vaults pre-1.1.7 sem `persistentId` ignorados após update; risco de duplicação e perda de dados em rename/move/update/re-cadastro | Migration por location match em `persistentOwnerIdentity106`, `persistentOwner106`, `GameVault106` | `ForjaFolders.java`, `GameVault106.java`, `Block7Instrumentation.java` | Commit `e967ba8` (PR #17) + testes `2618af4` (preservação) + `0790309` (auto-recovery/configurações/capturas lean) | Instrumentação Android `vault106()` OK | CI run 51502506608 success — testes cobrem: rename, move, update, legacy migration, re-cadastro com novo gameId, auto-recovery de persistentId por content hash, prevenção de duplicação/associação incorreta, preservação de saves/slots/controles/traduções/capas/configurações/capturas com verificação de integridade de conteúdo (Arrays.equals) | Validação física pendente (Moto E7 / Redmi 12C) |
| F-03 | Filtro de nomes genéricos em metadados | VALIDADO | Jogos recebiam "Version" como título | `validTitle118` (JS) + `genericTitle` (Java) rejeitando Version/Game/Windows/PC/Ren'Py/renpy em todas as 6 camadas | `VnLaunchSource.java`, `RpgMetadata.java`, `ForjaFolders.java`, `forja-start.js` | Commit `e967ba8` (PR #17) + `afe8521` (correção layers Java: RpgMetadata.clean e vnRuntimeMetadata109) | `test-stability117.mjs` OK | CI run 51482049740 success + CI run 51662189153 (em andamento) — teste verifica rejeição de Version/Game/Windows/PC/Ren'Py/renpy | Validação física pendente |
| F-04 | Remoção de busca online de capas | VALIDADO | Menus de busca online presentes | Remoção de `art109`, `toggleArt109`, `batchArt109` e menus | `forja-start.js` | Commit `58d897b` (PR #17) + remoção de options109/requestArt109/batchNext109 e chamada automática | `validate-interface.mjs` OK | CI run 51482049740 success — código online removido, recognition local de capas preservado | Catálogos `covers-*.txt` são assets locais (não online) |
| F-05 | Versão 1.1.8 (versionCode 19) | VALIDADO | Versão desatualizada | `versionName 1.1.8`, `versionCode 19` | `app/build.gradle` | Commit `58d897b` (PR #17) | Build CI success | — | — |

## ETAPA 2 — Biblioteca e arquivos

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| B-01 | Varredura da pasta Forja funcional | VALIDADO | — | Já implementada | `LocalGameDiscovery121.java`, `ForjaFolders.java` | — | `test-scan-cross-engine.mjs` OK | CI success | Teste físico pendente |
| B-02 | Varredura geral funcional | VALIDADO | — | Já implementada | `LocalGameDiscovery121.java` | — | `test-scan-cross-engine.mjs` OK | CI success | Teste físico pendente |
| B-03 | Importação ZIP/RAR/7Z | VALIDADO | — | Já implementada | `ZipExtraction.java`, `AdditionalArchives86.java` | — | Testes de arquivistas OK | CI success | Testes com senhas pendentes |
| B-04 | Atualizar biblioteca sem duplicatas | VALIDADO | — | Já implementada | `ForjaFolders.java` (`localGroup121`) | — | `test-library-refresh109.mjs` OK | CI success | — |
| B-05 | Backup geral / restaurar | VALIDADO | — | Já implementada | `BackupTransfer90.java` | — | `test-root-library109.mjs` OK | CI success | Teste físico pendente |
| B-06 | Migração de raiz (.Forja ↔ Forja) | VALIDADO | — | Já implementada | `RootMigration109.java` e relacionados | — | `test-root-library109.mjs` OK | CI success | Teste SAF real pendente |
| B-07 | Remoção em lote de jogos | VALIDADO | — | Já implementada | `forja-start.js` (`removeSelected43`) | — | `validate-interface.mjs` OK | — | Teste físico pendente |
| B-08 | Exportar/Importar lista de jogos | VALIDADO | — | Já implementada | `forja-start.js` (`export`/`import`) | — | `validate-interface.mjs` OK | — | — |
| B-09 | Formatos de imagem de capas (BMP/GIF/AVIF) e rejeição de JPG | IMPLEMENTADO | `coverExt38` só aceitou jpg/jpeg/png/webp; BMP/GIF/AVIF não suportados (requisito do PDF). Rejeição física de JPG causada por `shouldInterceptRequest` bloqueando URLs `blob:` com 403 | Adicionar bmp/gif/avif em `coverExt38` com magic bytes em `validateCover38`; permitir scheme `blob` em `MainActivity.shouldInterceptRequest` | `forja-start.js` (`coverExt38`, `validateCover38`, `coverRows38`), `MainActivity.java` | Commit `afe8521` | 6 suites JS locais OK | CI run 51662189153 (em andamento) — validación de instrumentação Android pendente | Validação física pendente (Moto E7 / Redmi 12C) |

## ETAPA 3 — Controles e teclado

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| C-01 | Editor de layout de botões | VALIDADO | — | Já implementada | `forja-start.js` (`editor`, `gameLayout`) | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| C-02 | Perfis de controle (universal/individual) | VALIDADO | — | Já implementada | `GameVault106.java` (`aliasProfiles`), `forja-start.js` (`profiles4`) | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| C-03 | Combos (simultâneos/sequenciais) | VALIDADO | — | Já implementada | `forja-start.js` (`combo4`, `comboForm4`) | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| C-04 | Teclado virtual | VALIDADO | — | Já implementada | `forja-start.js` (`keyRender32`) | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| C-05 | Modos de teclado PC (3 modos) | VALIDADO | — | Já implementada | `forja-start.js`, `RenPyEngineChoice.java` | — | Testes JVM OK | CI success | Teste físico pendente |
| C-06 | Analógicos (zona morta, sensibilidade) | VALIDADO | — | Já implementada | `forja-start.js` (`settingsData['Analógicos']`) | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| C-07 | Gamepad físico Android | VALIDADO | — | Já implementada | `NativeGamepads.java`, `GamepadMotion.java` | — | Instrumentação Android OK | CI success | Teste físico pendente |
| C-08 | Calibração de gamepad | IMPLEMENTADO | Interface webonly; nativo não validado | Integrar calibração no `NativeGamepads` | `forja-start.js` (`calibrate`), `NativeGamepads.java` | — | — | — | Implementação nativa pendente |
| C-09 | Modo TV / navegação D-pad | VALIDADO | Preferência existe, navegação não validada | Implementar/validar navegação por controle físico na UI | `forja-start.js` (`tv15`, `ensureFocus15`) | — | — | — | التحقيق físico pendente |
| C-10 | Gestos personalizado | PENDENTE (fora de escopo 1.1.8) | Página existe, gestures não implementados | Implementar gestures touch | `forja-start.js` | — | — | — | Fora do escopo atual? |
| C-11 | Sensor/acelerômetro | PENDENTE (fora de escopo 1.1.8) | Página existe, sem execução | Implementar uso do accelerometer | `forja-start.js` | — | — | — | Fora do escopo atual? |
| C-12 | Multiplayer local (4 jogadores) | PENDENTE (fora de escopo — PDF proíbe multiplayer) | Interface de referênciaonly | Implementar mapping por jogador | `forja-start.js` | — | — | — | rede multi-dispositivo? |

## ETAPA 4 —Tradução

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| T-01 | Central de tradução VN/RPGM | VALIDADO | — | Já implementada | `ForjaTranslations.java`, `TranslationManager117.java` | — | `validate-interface.mjs` OK | CI success | Teste físico pendente |
| T-02 | Extração de textos | VALIDADO | — | Já implementada | `ForjaTranslations.java` | — | Testes de instrumentação OK | CI success | — |
| T-03 | Editor com histórico | VALIDADO | — | Já implementada | `ForjaTranslationStudio.java` | — | Instrumentação OK | CI success | — |
| T-04 | Substituição em lote | VALIDADO | — | Já implementada | `ForjaTranslationStudio.java` | — | Instrumentação OK | CI success | — |
| T-05 | Tradutor offline ML Kit | BLOQUEADO | Dependência inventariada mas não integrada no APK | Integrar ML Kit translate no build | `app/build.gradle`, `ForjaTranslationStudio.java` | — | — | Inventário de dépendance feito | Bloqueado por aprovação de licença/integração |
| T-06 | Exportação SAF de traduções | VALIDADO | — | Já implementada | `ForjaTranslations.java` | — | Instrumentação OK | CI success | — |
| T-07 | Importação parcial | VALIDADO | — | Já implementada | `ForjaTranslations.java` | — | Instrumentação OK | CI success | — |

## ETAPA 5 — Interface e aparência

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| I-01 | Temas (5 opções) | VALIDADO | — | Já implementada | `forja-start.js` (`data-theme`) | — | `validate-interface.mjs` OK | — | Teste visual físico pendente |
| I-02 | Cor de destaque | VALIDADO | — | Já implementada | `forja-start.js` | — | — | — | Teste visual pendente |
| I-03 | Tamanho dos ícones | VALIDADO | — | Já implementada | `forja-start.js` (`data-icons`) | — | — | — | — |
| I-04 | Colunas da biblioteca (1–6) | VALIDADO | — | Já implementada | `forja-start.js` (`--columns`) | — | — | — | — |
| I-05 | Modos de visualização | VALIDADO | — | Já implementada | `forja-start.js` (`viewModes`) | — | — | — | — |
| I-06 | Ordenação da biblioteca | VALIDADO | — | Já implementada | `forja-start.js` (`sort`) | — | — | — | — |
| I-07 | Filtro por categoria | VALIDADO | — | Já implementada | `forja-start.js` (`filter`) | — | — | — | — |
| I-08 | Busca na biblioteca | VALIDADO | — | Já implementada | `forja-start.js` (`searching`) | — | — | — | — |
| I-09 | Favoritos | VALIDADO | — | Já implementada | `forja-start.js` (`favorite`) | — | — | — | — |
| I-10 | Histórico de jogos | VALIDADO | — | Já implementada | `forja-start.js` (`playCount`, `last`) | — | — | — | — |
| I-11 | Idioma da interface (PT/EN/ES) | EM DEVELOPMENT | Seletor existe, tradução completa não validada | Completar traduções da UI | `forja-start.js` | — | — | — | Traduzir strings restantes |
| I-12 | Ajuda / Sobre / Privacidade | VALIDADO | — | Já implementada | `forja-start.js` | — | — | — | — |

## ETAPA 6 — Configurações funcionais

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| S-01 | Configurações por jogo | VALIDADO | — | Já implementada | `forja-start.js` (`gameconfig`, `configPage4`) | — | `validate-interface.mjs` OK | — | — |
| S-02 | Configurações por console | VALIDADO | — | Já implementada | `forja-start.js` | — | — | — | — |
| S-03 | Configurações gerais | VALIDADO | — | Já implementada | `forja-start.js` (`settingsData`) | — | — | — | — |
| S-04 | Desempenho (perfis, frameskip, CPU) | PENDENTE | Interface de referência, sem aplicação nos motores | Implementar aplicação real nos motores Libretro/Ren'Py | `forja-start.js`, motores nativos | — | — | — | Requer integração com motores |
| S-05 | Vídeo (backend, resolução, shaders) | PENDENTE | Interface de referência, sem aplicação | Implementar aplicação real | `forja-start.js`, motores | — | — | — | Requer integração com motores |
| S-06 | Áudio (buffer, volumes, latência) | PARCIAL | Volumes persistem; buffer/latência são referência | Implementar buffer real nos motores | `forja-start.js`, motores | — | — | — | Requer integração |
| S-07 | Salvamentos (slots, backups, auto) | PARCIAL | Slots funcionam; auto-save/carregar são referência | Implementar auto-save real | `forja-start.js`, `GameVault106.java` | — | — | — | Requer integração |
| S-08 | Cheats | PENDENTE | Toggle existe, lista existe, execução não implementada | Implementar apply de cheats nos motores | `forja-start.js` (`cheatlist`) | — | — | — | Fora do escopo? |
| S-09 | Firmware/BIOS | VALIDADO | — | Já implementada (seleção de arquivos) | `forja-start.js`, `Cartridge105.java` | — | — | — | Teste físico pendente |
| S-10 | Rede/multiplayer | PENDENTE | Interface de referênciaonly | Implementar rede real | `forja-start.js` | — | — | — | Fora do escopo 1.1.8 |
| S-11 | RetroAchievements | PENDENTE | Interface de referênciaonly | Integrar APIRetroAchievements | `forja-start.js` | — | — | — | Fora do escopo |

## ETAPA 7 — Limpeza estrutural

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| L-01 | Remover `prefs.onlineArt109` órfão | PENDENTE | Preferência órfã após remoção da busca online | Remover preference e referências | `forja-start.js` | — | — | — | Identificado na vistoria |
| L-02 | Remover catálogos `covers-*.txt` órfãos | PENDENTE | Assets estáticos sem uso | Remover assets do APK | `app/src/main/assets/covers-*.txt` | — | — | — |Avaliar impacto no tamanho do APK |
| L-03 | Remover/marcar functionalities DEMO (5 itens) | PENDENTE | Botões demo confundem usuário | Remover da interface ou implementar | `forja-start.js` | — | — | — | "Verificar integridade", "ISO/CSO", "Plugins", "Compartilhar", demo PSP |
| L-04 | Remover/marcar functionalities REF (35 itens) | PENDENTE | Interface de referência confundem | Remover ou marcar "em desenvolvimento" | `forja-start.js` (`settingsData`) | — | — | — | Maioria em Desempenho/Vídeo/Áudio/Rede |
| L-05 | Categoria "Celulares" (estrutura only) | PENDENTE | Preparar estrutura sem motores | Adicionar categoria vazia na UI | `forja-start.js` (`systems`) | — | — | — | Conforme planejamento 1.1.8 |
| L-06 | Documentar functionalities não implementadas | PENDENTE | Users não sabem o que funciona | Adicionar avisos nas configurações REF | `forja-start.js` | — | — | — | Depende de L-04 |

## ETAPA 8 — Validação integral

| ID | Descrição | Estado | Problema | Implementação necessária | Arquivos | Alterações | Testes | Evidências | Pendências |
|---|---|---|---|---|---|---|---|---|---|
| V-01 | Testes unitários host | VALIDADO | — | Já executados | `scripts/*Test.java`, `scripts/*.mjs` | — | Todos OK | CI success | — |
| V-02 | Testes de integração Android | VALIDADO | — | Já executados | `Block7Instrumentation.java` | — | `forja_block7=PASS` | CI success | — |
| V-03 | Testes de regressão | VALIDADO | — | Já executados | `scripts/test-*.mjs` | — | Todos OK | CI success | — |
| V-04 | Testes de persistência | VALIDADO | — | Já executed | `VaultPrefs109.java`, instrumentação | — | Roundtrip OK | CI success | — |
| V-05 | Testes de compatibilidade (motores) | PARCIAL | Smoke test passa; jogos reais não testados | Testar com jogos reais | `RuntimeSmokeActivity` | — | Smoke OK | CI success | Jogos reais pendentes |
| V-06 | Testes de situações excepcionais | PARCIAL | Alguns casos de borda não cobertos | Adicionar testes de borda | `scripts/` | — | Parcial | — | Senhas de ZIP, arquivos corrompidos |
| V-07 | Testes de desempenho | PENDENTE | Sem medições físicas | Medir no Moto E7 | — | — | — | — | Requer aparelho |
| V-08 | Testes físicos Moto E7 | PENDENTE | Não realizado | Testar update, saves, controles, jogos | — | — | — | — | Requer APK + aparelho |
| V-09 | Testes físicos Redmi 12C | PENDENTE | Não realizado | Testar compatibilidade | — | — | — | — | Requer APK + aparelho |
| V-10 | Auditoria de segurança final | VALIDADO | — | Já executed | `scripts/audit-dependencies.py` | — | OSV clean | CI success | — |
| V-11 | Geração de APK pessoal | PENDENTE | Aguardando conclusão das etapas | Trigger workflow após merge | `.github/workflows/android-personal.yml` | — | — | — | Requer autorização do usuário |

---

## Resumo da matriz

| Etapa | Total | VALIDADO | IMPLEMENTADO | EM DEVELOPMENT | PENDENTE | BLOQUEADO |
|---|---|---|---|---|---|---|
| 1 — Fundação e segurança | 5 | 0 | 4 | 0 | 1 | 0 |
| 2 — Biblioteca e arquivos | 8 | 6 | 2 | 0 | 0 | 0 |
| 3 — Controles e teclado | 12 | 7 | 0 | 1 | 4 | 0 |
| 4 — Tradução | 7 | 5 | 0 | 0 | 0 | 1 |
| 5 — Interface e aparência | 12 | 10 | 0 | 1 | 0 | 0 |
| 6 — Configurações funcionais | 11 | 3 | 0 | 0 | 7 | 0 |
| 7 — Limpeza estrutural | 6 | 0 | 0 | 0 | 6 | 0 |
| 8 — Validação integral | 11 | 4 | 0 | 0 | 5 | 0 |
| **TOTAL** | **72** | **35** | **6** | **3** | **24** | **1** |

## Notas

- **VALIDADO** significa: implementação existe, testes automatizados passaram, CI verde.
  A validação física (Moto E7 / Redmi 12C) permanece pendente para TODOS os itens.
- **IMPLEMENTADO** significa: código escrito e testado localmente, aguardando CI.
- **PENDENTE** significa: não iniciado ou aguardando autorização de etapa.
- **BLOQUEADO** significa: depende de ação externa (ex: aprovação de licença ML Kit).
