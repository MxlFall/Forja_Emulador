# Forja 1.1.10 — validação das correções de armazenamento
Registro de aceitação automatizada, 27/12/2026.
Fonte das correções: 8a87ea0dd1774d18303bc7f71cb92c95a3671978.
Candidato geral validado: 7fc408f6d0ccddaa50cc8274ea533560ce38d406.

## O que mudou
- Descoberta e persistência passam a escolher o mesmo destino gerenciado
  .Forja (raiz de volume ou Documents). A seleção fica associada ao volume.
  Se houver várias bibliotecas válidas, a escolha é explícita. Se o destino
  escolhido ficar indisponível, não criar outro automaticamente.
- Criação de Documents/.Forja apenas quando nenhuma biblioteca existente for
  encontrada. A pasta visível Forja antiga não é migrada, apagada nem mesclada.
- Antes de iniciar um motor, a restauração é feita sem sobrescrever uma geração
  existente; o cofre valida sua identidade e testa a gravação com arquivo
  temporário exclusivo, sincronizado e retirado. O lançamento recebe seu
  destino exato, evitando recorrer silenciosamente à memória privada.
- Capturas usam a raiz escolhida; a interface informa o caminho real do cofre.
  Dados privados só são aceitos em escolha explícita do jogador com aviso
  de que podem desaparecer ao desinstalar.
- VN (Ren'Py 7/8), RPG Maker e retro (NES, SNES, N64, GB, GBC, GBA e PS1)
  recebem a mesma política. A instrumentação de cofre verifica os nove grupos,
  arquivos representativos de saves e slots, capturas PNG, identidade,
  alterações externas e exclusões preservadas. Slots sintéticos não são
  prova isolada de desserialização por todos os motores.

## Evidências
- CI Android 52198858369: job validate concluído SUCCESS. Preparação,
  interface, RPGM, runtimes VN, bibliotecas nativas, APK debug interno,
  auditoria, instrumentação bloco 7 (inclui histórico de atualização
  1.1.2/1.1.9, smoke motores e reinstalação) e APK ARM aprovados.
- CI Ren'Py 52198858227: job prepare concluído SUCCESS, preparação e
  conferência real dos runtimes 7 e 8. Retention ignorado conforme workflow.
- Validação host registrada em REGRESSOES.md lote 139. Nenhum APK pessoal
  assinado gerado. Resultados observados por status das etapas; log completo
  do job Android retornou Transport closed na consulta posterior.
- Status desta etapa: VALIDADO AUTOMATICAMENTE para o candidato acima;
  não VALIDADO FISICAMENTE. A integração final precisa reexecutar os testes
  sobre o commit consolidado. A atualização instalada no aparelho ainda não
  foi disponibilizada/testada. PSP é acréscimo separado, não parte deste PASS.

## Extensão de armazenamento PSP — lote 144
- GameVault106 registra um escopo `psp` independente em
  `<dados do jogo>/Saves/PSP`; depois da restauração e prova de escrita,
  cria MemoryStick/PSP/SAVEDATA e Slots. Não usa SRAM/Retro do PS1,
  nem restaura automaticamente experiências PSP obsoletas.
- A lista autorizada do vault permite apenas saves dentro de SAVEDATA
  e o conjunto definido de arquivos de slot. Configuração/arquivos de
  sistema, texturas, temporários e caminhos inválidos ficam fora.
- A instrumentação Android inclui fixture com save normal e envelope
  de slot, backup, exclusão de todo o escopo descartável e restauração;
  exclusão do save vivo sem ressurreição, preservação do slot, ausência
  de config de sistema no backup e segundo jogo isolado.
- Host: PspStorage140Test e PspSlot142Test aprovados pela JVM; parse Java
  do vault e instrumentação aprovados. A prova Android do cofre PSP
  requer CI real; Jogar PSP continua indisponível até validação do núcleo.

## Atualização da biblioteca — lote 145
- Após a descoberta de jogos, a conferência identifica capas, arquivos
  candidatos à importação, saves ativos e slots/continuidade nas pastas
  reais dos motores. Não lê o conteúdo dos saves nem substitui arquivos.
  Slots Retro/PSP só são contados quando seu índice referencia um estado
  existente; as miniaturas não contam como slots. Sem seguir symlinks,
  com limites de profundidade, quantidade e cancelamento.
- JVM: inventário dos 10 grupos, incluindo estrutura PSP, criação e
  exclusão, índices inválidos e não alteração dos dados; importação PC
  aprovada. Node: atualização, capas, identidade, descoberta nos nove
  grupos e estabilidade aprovadas.
- Prova do núcleo PSP 52203224689 SUCCESS: Android virtual x86_64,
  guest executado, vídeo vermelho/verde com Cross, callbacks de áudio,
  gravação e preservação após fechar/reabrir em software e OpenGL ES.
  Ainda não equivale ao PSP jogável dentro do APK nem atesta jogos
  comerciais, slots do núcleo ou desempenho ARM físico.
