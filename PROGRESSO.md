# Forja — Progresso e continuidade

Atualização: 13/12/2026.

## Referências oficiais
- Novo Android: MxlFall/Forja_Emulador (público, branch main).
- Antigo Android: MxlFall/Forja (fonte futura dos motores; não modificar sem autorização).
- Hatchable v50: https://forja-emulador.hatchable.site/?v=50 — referência visual definitiva, projeto proj_gVcoCF1h81MA.

## Regras permanentes
Nome Forja, pacote com.mxlfall.forjaemulador, Android 10/API 29 mínimo inicialmente. Aplicativo independente do antigo. Usar HTML/CSS/JS originais do Hatchable, sem redesenhar ou simplificar. Preservar os cinco temas, 43 plataformas e 494 desenhos dos controles; priorizar Moto E7. Suporte planejado para celular/tablet/TV, toque, teclado, mouse e até quatro controles físicos, perfis e combos. Todos os APKs distribuídos com a mesma chave permanente e versionCode crescente; nunca expor chave ou senhas. GitHub Actions, manter cinco versões recentes quando necessário limpar artefatos. Capas de fabricantes e consoles adiadas. Nenhum motor nesta fase. Após aprovação da base, congelar interface e organização: mudanças visuais ou novas funções gerais apenas mediante autorização do usuário; foco nos motores, tradução, compatibilidade, desempenho e correções.

## Etapa atual — base Android, sem motores
- [x] Repositório criado e acesso de leitura/escrita confirmado.
- [x] Importação da base HTML/CSS/JS e estilos originais do Hatchable v50; bundle único e catálogo/494 desenhos copiados.
- [x] Estrutura Gradle, Activity WebView local e manifesto inicial, ícone VectorDrawable, preparação de assinatura release.
- [ ] Recuperar os PNGs do ícone e forja-original.webp (conector não retornou bytes). Confirmar licença de distribuição da Saltblack Combat e reinserir SVG original em private-assets/forja-wordmark.svg; release bloqueada enquanto faltar. Ver docs/MIGRACAO.md. A arte do botão Forja no pacote original está presente, mas o SHA-256 difere de forja-original.webp; não substituir o binário por uma aproximação.
- [x] Workflow Android de validação criado (.github/workflows/android-validation.yml), com Java 17, Gradle 8.9 e SDK 35. Compila debug internamente, sem publicação de artefatos.
- [x] Validação estática direta dos arquivos do GitHub: sintaxe JS, 43 plataformas, 14 fabricantes/categorias, 494 referências de desenhos e 16 referências distintas de arquivos ativos (exceto PNGs PWA ausentes e o próprio JS já validado). Script de validação incluído.
- [x] Confirmar primeira execução do workflow e resolver eventuais erros de build/lint. Primeira execução 49066813604: validação da interface aprovada; falha no setup-android@v3 ao procurar pacote obsoleto tools, antes de compilar. Corrigido no commit 9b3958c com SDK preinstalado e instalação somente dos componentes necessários. Segunda execução 49067224557: SDK, Gradle e validação estática passaram; prepareForjaAssets falhou porque Gradle exigiu o arquivo privado ausente, apesar de optional(). Corrigido em 6f80d4c declarando uma coleção vazia quando o arquivo não existe, com estado de presença como entrada. A release continua bloqueada sem o SVG e assinatura. Terceira execução: 49067386045 — concluída com sucesso, assembleDebug, lintDebug e existência do APK interno confirmados; não houve distribuição.
- [ ] Nova chave permanente e backup seguro; nenhuma release criada.
- [ ] Validar interface lado a lado em Android 10; preservar visual do Hatchable, não criar interface alternativa.
- [x] Implementação inicial de navegação nativa de pastas via SAF: autorização persistente de leitura, consulta assíncrona, navegação no gerenciador original, pesquisa, atualização e propriedades dos arquivos. O usuário seleciona .Forja ou outra pasta pelo seletor Android; compilação/lint aprovados na execução 49067647044. Sem acesso irrestrito. Testes em dispositivo pendentes.
- [x] Implementação de criação de pastas e estrutura .Forja via autorização persistente de escrita SAF. Menu existente, confirmação explícita, reutiliza pastas existentes sem substituir arquivos. Cria fabricantes, 43 plataformas, - Dados dos Jogos, - Dados e - Capturas de Tela. Nome de pasta HTML5 - JavaScript evita separador inválido, catálogo visual permanece igual. Sintaxe JS e 43 nomes verificados; a validação Lint exigiu constantes explícitas para permissões persistentes. Corrigido sem desabilitar Lint; CI 49068213935 aprovada (assembleDebug e lintDebug); teste em dispositivo pendente.
- [x] Implementação inicial de varredura manual na estrutura .Forja autorizada, por console ou geral. Leitura de metadados, extensão conforme console, evidências VN/RPGM, prioridade CUE/GDI sobre trilhas, confirmação antes de adicionar, registro persistente de URIs e deduplicação por origem. Originais preservados. Limites 20 mil entradas/1000 grupos/3000 arquivos por grupo/profundidade 5; busca parcial sinalizada. Dez testes isolados de reconhecimento aprovados (N64, PS1 CUE/BIN, RenPy, MV, MZ, rejeição de incompletos/incompatíveis/ZIP não inspecionado). Ainda não extrai arquivos compactados, não executa jogos, não valida cabeçalhos de ROM nem sincroniza mudanças automaticamente; validação em aparelho pendente.
- [x] Sincronização manual inicial da biblioteca: prévia de novos e registros existentes, atualização de metadados SAF mediante confirmação, preservação de ID, nome personalizado, favoritos, histórico, capa e configurações; deduplicação por console e URI de entrada. Busca parcial não atualiza registros existentes. Nenhum jogo removido automaticamente. Corrigida contagem/tamanho de ROM individual dentro de pasta com múltiplas ROMs e indicação de limite de varredura. Testes de regressão e validação estática aprovados; assembleDebug e lintDebug aprovados na CI 49068821749. Teste em dispositivo pendente.
- [x] Organização individual inicial: ação existente de exportar configuração usa SAF para criar pasta estável por SHA-256 de plataforma/ID, com Confs, Saves, Slots e Capas. Exportação explícita de uma nova cópia JSON das configurações locais e mapeamentos, sem sobrescrever anteriores; limite de 512 KiB, autorização de escrita na .Forja. Pastas não são saves reais; integração dos motores futura. Identificação estável não depende de renomear o jogo. Testes do payload, assembleDebug e lintDebug aprovados na CI 49069125823; dispositivo pendente.
- [x] Verificação automática inicial de origens SAF: ao abrir/retomar, consulta em lotes rotativos de até 32 registros, intervalo mínimo de cinco minutos na sessão, sem varredura completa ou alteração de arquivos. Status em memória consultável na ação Localizar pasta, verificação manual individual. Falha de acesso não implica exclusão; registros e favoritos preservados. Testes de lote, assembleDebug e lintDebug aprovados na CI 49069310697; dispositivo pendente. Não detecta jogos novos automaticamente nesta fase.
- [x] Descoberta automática inicial por console: ao entrar/retomar a categoria, verifica somente a pasta dessa plataforma, intervalo mínimo de cinco minutos por plataforma e um minuto global. Assinatura SHA-256 de nomes/IDs/tamanhos/datas dos filhos diretos evita revarredura recursiva se não houve mudanças detectáveis. Mostra confirmação existente apenas com novos registros ou metadados alterados, nunca remove jogos. Alterações profundas podem não alterar a assinatura; varredura manual continua disponível. Cache em memória por sessão; testes de intervalo, assembleDebug e lintDebug aprovados na CI 49069440938; aparelho pendente. Não é monitoramento global contínuo.
- [x] Restauração individual inicial: leitura somente da cópia explícita mais recente em Confs, limite de 512 KiB e verificação de identidade/plataforma/formato, confirmação antes de aplicar somente preferências, configurações, mapeamentos, estilos e combos do jogo. Validação de escopo e chaves perigosas; não altera arquivos de backup nem dados de outros jogos. Restauração de saves reais, seleção de versões anteriores e persistência automática não incluídas. Testes, assembleDebug e lintDebug aprovados na CI 49069637998; aparelho pendente.
- [x] Persistência automática inicial: cópia privada Android por jogo selecionado ao salvar alterações, AtomicFile, debounce de 500 ms, conteúdo repetido ignorado, fila serial, restauração explícita da cópia local ou exportada. Não escreve automaticamente na .Forja, não substitui exportações, não restaura silenciosamente. Limite de 512 KiB; WebView continua como fonte principal. Corrigido cache da descoberta automática para não registrar como sincronizados jogos cujo diálogo ainda não foi confirmado. Testes, assembleDebug e lintDebug aprovados na CI 49069862315; aparelho pendente.
- [x] Grupo ZIP inicial: (1) inspeção manual de ZIPs diretamente nas pastas de plataformas via SAF, (2) limites de leitura/cópia temporária de 128 MiB por ZIP, 256 MiB por busca, quatro tentativas, 3000 entradas, validação de caminhos e nomes duplicados, (3) identificação de ROM única, prioridade CUE/GDI, evidências VN/RPG Maker e pasta envolvente, (4) registro persistente da URI do pacote e entrada interna como referência, preservando favoritos e dados existentes, (5) resumo de inspeção e testes automatizados. Apenas índice, sem extração/execução ou validação CRC de conteúdo. ZIPs maiores, aninhados, RAR/7z/TAR/GZ e pacotes ambíguos não são importados por esta rotina. Cache temporário privado removido ao término quando possível. CI 49070349119 aprovada (testes, assembleDebug e lintDebug); dispositivo pendente.
- [x] Grupo extração ZIP inicial: (1) ação explícita em Localizar pasta, (2) validação da origem na plataforma autorizada e preparação em área privada, (3) validação de caminhos, colisões, tamanho, espaço e CRC, com limpeza de área parcial e promoção para diretório exclusivo, (4) vínculo da cópia privada ao mesmo registro sem alterar URI original ou favoritos, (5) testes Java isolados com arquivos reais e testes JS de vínculo adicionados ao CI. Limites 128 MiB compactados, 512 MiB extraídos e 3000 entradas. Não executa arquivos; extração não é automática, não grava conteúdo extraído na .Forja externa; verificação da cópia, limpeza de cópias e recuperação após interrupção abrupta ainda pendentes. CI 49071144671 aprovada (testes JS/Java, assembleDebug e lintDebug); dispositivo pendente.
- [x] Grupo gerenciamento de cópias ZIP: (1) verificação da entrada extraída e contagem/tamanho real, (2) manifesto de identidade e tamanho da cópia nova, (3) recuperação explícita de referência ausente sem perder jogo, (4) remoção confirmada somente de cópia privada com manifesto correspondente, (5) limpeza de diretórios parciais com mais de 24h ao iniciar, testes de caminhos/medição/vínculo. Não é revalidação CRC após extração; cópias anteriores sem manifesto podem ser verificadas mas não removidas por essa função. Limpeza global de órfãos completos, cancelamento interativo, extração automática/externa e demais formatos pendentes. CI 49071472040 aprovada (testes JS/Java, assembleDebug e lintDebug); dispositivo pendente.
- [x] Grupo controle da extração: (1) progresso de cópia e descompactação com atualizações limitadas, (2) diálogo reutilizando estilo existente, ocultável e reaberto por Localizar pasta, (3) cancelamento cooperativo e limpeza parcial, (4) bloqueio de extrações simultâneas e de varredura/verificação automática enquanto extrai, (5) testes Java de progresso/cancelamento durante escrita e JS de percentual. Cancelamento não interrompe imediatamente I/O bloqueante; após promoção final a operação pode já estar concluída. Vínculo continua verificando identidade/URI/entrada; recuperação de cópias órfãs completas e alterações da origem ainda pendentes. CI 49071744657 aprovada (testes JS/Java, assembleDebug e lintDebug); dispositivo pendente.
- [x] Grupo versões ZIP: (1) registro da data de modificação/tamanho da origem, (2) bloqueio da extração se metadados divergirem antes ou depois da cópia temporária, (3) registro dos metadados e URI originais da extração, (4) indicação de cópia desatualizada ou versão desconhecida, preservando a possibilidade de remover cópia pelo vínculo original, (5) testes de versão e atualização do histórico. Detecção depende dos metadados fornecidos pelo Android e de varredura manual; não é hash integral do ZIP nem monitoramento contínuo. Cópias órfãs completas, formatos adicionais e extração automática/externa pendentes. CI 49071876412 aprovada (validação estática, testes Java/JS, assembleDebug e lintDebug); dispositivo pendente.
- [ ] Validar integração SAF em dispositivo, completar persistência externa e cobertura de todos os dados por jogo, importação de arquivos compactados e sincronização automática/diagnóstico de origens indisponíveis, configurações gerais/console/jogo, controles virtuais e físicos, perfis, combos, multiplayer local, capas, favoritos e histórico; verificar orientação e TV.
- [ ] Testes e aprovação da fase sem motores.

## Próxima tarefa
Testar autorização, leitura/escrita e varredura em dispositivo, validar exportação individual e verificação leve de origens, validar restauração e persistência automática local dos dados por jogo, validar descoberta automática por console e validar extração ZIP e gerenciamento de cópias, completar extração automática/externa, formatos adicionais e detecção global e demais funções, recuperar recursos gráficos faltantes sem violar licenças e validar fidelidade visual. Compilação inicial aprovada; testes em dispositivo ainda pendentes. Verificar estado real do repositório antes de alterar. Não distribuir APK de debug ou sem assinatura permanente.

## Histórico confirmado
- f0782ec: iniciar novo Forja Android.
- d517751: importar interface original (primeiro lote).
- fc302d1: completar estilos e pacote de controles.
- c12d9fd: base Android offline e configuração de assinatura, sem motores.
- a502362: script de validação de recursos.
- 2da96af: workflow de compilação interna e lint, sem distribuição.
- 9b3958c: corrigir preparação do SDK Android no runner hospedado.
- 6f80d4c: corrigir entrada opcional do SVG privado na validação interna.
- 80c668d, dfcd163, edade2a, 087dd0e: implementar ponte SAF de leitura e navegação no gerenciador original. Validação CI: 49067647044, success (assembleDebug e lintDebug).
- c479edf, 384d39d, 29aa621: criação de pastas e estrutura do Forja, nome de pasta HTML5 compatível. CI: 49067976867: compilação executada, Lint falhou com WrongConstant na permissão persistente SAF.

- 39aabe1: corrigir constantes explícitas de leitura/escrita no SAF, incluindo liberação de permissões antigas. CI: 49068213935, success (assembleDebug e lintDebug).
- ce57e7c, c3b0623: varredura SAF e integração à biblioteca existente, 10 testes isolados aprovados. CI: 49068464374, success (assembleDebug e lintDebug; etapa confirmada em 13/12/2026).

- 6e26670: sincronização manual SAF e testes de regressão; CI 49068821749, success (validação estática, assembleDebug e lintDebug).

- f7af946: exportação de configuração individual pelo SAF; CI 49069125823, success (testes, assembleDebug e lintDebug).

- d48fa08: verificação leve de origens; CI 49069310697, success.

- 6f8e4db: descoberta automática por console; CI 49069440938, success.

- b44d705: restauração de configuração individual; CI 49069637998, success.

- d7cd4f9: persistência automática local e correção da descoberta; CI 49069862315, success.

- 1fb4304: inspeção ZIP e registro na biblioteca; CI 49070349119, success.

- 0eb00ce: extração privada ZIP com CRC; CI 49071144671, success.

- 18ef4cb: gerenciamento das cópias extraídas; CI 49071472040, success.

- a9e7db7: progresso e cancelamento da extração; CI 49071744657, success.

- fb866ba: detecção de alterações do ZIP e vínculo da cópia extraída; CI 49071876412, success.

## Organização das próximas rodadas
Trabalhar com até dez tarefas relacionadas por rodada, sem impor dez mudanças quando houver dependências ou riscos. Manter alterações revisáveis, testes específicos de regressão e validação de cada conjunto. Não acumular mudanças incompatíveis apenas para reduzir o número de compilações. Em caso de falha, corrigir e revalidar antes de avançar. Os cinco blocos de planejamento são: (1) compactados e biblioteca; (2) armazenamento e configurações; (3) controles virtuais e físicos; (4) perfis, funções avançadas, interface e compatibilidade; (5) revisão, otimização, assinatura e aprovação. Funções existentes devem ser verificadas antes de qualquer reimplementação. Testes físicos e aprovação da fidelidade visual são indispensáveis; compilação verde não garante funcionamento em aparelho. Nenhum motor nesta fase.

## Etapa futura
Após aprovação da base, migrar Visual Novel e RPG Maker e tradução offline/IA do antigo Forja. Depois motores retro, priorizando NES, SNES, N64, PS1, PSP. Não integrar antes da aprovação.

Atualizar este arquivo a cada etapa concluída com commits, testes efetivamente executados, pendências e próxima tarefa. Não declarar funções prontas sem validação.
