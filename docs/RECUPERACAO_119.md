# Forja — recuperação e consolidação da 1.1.9
Atualização de escopo autorizada em 26/12/2026. Complementa o plano mestre histórico: **somente correção, estabilidade e desempenho dos recursos existentes**. Não adicionar motores, consoles ou funcionalidades inéditas. A única raiz gerenciada será .Forja; preservar a antiga Forja sem criar, mover, mesclar ou excluir automaticamente.

## Matriz de execução
| Etapa | Critérios de aceite | Estado |
| --- | --- | --- |
| 1. Abertura e descoberta | Busca Forja, geral e manual; subpastas, segunda leitura, identidade, atualização da instalação e lançamento de todos os motores | CI anterior aprovada em 52012622453 e 52012622490; físico pendente |
| 2. Dados externos | Saves, slots (rápido + 1–6), capas, tradução VN/RPGM, configurações e capturas reconhecidos após copiar, editar, remover, reinstalar, mover ou atualizar jogo; conflito explícito e preservação | Uso normal de saves e vínculos aprovado no Android virtual; correção de capas e tradução copiada aprovada na CI 52044543754/52044543771; slots retro (miniatura, índice e continuidade) corrigidos, teste host e Android 52049498232 aprovados; VN/RPGM e físico em revisão |
| 3. Controles | Biblioteca única em .Forja/- Dados/Controles, links por jogo/console, preservação dos controles individuais, migração de legados, sem novas cópias globais por jogo; testar conflitos e duas instalações | Implementação inicial e CI Android 52022386522 aprovadas; aparelho pendente; limpeza legada não autorizada sem migração comprovada |
| 4. UI e opções | Cada botão rastreado da interface até efeito no motor ou dado; cancelar, voltar, persistir, alternar e reabrir; recursos sem suporte não devem fingir funcionar | Reiniciar/Continuar retro corrigidos, teste Node e Android 52049498232 aprovados; Carregar estado/Reiniciar VN/RPGM encaminhados aos painéis/confirmação nativos no bloco 130; Avançar corrigido e proteção préflight de duplo evento restaurada; testes host aprovados, CI e aparelho pendentes. Demais opções em revisão |
| 5. Motores existentes | NES, SNES, N64, GB, GBC, GBA, PS1; Ren'Py 7/8; RPGM 2000/2003/XP/VX/VX Ace/MV/MZ: entrada, vídeo, áudio, saves, slots, pausa, reset e saída | Smoke anterior parcial; auditoria por função pendente |
| 6. Desempenho N64/PS1 | Perfis existentes aplicados de verdade, comparar configurações e medir FPS, tempos de quadro, underruns, RAM e estabilidade; Moto E7 e Redmi 12C; preservar compatibilidade | Pendente; CI x86 não prova desempenho ARM |
| 7. Limpeza e biblioteca grande | Identificar resíduos antes de remover; medir busca, scroll, miniaturas e cache com >1000 jogos; preservar dados e identidade visual | Pendente |
| 8. Validação integrada | Vistoria P0/P1 e CI completa antes do APK candidato; testes físicos em atualização sobre 1.1.9 e instalação limpa antes da liberação, revisão de segurança/assinatura; candidato pessoal único, sem publicar release automaticamente | Vistoria inicial registrada em [VISTORIA_PRE_APK.md](VISTORIA_PRE_APK.md); pendente |

Registrar cada defeito em REGRESSOES.md com reprodução, causa, alteração, teste e limitação. Não inferir funcionamento de um botão só por um callback executado, não mascarar falhas e não substituir provas físicas por testes virtuais.

## Controles: política de armazenamento
- Fonte de trabalho: biblioteca privada atual, existente e compartilhada entre motores. Cópia portátil central única: .Forja/- Dados/Controles/biblioteca.json. Validar formato, hash, tamanho e vínculos antes de restaurar; gravação atômica sob o lock da biblioteca.
- O índice do jogo e seu único espelho legível existente Controles/forja-controles.json continuam guardando preferências estritamente individuais (não são cópias de perfis globais). Um conflito global não invalida um save do jogo; reportar pendência separada.
- Manter snapshots legados e espelhos antigos nesta fase. Quando a instalação atual ainda tiver perfis, migrar a partir dela. Se faltar biblioteca central e privada, só recuperar automaticamente uma versão legada verificada quando os registros legados atuais consultados concordarem. Cópias legadas diferentes nunca devem ser apagadas ou mescladas arbitrariamente.
- Na validação física: editar perfil em um jogo, abrir outro, voltar, limpar apenas dados de instalação descartável após backup confirmado, copiar o arquivo central entre duas instalações, testar conflito de edições, inspecionar a pasta por jogo. Reavaliar limpeza dos duplicados antigos só após validação.

## Execução agrupada (decisão do proprietário)
- Bloco 1: abertura/busca/raiz e vínculos; regressão de sessões. Bloco 2: ações e opções dos motores existentes, slots/continuidade e perfis, com verificação de efeito real. Bloco 3: dados externos e biblioteca grande, backups e migração não destrutiva. Bloco 4: desempenho N64/PS1 e estabilidade, validação integrada P0/P1.
- Cada bloco acumula os casos conhecidos, faz testes locais em conjunto, atualiza a matriz e só então dispara CI completa; se falhar, diagnosticar todos os checks disponíveis antes de um retrabalho. Não declarar etapa inteira aprovada com teste parcial. Sem novas funções/motores, sem merge/release/APK público nesta fase.
