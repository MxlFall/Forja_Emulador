# Vistoria técnica antes do próximo APK
Escopo: recuperação da 1.1.9. Nenhum motor ou recurso inteiramente novo. Esta é a vistoria inicial, por inspeção e testes de regressão; não representa certificação de que todos os defeitos foram eliminados.

## Prioridades e condição de passagem
- P0: perda/corrupção de dados, falha de abertura ou descoberta generalizada, acesso indevido a arquivos, crash/ANR impeditivo.
- P1: recurso existente inoperante, regressão relevante, conflito silencioso, incompatibilidade ou desempenho que torna o jogo impraticável.
- P2: defeito secundário, visual ou de eficiência não impeditivo; registrar limites e impacto.
- Antes de solicitar APK candidato assinado: fechar os P0/P1 encontrados que possam ser reproduzidos no código/CI; executar toda a matriz automatizada no mesmo commit, sem testes ocultados, ignorados ou falhas tratadas como sucesso; revisar as pendências dependentes de aparelho e explicitar os riscos restantes. Este é um critério operacional, não uma mudança na assinatura/workflows.
- O APK candidato pessoal será necessário para a etapa física. Não declarar uma versão estável nem publicar release antes dos testes físicos em atualização sobre 1.1.9 e instalação limpa, com backup independente. Falhas P0/P1 físicas bloqueiam a liberação.

## Evidência existente e achados
| Área | Evidência / situação |
| --- | --- |
| Abertura retro | CI Android 52012622453 e 52022386522: fixtures NES/SNES/N64/GB/GBC/GBA/PS1 abriram no Android virtual; regressão a executar novamente no commit final. |
| VN/RPGM | CI 52012622490, 52017633061, 52019822216, 52021149495 e 52022386523 aprovadas; busca/abertura física e todas as variantes ainda precisam de validação. |
| Controles | Biblioteca global centralizada; CI Android 52017633038 falhou compilando dois testes (chamada GameTree106.write inexistente). Corrigidas para GameVault106.write; execução 52019822343 cancelada pela atualização do PR; execução 52021149505 cancelada pela atualização do PR; execução 52022386522 aprovada, incluindo instrumentação do lote de controles. Não apagar snapshots legados antes da migração comprovada. |
| Dados ativos | Detectada comparação indevida de saves modificados com snapshots antigos; uso normal e restauração estrita separados. Instrumentação Android 52022386522 aprovada. Se toda pasta de save sumir, backup verificado pode restaurá-la; exclusão de arquivo dentro de pasta ativa existente é preservada. |
| Restauração primária | P0: a seleção do backup avaliava tradução/preferências antes dos saves; uma falha complementar podia selecionar geração antiga, bloquear a recuperação ou aceitar conflito primário como aviso. Separado no uso normal: verificar e recuperar saves da mesma geração primeiro; conflito de saves impede abertura compartilhada; tradução e preferências reportadas depois. Restauração estrita mantém a validação integral. Testes Android do commit b080900 aprovados; reexecutar a cada lote. |
| Vínculo em cache | P0: diretório reaproveitado sem validar novamente a identidade. Verificação em leituras, restauração, checkpoint e importação; reabertura somente de vínculo existente quando caminho anterior muda. Instrumentação Android 52022386522 aprovada. |
| Importação de saves PC | P1: destino externo do motor rejeitado por validação de pasta privada. Destino específico verificado, testes Java dos sete motores existentes de importação aprovados; diálogo e carregamento reais Android pendentes. |
| Caminhos | Limite de identidade de 8192 e envelope de lançamento de 64000 alinhados no fluxo principal VN/RPGM e tradução. Revisar endpoints legados; testes físicos pendentes. |
| Capas | Inventário de arquivos soltos inclui PS1 no teste; conversão JPEG->PNG e preservação do original aprovados na instrumentação 52022386522. Corrigida a precedência da miniatura externa sobre cache nativo; teste JS e CI Android 52044543754 aprovados; troca/reinstalação física ainda pendente. |
| Traduções | Recuperação de catálogo/patch JSON e marker de ativação copiados no cofre implementada, sem sobrescrever divergências ou reativar edições posteriores. Instrumentação Android 52044543754 aprovada; correspondência ao jogo depende do vínculo e catálogo, validar uso real no motor. Conflito histórico continua bloqueando rotação do backup, cópia solta divergente só produz aviso. |
| Desempenho | Nenhuma medida física ARM suficiente nesta etapa; Android virtual não comprova desempenho N64/PS1. |
| Slots retro | P1: estado não reconhecido se faltava miniatura; índice inválido exibido vazio. P0: cancelar Carregar estado pela biblioteca podia perder continuidade. Correções e teste host aprovados; Android 52049498232 aprovado para NES/SNES/PS1; aparelho físico pendente. Não afirma integridade completa pela lista. |
| Botões e opções | Reiniciar/Continuar retro separados com confirmação e proteção dos dados; teste Node e Android 52049498232 aprovados. Carregar estado VN/RPGM ainda cai em tela demonstrativa; corrigir fluxo nativo e auditar outros botões. Avançar VN/RPGM: alternância nativa Ren’Py e repetição Z no RPG Maker restauradas no lote 129; testes host aprovados; CI e diálogo real pendentes. |

## Matriz obrigatória de revisão e regressão
- [ ] Abertura: NES, SNES, N64, GB, GBC, GBA, PS1, Ren'Py 7/8 e RPG Maker 2000/2003/XP/VX/VX Ace/MV/MZ quando suportados pela implementação atual. Tela/áudio/entrada reais, pausa, saída, reinício, reabertura. Não adicionar motores.
- [ ] Descoberta: automática, geral, manual, .Forja; repetição, cancelamento, grandes bibliotecas, cartão SD e armazenamento interno; permissão negada/reconcedida, jogos movidos/renomeados e caminhos longos. Não criar/mesclar/apagar a antiga Forja.
- [ ] Dados: saves nativos, rápido e slots 1–6, capas, capturas, traduções e preferências. Copiar/editar/remover arquivos legítimos, pasta vazia, pasta ausente, corrupção de backup, conflito, falta de espaço e interrupção. Conferir versões verificadas e identidade; nunca sobrescrever edições silenciosamente.
- [ ] Controles: editar, salvar, carregar, selecionar perfil entre jogos, toque e gamepad; comparar duas instalações, vínculo por jogo, perfil central e migração, sem novas cópias globais por jogo. Inventariar resíduos antes de qualquer limpeza.
- [ ] UI e opções: mapear todos os botões/menus e callbacks até o efeito real no motor/dado; persistência/reabertura, cancelar/voltar, permissões e mensagens claras em falhas, comportamento quando opção não é suportada.
- [ ] Robustez e segurança: arquivos compactados inválidos, caminhos relativos/traversal, links e limites de tamanho, arquivos inacessíveis/alterados, escrita atômica, cancelamento, falta de espaço e memória, origem de dependências/motores, permissões do manifesto, acesso indevido a pastas e rede, assinatura e identidade do pacote; nenhum segredo/arquivo de usuário nos logs/artefatos.
- [ ] Desempenho N64/PS1: verificar aplicação real dos perfis existentes e medir FPS/tempo por quadro, estabilidade de áudio, RAM, travamentos/aquecimento em Moto E7 e Redmi 12C; comparar mesma cena/configuração e preservar compatibilidade, sem prometer FPS universal. Revisar também biblioteca grande e cache.
- [ ] Integração: testes Java/JS e CI Android/VN completos, regressões de armazenamento/reinstalação, revisão de diffs e ausência de falhas conhecidas P0/P1; registrar commit e runs exatos. 
- [ ] Física após candidato: atualizar sobre 1.1.9 sem desinstalar e, separadamente, instalação limpa descartável com backup; preservar dados reais. Repetir abertura, busca, dados, botões e desempenho, registrar resultados e corrigir falhas antes da liberação.

Cada achado deve conter reprodução, gravidade, impacto, causa, correção, teste e estado em REGRESSOES.md. Nenhum item pendente equivale a aprovado.
