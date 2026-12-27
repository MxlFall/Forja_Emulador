# Envio agrupado 1 — controles e motores (132/133)

Escopo: correções da 1.1.9, sem motores novos, sem mudança de formato de perfil ou de saves, sem APK público. Base verde: 98560228, CI Android 52057689929 e VN 52057689923. A matriz abaixo distingue evidência de código/host, execução automatizada em Android virtual e verificação física ainda necessária; não equivale a certificação geral de todos os jogos.

| Motor | Caminho da entrada / sessão / opções | Evidência e pendência |
| --- | --- | --- |
| NES | `RetroInputMap133` → overlay → `RetroSession` / Libretro; menu de pausa, slots, velocidade/áudio e reinício | Contrato real do perfil testado, fixtures Android de entradas, slides, áudio, slots, perfil, pausa, retomada; multitoque/cancelamento atualizado, CI e físico pendentes. FDS: BIOS legal do usuário, botões próprios; desconexão limpa comandos por dispositivo; não simular suporte sem BIOS. |
| SNES | Mesmo overlay com X/Y/L/R e máscara específica; sessão/slots nativos | Contrato host e regressões de fixture anteriores; novo ensaio multitoque, CI e físico pendentes. |
| GB/GBC | Comandos digitais de oito botões e saves nativos | Contrato host, toque e SRAM/slots em fixtures anteriores; revisar todos os menus e testar jogos reais no aparelho. |
| GBA | Comandos A/B/Start/Select, direcional, L/R (sem X/Y); sessão/SRAM | Contrato host e fixture anterior; CI e aparelho. |
| N64 | Botões A/B/Z, C, L/R, analógico opcional e D-pad, perfil e núcleo | Contrato host, fixture anterior para máscaras e analógico, liberação por origem corrigida; desempenho ARM e múltiplos controles físicos ainda não medidos. |
| PS1 | Portas 1/2, máscaras e eixos, analógico/digital, memory card, discos | Contrato host, roteamento desconexão/terceiro controle e range/deadzone testados; teste de callback com porta sintética adicionado. Fixture Android anterior confirma jogo/slots/discos/continuidade. Não promete compatibilidade de todo DualShock; porta 2 continua com mapeamento padrão. |
| Ren'Py 7/8 | Overlay compartilhado, comandos via bridge, skip nativo, slots e checkpoint; menu Desempenho (não velocidade genérica) | Testes periódicos host e preparação VN anteriores aprovados; origem física da tecla cancelada tratada no adaptador compartilhado; fluxo real de controles, áudio, perfil e sessão permanece em validação física. |
| RPG Maker XP/VX/VX Ace | RGSS pelo adaptador clássico, overlay/teclado, repetição Z, recuperação separada de cópias, áudio e captura | Host de detecção/avançar e CI anterior de RGSS; projeto não usa carregamento arbitrário em jogo. Confirmar painel e checkpoint por geração e jogos reais. |
| RPG Maker MV/MZ | WebView isolada, overlay/teclado, slots por bridge nativo, áudio e checkpoint | Host de continuidade, áudio e roteamento aprovado; cancelamento compartilhado de gamepad, CI atual e físico pendentes. Plugins e jogos reais não são universalmente garantidos. |
| RPG Maker 2000/2003 | Reconhece arquivos RPG_RT; `RpgLaunchSource113.kind` recusa execução com mensagem explicativa | Teste de detecção/recusa aprovado. Não existe motor de execução nesta versão; não criar um neste ciclo. |

## Revisão de ações
- Grade compartilhada: Continuar, salvar/carregar, mostrar/ocultar controles, captura, velocidade nos consoles ou Desempenho em PC, configurações, som, reiniciar e sair encaminhados aos adaptadores reais existentes. Em VN/RPGM tradução e teclado usam seus fluxos próprios. Células sem callback ficam vazias, preservando a posição dos demais itens; sem anunciar ação indisponível.
- Controles: preservar a biblioteca central, herança e perfis individuais; somente as operações de entrada/liberação e a tabela de máscaras foram alteradas. Nenhuma limpeza/migração adicional de perfis.
- Ações já encaminhadas ao motor não são provadas por callback isolado. O lote acrescenta teste host da tabela realmente usada e ensaios em instrumentação de toque/porta/cancelamento; não substitui teste físico de cada opção. Concluir auditoria em aparelho durante o candidato, com backup e dados descartáveis.

## Validação
Testes locais: contrato Java 17 dos sete consoles, roteador PS1 e normalização, sequências de Avançar, gamepad motion, detecção/recusa de RPG Maker, ciclos Ren'Py 7/8, Node (sessões, restart, áudio, continuidade, busca, dados e perfis), parse Java dos adaptadores/retro/instrumentação, âncoras Python e diff. Preflight integrado local incompleto por snapshot sem ForjaControlLayout.java e demais dependências originais; CI no mesmo commit é necessária. As etapas de armazenamento/biblioteca grande e desempenho em ARM continuam separadas no próximo envio. Nenhum merge/release.
