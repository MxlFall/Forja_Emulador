# Forja — Registro de defeitos e testes de regressão

## 1.1.9 · Recuperação prioritária da abertura e da busca (candidata)

Relato do proprietário (26/12/2026): jogos deixaram de abrir; VN/RPG Maker não aparecem na busca automática nem manual. Não considerar resolvido no aparelho até validar um novo APK.

- **P0 — armazenamento:** a resolução de destino podia bloquear quando havia duas bibliotecas ou uma preferência antiga. Somente `Documents/.Forja` (ou uma `.Forja` autorizada no armazenamento interno/cartão SD) é gerenciada. A pasta visível antiga não é criada, renomeada, mesclada ou apagada. A busca geral/manual pode ler jogos soltos fora da biblioteca mediante permissão de arquivos; referências antigas a jogos continuam legíveis pelo acesso direto.
- **P0 — descoberta:** a consulta de identidades de VN/RPGM ocorria antes de publicar o jogo e podia criar pastas ou abortar a busca. Agora a consulta é somente leitura, falhas de associação não ocultam jogos cujo conteúdo foi verificado e não geram IDs concorrentes. Busca geral prioriza a biblioteca; busca automática PC utiliza a mesma varredura e identificação da busca explícita (limites e cancelamento mantidos); seleção manual inclui a própria pasta do jogo.
- **P0 — abertura:** a associação de saves indisponível não autoriza substituir conteúdo nem escolher outro vault. Com conteúdo válido, o caminho existente de confirmação de jogo com dados privados fica acessível; conflitos continuam impedindo gravação em dados compartilhados. URIs legadas longas são aceitas dentro do limite existente de 8192 caracteres; reautorizar o mesmo documento não deve alterar sua identidade física.
- **Validação local:** testes Java de descoberta/preparação VN e RPG Maker e testes Node de busca cruzada, identidade, reconciliação e atualização passaram. Testes Android adicionais cobrem o destino oculto, a leitura sem criar pastas, a identidade reautorizada, a fronteira URI e as URIs longas. Compilação e instrumentação no CI ainda precisam ser confirmadas.
- **Critério para liberar:** instalação limpa e atualização sobre 1.1.9 sem limpar dados; achar a mesma VN Ren’Py 7/8, RPGM MV/MZ e RPGM XP/VX/VX Ace por busca automática, pasta .Forja, geral e manual; abrir a partir da biblioteca; salvar, sair, reabrir e conferir arquivos e identidade. Testar ROMs suportadas, cartão SD, permissão negada/reconcedida, coexistência das duas pastas e segunda busca sem duplicatas. Não publicar versão final antes dos testes em aparelho.

### Organização dos controles — lote seguinte (26/12/2026)
- Evidência do lote anterior: CI Android [52012622453](https://github.com/MxlFall/Forja_Emulador/actions/runs/52012622453) aprovou abertura real de fixtures NES/SNES/N64/GB/GBC/GBA/PS1 no Android virtual; CI VN [52012622490](https://github.com/MxlFall/Forja_Emulador/actions/runs/52012622490) aprovada. Nenhuma conclusão sobre desempenho físico ARM.
- Causa confirmada em GameVault106: a mesma biblioteca privada global `control-profiles/library.json` era capturada em cada cofre, como blob em Confs. A comparação de um snapshot global antigo com o atual também podia invalidar a restauração de um jogo que não tinha problema nos próprios saves.
- Agora perfis globais são sincronizados em uma única cópia verificada `.Forja/- Dados/Controles/biblioteca.json`, sob o lock existente, com SHA-256 e comparação com a última versão sincronizada. Preservar associação por jogo e preferências individuais no índice. Manter somente o espelho legível existente `Controles/forja-controles.json` das preferências estritamente individuais, sem a biblioteca global (contrato de reinstalação). Cópias legadas e referências permanecem; a limpeza destrutiva fica pendente até migração validada. Uma biblioteca global externa divergente e uma privada editada não são sobrescritas. Recuperação sem cópia privada/central só quando os manifestos legados atuais consultados concordam; divergência é reportada, sem eleger silenciosamente uma versão.
- Teste Android novo: dois cofres, migração de snapshot antigo, nova versão compartilhada, reinstalação simulada, substituição externa, conflito simultâneo e backup do save independente, recuperação legada concordante e divergente. Execução Android deste lote pendente. Reexecutados localmente os testes Node de busca cruzada, identidade/estabilidade e atualização da biblioteca; aprovados.
- Próxima etapa: reconhecer os dados legítimos copiados diretamente (saves, slots, capas, traduções), verificar cache/identidade e abertura no motor. Não adicionar motores nem opções novas. Ver `docs/RECUPERACAO_119.md`.

### Dados ativos e vistoria pré-APK
- CI do lote de controles: [VN 52017633061](https://github.com/MxlFall/Forja_Emulador/actions/runs/52017633061) aprovada; [Android 52017633038](https://github.com/MxlFall/Forja_Emulador/actions/runs/52017633038) falhou na compilação de instrumentação por duas chamadas inexistentes a GameTree106.write; corrigidas para GameVault106.write. Não houve execução desses testes naquele run.
- **P1 — saves ativos:** um save legítimo editado ou copiado podia ser tratado como conflito com o checkpoint histórico. No uso normal, uma pasta direta inicializada e vinculada ao jogo é fonte ativa; não restaurar blobs antigos sobre ela. Backup estrito continua verificando integridade e preservando recuperação anterior. Pasta ativa vazia preserva remoções; se a pasta inteira estiver ausente, a recuperação verificada continua possível. Preferências já preenchidas do jogo não são substituídas por snapshot no uso normal.
- **P1 — caminhos:** alinhar o limite de identidade (8192) e envelope JSON (64000) no fluxo principal de abertura VN/RPGM e tradução. Endpoints legados ainda a revisar.
- Instrumentação adicionada para saves ativos dos sete consoles, Ren'Py 7/8 e RPG Maker, versão anterior, arquivo retirado, backup histórico danificado e recuperação de pasta ausente; inventário PS1 e conversão de capa JPEG. Execução Android pendente.
- Testes locais aprovados: VnLaunchSourceTest, LibraryData109Test, PcSaveImport109Test, ZipExtractionTest; Node busca cruzada, estabilidade, atualização da biblioteca e ponte RPGM. Análise sintática Java aprovada; não substitui compilação Android.
- Não concluídos: reconhecimento/importação direta de tradução, conflitos privados, cache e identidade de capas, todos os slots e botões, desempenho ARM e validação física. Vistoria inicial e condição de passagem para APK documentadas em [docs/VISTORIA_PRE_APK.md](docs/VISTORIA_PRE_APK.md).

### Vistoria P0 — restauração primária independente de tradução e preferências
- **P0 — causa:** na abertura normal, a seleção da geração e a pré-verificação eram compartilhadas por saves, traduções privadas e preferências. Um conflito de tradução, blob de tradução ausente ou preferência inválida podia vetar a recuperação do save, provocar retrocesso para geração anterior ou deixar o jogo seguir com um conflito primário mascarado como aviso complementar.
- **Correção:** validar a estrutura do índice e selecionar a geração pelos saves verificados; restaurar primeiro os saves da mesma geração, confirmar a migração direta e tratar tradução/preferências depois. A restauração estrita existente mantém a verificação integral. Na abertura, conflito de save não estabelecido é erro, não aviso: impedir uso compartilhado e manter o fluxo existente de escolha explícita de dados privados ou retorno. Não rodar backup sobre uma restauração complementar pendente. Verificar também SHA-256 do arquivo efetivamente copiado antes da publicação.
- **Instrumentação preparada:** VN/RPGM com duas gerações, save mais recente ausente, tradução local editada, blob histórico de tradução ausente e configuração inválida; o save mais recente deve recuperar sem alterar o arquivo secundário ou índice; restauração não-lançamento continua recusando checkpoint complementar pendente. GBA com conflito primário anterior à migração deve recusar abertura compartilhada sem sobrescrever dados.
- **Evidência:** CI VN [52019822216](https://github.com/MxlFall/Forja_Emulador/actions/runs/52019822216) aprovada; Android [52019822343](https://github.com/MxlFall/Forja_Emulador/actions/runs/52019822343) ainda em andamento ao iniciar este lote. Testes locais Java de descoberta VN, inventário incluindo PS1, importação de saves e ZIP e testes Node de busca cruzada, estabilidade, atualização, ponte RPGM, reconciliação, remapeamento e raiz aprovados. Análise sintática Java do lote novo aprovada; instrumentação Android específica pendente.
- **Limites:** edição conflitante da tradução permanece preservada e reportada, sem novas versões do backup do jogo até resolução. Importação de catálogo/patch solto não comprovada; não concluir que toda tradução voltou a funcionar. Sem APK candidato, release ou instalação física.

### Vistoria P0/P1 — vínculo em cache e destino de importação
- **P0 — causa:** o cache de GameVault106 reutilizava o caminho sem reler Confs/identidade.json. Uma pasta movida, substituída ou com vínculo alterado durante a sessão podia ser usada para operações de outro jogo ou recriada vazia. Agora validar diretórios canônicos, sistema, hash vinculado, proprietário, ID persistente e alias do jogo em uso; atualizar aliases a partir do registro atual. Se o vínculo armazenado mudar, reabrir somente uma pasta existente verificada dentro do console; se não localizada, recusar o uso compartilhado, sem criar nova pasta de dados. Verificar antes de restauração, inventário, checkpoint, publicação de manifesto, limpeza e importação. Não declarar proteção absoluta contra movimentação concorrente durante execução nativa de jogo.
- **P1 — causa confirmada de importação VN/RPGM:** o destino calculado já era externo, porém pcImportDirectory109 aceitava apenas caminhos dentro de filesDir privado. O fluxo falhava mesmo para um save válido. Agora utilizar exatamente o destino do motor no cofre verificado: RenPy7/8/Slots, RPG Maker/Saves (XP/VX/VX Ace) e RPG Maker/Slots/MV ou MZ, recusando outro sistema, pasta de outro jogo, links e traversal. Não carregar automaticamente nem sobrescrever slots ocupados; motor 2000/2003 não ganha importador novo.
- **Testes locais aprovados:** PcSaveImport109Test agora testa os sete motores, destinos externos, destinos privados errados, escapes, links, tipos incompatíveis, colisões e cancelamento. LibraryData109Test (incluindo PS1), busca cruzada, atualização e ponte RPGM aprovados. Análise sintática Java aprovada. Instrumentação nova preparada para GBA/VN/RPGM: mover pasta, reabrir vínculo existente, trocar identidade, recusar criação de pasta vazia, impedir publicação durante mudança do vínculo e recuperar checkpoint após correção. Ainda não executada no Android.
- CI anterior: [VN 52021149495](https://github.com/MxlFall/Forja_Emulador/actions/runs/52021149495) aprovada, [Android 52021149505](https://github.com/MxlFall/Forja_Emulador/actions/runs/52021149505) em execução durante a revisão. A tentativa Android anterior [52019822343](https://github.com/MxlFall/Forja_Emulador/actions/runs/52019822343) foi cancelada ao atualizar o PR. Nenhuma validação Android conclusiva atribuída a esses lotes enquanto não houver run completo no último commit.
- Pendências: importação real pelo diálogo e motor em Android, reconhecimento de traduções copiadas diretamente, slots/capas após reinstalação, revisão dos botões e desempenho físico. Sem APK candidato ou release.

### Vistoria P1 — tradução copiada e capas atualizadas
- **Validação de referência aprovada:** commit b080900d48d99a2fcc9c5a94fe49ca1a55306c30: [Android 52022386522](https://github.com/MxlFall/Forja_Emulador/actions/runs/52022386522) e [VN 52022386523](https://github.com/MxlFall/Forja_Emulador/actions/runs/52022386523) completos com sucesso, incluindo instrumentação de vínculos, saves e reinstalação, abertura das sete plataformas retro, auditoria automatizada e verificação de arquiteturas. Apenas ambiente virtual; desempenho físico não comprovado.
- **P1 — tradução copiada:** arquivos de texto já usados pelo Forja (catalog.json, patch.json e enabled) colocados em Traduções de um cofre vinculado não eram reconhecidos fora do manifesto histórico. Recuperar somente para o destino privado existente, com verificação do vínculo, limites de tamanho, SHA-256, correspondência catálogo/textos, tags, caminhos e formato. Cópia de ativação apenas com patch novo válido e marcador pt-BR. Não importar scripts, arquivos desconhecidos ou ZIP automaticamente. Não substituir catálogo/patch privado divergente nem remover originais. Recibo leve em Confs/traducao-copiada-126.json identifica a última cópia reconhecida, para uma cópia antiga não anular edições/desativação nem restauração após reinstalação. Cópia solta divergente recebe aviso sem paralisar checkpoint verificado de saves; conflito real de manifesto histórico continua separado e não autoriza regravação.
- **P1 — capas:** uma miniatura de origem guardada em memória prevalecia sobre o arquivo original restaurado da pasta Capas após atualização. Dar preferência à prévia externa atual; manter capas manuais, específicas de proporção e fallback nativo. Usar a mesma regra ao renderizar biblioteca e ao entregar prévia assíncrona.
- **Testes locais aprovados:** atualização da biblioteca incluindo substituição de capa e precedência sobre cache, busca cruzada (4096 jogos), estabilidade de identidade, ponte RPGM, PcSaveImport109Test e LibraryData109Test. Análise sintática Java aprovada. Instrumentação Android nova para VN/RPGM com catálogo/patch copiado, ativação, edição legítima, desativação, reinstalação, conflito e backup de save independente, tokens inválidos e texto de outro catálogo; execução pendente.
- **Limites:** a colocação no cofre vinculado indica associação pelo usuário; um catálogo solto não prova sozinho a origem dos textos no motor. Patch diferente é preservado para revisão/importação por ZIP existente, nunca mesclado automaticamente. Catálogo RGSS bruto precisa do preparo existente. Recuperação não substitui a auditoria da tradução em execução, slots, botões e desempenho físico. Sem APK candidato ou release.

### Slots e continuidade retro — lote 127 (26/12/2026)
- **P1 — miniatura ausente:** a consulta do índice exigia simultaneamente o arquivo .state e a imagem .png. Remover apenas a miniatura inutilizava artificialmente um estado válido. Agora o índice identifica o estado independentemente da imagem; a prévia é opcional, com limite de leitura e dimensões e sem aceitar links. Integridade e compatibilidade do estado continuam verificadas ao carregar/exportar; a lista não faz hash integral dos sete arquivos a cada abertura.
- **P1 — índice danificado:** erro de leitura era exibido como slot vazio, oferecendo uma ação que falhava. Exibir índice inválido e preservar seus arquivos; bloquear gravação/carregamento/opções nesse índice. Não reconstruir automaticamente índices perdidos nem apagar conteúdo não identificado. O teste host dos sete slots aprovou ausência/limite de miniatura, ponteiro vazio/danificado, estado ausente e links. Teste Android em NES/SNES verifica carregamento/exclusão de estado sem imagem e índice inválido não sobrescrito.
- **P0 — continuidade ao cancelar seletor:** abrir Carregar estado a partir da biblioteca pulava a recuperação da sessão anterior; cancelar o seletor e continuar podia iniciar outro progresso. Recuperar a continuidade antes do painel pausado; se incompatível, manter confirmação explícita existente antes de iniciar. Não gravar só por exibir/fechar o painel, preservar slots e saves nativos. Teste PS1 OpenBIOS verifica o segundo disco antes/depois de cancelar o seletor da biblioteca. Teste Android ainda pendente.
- **P1 — exportação:** recusar slot desaparecido e destino nulo sem mensagem falsa de sucesso. Verificação integral antes da exportação mantida.
- **P1 — próximo achado de UI:** no menu da biblioteca, Continuar e Reiniciar ainda convergem para startGame/launchRetro105; o motor tenta recuperar o estado anterior. Revisar a distinção do reinício explícito, confirmação e dados nativos no próximo lote (não corrigido por este commit). Os fluxos de slots VN/RPGM e os demais botões ainda não estão validados.
- Teste host e sintaxe Java deste lote aprovados; compilação integrada, instrumentação e testes físicos ainda pendentes. Não publicar APK.

### Botão Reiniciar da biblioteca retro — lote 128
- Validação do lote de traduções e capas: commit 8917469, [Android 52044543754](https://github.com/MxlFall/Forja_Emulador/actions/runs/52044543754) e [VN 52044543771](https://github.com/MxlFall/Forja_Emulador/actions/runs/52044543771) aprovados (Bloco 7, reinstalações e smoke dos motores existentes). O lote 127 de slots foi encaminhado para validação separada em 52046364918 / 52046364926.
- **P1 — botão:** Continuar e Reiniciar da biblioteca retro chamavam o mesmo startGame, que sempre tentava recuperar a continuidade. Reiniciar (menus da biblioteca/opções do jogo) agora tem confirmação ligada ao ID selecionado e usa o modo explícito de reinício no bridge; Continuar e Carregar estado mantêm recuperação. Recusar confirmação cancelada, duplicada ou de outro jogo. Não alterar os motores VN/RPGM nem os fluxos demonstrativos neste lote. Também corrigida referência a variável local ausente no antigo corePage.
- **Preservação:** o motor só usa o mecanismo de arquivar o último checkpoint em previous.state já existente após inicializar e produzir vídeo. Não apagar saves nativos nem slots. O mecanismo anterior mantém uma continuidade arquivada (não cria histórico ilimitado); uma abertura sem confirmação não arquiva nada. Um request de slots nunca pode reiniciar simultaneamente.
- Teste local Node em todos os sete consoles: três modos, cancelamento, confirmação obsoleta e duplicada aprovados; também busca, atualização e bridge RPGM aprovados. Instrumentação nova para PS1 verifica cancelamento, novo boot no primeiro disco em vez do segundo, memória e slot intactos, bytes da continuidade arquivada. Ajustado o teste anterior de abrir slots para tocar o menu real do WebView: act() é privado da closure, não invocável pelo evaluateJavascript. O teste funcional não foi dispensado. Sintaxe Java aprovada, Android e físico pendentes.
- **Achado P1 para próximo lote:** a ação Carregar estado da biblioteca VN/RPGM ainda chega ao painel web demonstrativo em vez dos slots nativos. Rastrear a tela e ações reais de cada motor, sem simular estados nem oferecer controles inexistentes; revisar Reiniciar VN/RPGM separadamente. N64/PS1: medir efeito real das predefinições e precedência de resolução/filtro; não inferir FPS de ARM a partir de x86.

## 1.1.8 · Identidade persistente e metadados genéricos — corrigidos

- **F-15 (novo):** VN que funcionava na 1.1.6 abria na 1.1.7 mas criava nova pasta de dados com sufixo hash (ex: `Cum Detective-374d5e9c5805`) em vez de reutilizar a pasta antiga (`Cum Detective`). Causa: vaults legados sem `persistentId` não eram recapados quando o hash do conteúdo mudava após atualização de arquivos. Correção: migration de vaults legados por correspondência de localização em `persistentOwnerIdentity106`, `persistentOwner106` e `GameVault106`.
- **F-16 (novo):** Novos jogos recebiam nome genérico "Version" com sufixo hash (ex: `Version-8bba49908ba2`). Causa: metadados internos (`config.name`) podiam conter valores genéricos que eram aceitos como título. Correção: filtro `validTitle118`/`genericTitle` rejecting "Version", "Game", "Windows", "PC", "Ren'Py" como título, em todos os pontos de extração e definição de nome.
- **Busca online removida:** menus "Capas dos consoles" e ações relacionadas (`art109`, `toggleArt109`, `batchArt109`) removidos conforme planejamento 1.1.8.
- **Pendência física:** validar no Moto E7 e Redmi 12C que VN reutiliza pasta antiga após atualização e que novos jogos não receive nome "Version".

## 1.1.7 · Regressão de VNs na 1.1.6 — corrigida

- **Regressão:** nas 1.1.6, VNs que funcionavam na 1.1.5 não abriam. Causa identificada: `vault106` em `ForjaFolders` comparava o hash salvo nas preferences com o `sha106` da URI atual; após renomear/mover a pasta, o hash muda e o launch era bloqueado com "A pasta mudou" ou "Escaneie o jogo novamente."
- **Correção:** identidade persistente (`persistentId106`) separada da localização. Para VN e RPG Maker, o jogo recebe um ID persistente (`forja-*`) gerado uma única vez e persistido; o vault é resolvido por essa identidade mesmo após mudança de URI/hash. Cartuchos mantêm hash de conteúdo como identidade.
- **Rolagem:** `render()` em `forja-start.js` evita recriar o DOM quando a chave de listagem não mudou, preservando `scrollTop` ao retornar à biblioteca.
- **Testes:** `scripts/test-stability117.mjs` novo; asserções de `persistentId106` adicionadas aos testes existentes (não removidas nem enfraquecidas). Validação #263 (run 51257836381) verde.
- **Pendência física:** testes em Motorola Moto E7 e Xiaomi Redmi 12C após entrega do APK assinado.

## 1.1.3 · Abertura e atualização

- Reproduzir a configuração de um Android 10 com acesso direto e vínculo anterior do seletor sem permissão persistida. Testar a preparação real da VN 8 e do RPG Maker MZ pelo mesmo código da biblioteca.
- Instalar a versão de teste do commit 276c2d0, criar os dados da 1.1.2 e atualizar sem remover o pacote. Verificar a permanência dos arquivos externos, das preferências privadas e dos slots antes de testar uma reinstalação limpa separadamente.
- Verificar a movimentação de um programa de teste de GB sem o seletor de pastas e localizar outro de GBA adicionado depois da primeira busca. Preservar uma identidade quebrada de outro título sem impedir o N64 de abrir.

## 1.1.2 · Casos de regressão

- Verificar títulos de cartuchos pelo catálogo sem alterar a identidade dos dados. Conferir 4.096 jogos na segunda leitura, nomes manuais, formatos antigos e novos de capa e compactados em subpastas autorizadas.
- Testar a sequência de capturas em Ren’Py 7 e 8 e validar PNG de GBA no Android. Preservar arquivos existentes e remover saídas incompletas.
- O fluxo de validação Android executa `scripts/test-reinstall112.sh` apenas no emulador descartável. O teste cria dados sintéticos de VN, reinstala o aplicativo, confirma a limpeza dos privados e verifica dados persistidos, preferências, traduções, três capas, saves, slot e numeração. O teste não reproduz as permissões de todos os aparelhos ou cartões SD físicos.

## Correções de biblioteca e portáteis sobre 1.1.1

- VN e RPG Maker · testes locais de descoberta, metadados literais, importação e ponte de saves. Testes Android adicionados para System.json com BOM, título de MV, arte de menu Ren’Py e miniatura persistida. Conferir em jogos reais as edições empacotadas e os catálogos de tradução.
- Oito plataformas · testes JS de varredura geral e da pasta, busca minimizada, preservação de nomes manuais e segunda leitura sem duplicar jogos. A identificação depende do conteúdo disponível. O catálogo de ROMs por SHA-256 permanece sem entradas.
- NES, SNES e N64 · testes locais dos núcleos e de estado com programas de teste. O teste Android de N64 exige que a pasta externa e a identidade correspondam ao jogo.
- GB, GBC e GBA · programas de teste originais em `runtime/retro/tests/HandheldTest.java` exercitam os núcleos reais no computador. Foi reproduzida memória de save vazia no GBA. Após o ajuste foram obtidos 139264 bytes no GBA e 8192 bytes em cada jogo de teste GB/GBC. Cobertos controles, vídeo, áudio, estados, leitura e escrita de memória e recuperação de arquivos antigos com recusa de conflito. O teste Android cobre abertura por varredura, toque, salvamento rápido, miniatura e reabertura nos três.
- Consultar a execução de Validar base Android da branch para o resultado da integração. Sem teste físico nesta etapa. Nenhum dado do dispositivo do usuário foi acessado.

## 20/12 — candidata 1.1.1, revisão do armazenamento e varredura

- F-04/F-05: varredura geral não deve ignorar `.Forja` por caixa alta; progresso deve contabilizar duplicatas e biblioteca preferir a cópia interna. Host JS passou para oito sistemas; verificar Android/SD.
- F-07/F-09: nomes legíveis aceitos pelos leitores de saves/capas; metadados GB/GBC/GBA e título CGB corrigidos. Testes host com fixtures sintéticos passaram.
- F-13: 1.1.0 desativava o backup/restauração sem redirecionar todos os motores. Reintroduzidos contratos diretos, migração não destrutiva e cópias verificadas. Instrumentação adicional preparada, não declarar encerrado até CI e teste físico após reinstalação. Não limpar dados reais sem backup independente.
- F-14: diagnóstico aceitava apenas os cinco motores iniciais e podia impedir GB/GBC/GBA de abrir; corrigido whitelist e relatório geral. Falta executar os novos motores em aparelho.
- A 1.1.1 não elimina cópias antigas nem resolve conflitos automaticamente; mudanças são candidatas, sem APK validado neste registro.


Atualizado em 20/12/2026. Testes físicos relatados com 1.0.8 no segundo aparelho. Desenvolvimento em vibe/storage-restructure (PR #9).

## Correções GB/GBC/GBA (20/12/2026)

- **GBA entry point byte order:** `Cartridge105.inspect()` usava `readInt()` (big-endian) para validar a instruction ARM do entry point GBA. GBA é little-endian. Corrigido com `Integer.reverseBytes()`. Sem esta correção, ROMs GBA válidas eram rejeitadas.
- **Engine incorreto no scan:** `forja-start.js` atribuía `Snes9x` como engine padrão para todos os systems cartridge (gb, gbc, gba recebiam engine errado). Corrigido para atribuir engines corretos por system.
- **Listing de cores GB/GBC/GBA:** `forja-start.js` listava `mGBA, VBA` como cores, mas os motores integrados são gambatte (GB/GBC) e beetle-gba (GBA). Listing corrigida.
- **Fechamento do GB:** causa provável era ROM inválida passando na validação (relacionada ao bug de byte order). Validação corrigida. Confirmação depende de teste em aparelho físico.

## Regra de revisão transversal (19/12/2026)

O motor em que o proprietário observou o defeito indica onde reproduzir primeiro. Não determina sozinho o alcance do problema. Para cada relato novo:

1. Identificar as implementações compartilhadas e específicas e verificar o mesmo fluxo em toda plataforma/motor em que a função existe, incluindo VN (Ren’Py 7/8), RPG Maker (2000/2003, XP/VX/VX Ace, MV/MZ), NES, SNES, N64, GB, GBC e GBA. Repetir a conferência quando novos motores forem integrados.
2. Corrigir a causa compartilhada e as variantes afetadas no mesmo conjunto. Respeitar as diferenças reais entre motores (por exemplo, a origem de uma capa ou o formato de um save).
3. Registrar por motor se o comportamento foi reproduzido, se houve correção, qual teste realmente passou (estático, isolado, integração Android ou aparelho físico), se a função é inaplicável ou se ainda falta evidência.
4. Se o defeito estiver em biblioteca, armazenamento, menus, controles, saves ou metadados, incluir os demais motores compatívels nas verificações de regressão. Testes do proprietário são amostras do uso real, não uma obrigação de conferir todas as combinações.

### Motores GB / GBC / GBA — branch vibe/gb-gba-engines · PR #8

- **Motores:** Game Boy e Game Boy Color (gambatte-libretro, GPL-2.0), Game Boy Advance (beetle-gba-libretro, GPL-2.0).
- **Implementação:** Build system, frontend C++ (systems 3/4), Java (Cartridge105, RetroSession, RetroActivity, ForjaFolders), UI (forja-start.js).
- **CI verde:** [50583541045](https://github.com/MxlFall/Forja_Emulador/actions/runs/50583541045) — compilação e testes automatizados passaram.
- **Validações pendentes:** Testes em aparelho físico, compatibilidade com jogos reais, saves/battery, controles, desempenho no Moto E7.
- **Casos de teste prioritários:** ROMs .gb, .gbc, .gba; saves battery; states serializados; controles digitais; proporções de tela.

### Primeira revisão do relato de reescaneamento

Teste local de interface executado sobre a implementação da branch `forja/update-109` (a918b50). Simula busca inicial, inclusão posterior, resultado anterior minimizado, nova leitura, resposta obsoleta e duplicatas. Confere título/versão personalizados e reconhecimento de novos registros.

| Fluxo | VN | RPG Maker | NES | SNES | N64 |
|---|---|---|---|---|---|
| Reescaneamento da Forja (simulação de callbacks) | Passou | Passou | Passou | Passou | Passou |
| Reescaneamento geral (simulação de callbacks) | Passou | Passou | Passou | Passou | Passou |
| Metadados recebidos e edições preservadas (simulação) | Passou | Passou | Passou | Passou | Passou |
| Reescaneamento com novos arquivos físicos e metadados reais | Pendente | Pendente | Pendente | Pendente | Pendente |

A simulação não representa execução do núcleo em cada variante de Ren’Py/RPG Maker nem acesso ao armazenamento real. Manter a execução Android em andamento. Incluir o caso transversal na próxima atualização dos testes automatizados.

## Verificações para a 1.0.9

- Relato de 19/12: adicionar VN manualmente pelo EXE reconheceu a capa e rodou, mas exibiu o nome da pasta. Testar opções .rpy com literais, RPA/RPYC sem fonte antes e depois da primeira abertura, retorno normal e atualização em nova busca, sem sobrescrever nome/versão manual.
- Relato de 19/12: segunda busca não lista arquivos adicionados após a primeira. Repetir busca minimizada e comum em Forja e geral, inserir VN, RPGM e ROM em pasta já existente, confirmar inclusão e ausência de duplicatas. Conferir leitura parcial de subpastas sem abandonar outras.
- Testar descoberta de estados portáteis em Saves/Slots, extensão livre, rejeição de blob/índice/link, arquivo danificado, outra ROM/ABI e capacidade do núcleo. Copiar para slot vazio sem alterar a sessão e manter arquivo original.
- Importação manual PC: usar Saves/Slots do cofre de cada VN e RPG Maker local, selecionar arquivo confiável com nome original ou renomeado. Ren’Py 7/8: ZIP com log, versão e CRC; confirmar publicação no slot com sufixo real após reiniciar, sem carregar, sem substituir slot ocupado, original intacto. XP/VX/Ace: cabeçalho e extensão da geração, slot convencional do jogo, conflito Save1/Save01, cópia interrompida. MV/MZ: save original comprimido, JSON e envelope Forja, slot independente 6, JSON profundo/incompleto e tamanho excessivo; conferir carregamento explícito de fixture compatível em jogo real. Rejeitar arquivo de motor diferente, conteúdo alterado, vínculo de pasta inválido e importação durante sessão. Os testes de formato são sintéticos; compatibilidade de jogos reais e a interface Android ainda exigem validação. Console: confirmar Importados (estado portátil), sem fingir suporte SRAM bruto/RTC ou RPG Maker 2000/2003.
- Conferir pasta oculta, visível, ambas e conflito com um arquivo, usando Documents interno e SD. Confirmar que a autorização anterior sobrevive a cancelamento e que não aparece uma segunda raiz.
- Atualizar biblioteca manualmente (implementação inicial e testes locais aprovados, Android e físico pendentes): sem nova seleção nem limpeza de dados, cadastrar jogos das cinco plataformas, editar/substituir/adicionar/remover imagem em Capas ou na origem e adicionar saves compatíveis às pastas individuais. Conferir atualização de metadados disponíveis, miniaturas e lista de imports na biblioteca/detalhes de cada jogo; preservar nomes e capas definidos pelo usuário, histórico, favoritos, preferências, saves e slots ocupados. Recusar save de outro jogo/motor ou danificado sem substituir dados. Verificar origem fora da Forja, SD, compactados, falta de rede/permissão, cancelamento, repetição e biblioteca grande. Registrar formatos efetivamente aceitos por motor; não prometer importação universal.
- Conferir atualização de um jogo local sem tocar no nome personalizado, preferências ou saves. Testar arquivo trocado e busca com 1.500 registros e ZIP de duas ROMs.
- Tradução em VN e RPG Maker. Verificar marcadores, falha de gravação sem perder o rascunho, cancelamento ao copiar o original, prévia da substituição, histórico e filtros.
- Pulsação global em 0/5/7/10/15%. Testar toque, diagonal, deslizamento, cancelamento, pausa e três dedos. Conferir os cinco modelos, botões extras, perfis, sequência de seis comandos e retorno ao tamanho inicial. O teste Android de NES/SNES verifica a troca de direção e o cancelamento.
- N64 e SNES exibiram nomes sem capas mesmo com dados limpos e nova pasta. O fluxo anterior de capas locais automáticas atendia VN/RPGM. Testar consulta individual e em lote, reinício offline, imagem vizinha e preservação de capa manual. Não repetir limpeza de dados.
- Conferir posições do menu N64 em relação ao RPGM e verificar atalhos. Repetir 007 (três fases), Majora’s Mask e saves de South Park que funcionaram na 1.0.8.
- Abrir estado exportado após renomear. Rejeitar outro jogo, arquivo truncado ou com bytes extras. Confirmar que cancelar preserva sessão e slots.
- Conferir proporções, arraste, vínculo, restauração, herança e cancelamento no editor. Validar em paisagem e após reabrir.

## Defeitos observados

| ID | Relato / contexto | Situação | Critério de encerramento |
|---|---|---|---|
| F-01 | Ícone quadrado recortado dentro da área redonda (APK inicial) | Correção histórica a conferir | Ícone adaptativo centralizado em launchers circulares e quadrados |
| F-02 | Falha de autorização de arquivos, mídia e SD (APK inicial) | Correções históricas; reteste | Autorizar interno/SD, manter permissão ao reabrir, revogar/reautorizar sem travar |
| F-03 | VN que funcionava no Forja antigo não era encontrada; outra falhava ao preparar (1.0.1, Moto E7) | Revisões históricas; reteste com jogos originais do relato se disponíveis | Reconhecer e abrir VN 7/8 compatível; mensagem específica se inválida |
| F-04 | Escanear Forja não encontrava jogos descompactados dentro da própria pasta; Escanear geral encontrava (1.0.6) | Correção 1.0.7 parcial; melhorias 1.0.8 | Ambas as buscas encontram o mesmo jogo elegível sem duplicá-lo |
| F-05 | Busca parada ~5 min; seleção manual presa em “Aguarde a operação atual” (1.0.6, Moto E7) | Hotfix 1.0.7 e melhorias 1.0.8; reteste | Cancelar/terminar libera operações; seleção manual funciona após erro, busca minimizada e conclusão |
| F-06 | Busca ainda lenta, especialmente em VNs grandes (1.0.7) | Cache/lotes/indicador em implementação; medir | Biblioteca com ~1000 jogos, VN grande, interno e SD; medir primeira busca e repetição; navegar sem bloquear, progresso honesto |
| F-07 | Nome/versão reais ausentes, título baseado em arquivo/pasta; capas originais não reconhecidas como esperado | Metadados internos revisados; catálogo ROM pendente | Título/versão originais quando disponíveis; fallback honesto, edições manuais preservadas |
| F-08 | Tamanho de VN/RPGM considerava só arquivo inicial | Revisar cálculo de tamanho total | Comparar soma dos arquivos do jogo e tamanho do pacote quando compactado; não inventar tamanho |
| F-09 | Capas personalizadas adicionadas na pasta de dados não reconhecidas automaticamente | Correção em código 1.0.8; teste isolado de fallback passou | 1:1, 3:4, 4:3 independentes, original se faltar a personalizada; sincronizar substituições/remoções; formato inválido não apaga original |
| F-10 | N64: GoldenEye 007 e Zelda lentos/travando mesmo em Leve; South Park permitiu concluir primeiro nível | Otimizações em código; sem FPS físico medido | Medir cadência, áudio e tempo de quadro no mesmo aparelho e jogo antes/depois, sem sacrificar compatibilidade |
| F-11 | Analógico muito sensível em GoldenEye 007 | Ajustes de sensibilidade/zona morta em código; reteste | Ajustar sem alterar padrão original nem diagonais; preservar herança jogo/console/geral |
| F-12 | Salvamento rápido pelo menu Forja oculta controles; toques continuam funcionando e podem fazê-los reaparecer | Retorno de controles visíveis após salvamento rápido validado no Android 10 x86_64 sintético NES/SNES (50278094973); outros casos/reteste físico ainda abertos | Testar visíveis e intencionalmente ocultos: salvar rápido, carregar, cancelar, captura, sair do menu, repetir várias vezes; confirmar slot e imagem salvos, sem tocar para redesenhar |
| F-13 | Possível desaparecimento de saves, slots e configurações internas após limpar dados do APK (VN/RPGM, 1.0.7); outros motores não conferidos | Proteções de backup/restauração e fallback sintético aprovados em CI; roundtrip Long/StringSet (inclusive vazio) aprovado na instrumentação 50349122111; aviso de backup reforçado; causa física ainda desconhecida | Com jogos descartáveis, guardar dados externos verificados, limpar dados, reautorizar e buscar, recuperar saves/slots/miniaturas/configs/perfis/traduções; testar Ren’Py 7/8, RPGM e cartuchos. Nunca limpar dados reais para teste sem backup independente |
| F-14 | Interface/organização divergente do Hatchable e ferramentas sem integração funcional, relatadas em APKs iniciais | Revisão contínua; escopo exato das ferramentas não confirmado | Conferir cada ação disponível por motor, comparar organização aprovada, omitir ferramentas não suportadas, sem botões decorativos |

## Validação agrupada antes de autorizar novo APK

- [ ] Identidades de jogos: mesma ROM/pasta após mudança de URI, conteúdo diferente na mesma URI, versões distintas e arquivos movidos; não associar saves a outro jogo.
- [ ] Recuperação: backup atual, anterior e protegido; simular índice/blob danificado, pasta privada parcialmente ocupada, falta de espaço, saída/reinício normal e interrupção; verificar que não sobrescreve originais. Dados nunca copiados podem ser irrecuperáveis.
- [ ] Escaneamento e importação: testar ZIP/RAR4/RAR5/7z, senha, arquivos grandes, cancelamento, leitura no SD, duplicatas e busca minimizada. O proprietário não havia testado compactados no relato de 16/12; cobertura aqui é preventiva.
- [ ] Menus e slots: grade aprovada em todos os motores, slot rápido + seis slots, salvar/carregar/renomear/apagar com confirmação quando apropriado; controles, teclado, captura, áudio, reinício e velocidade somente quando realmente suportados.
- [ ] Controles físicos/virtuais: multitoque, joystick/direcional, perfis, mapeamentos, combos, botão Forja sempre disponível, Bluetooth/USB, paisagem.
- [ ] Metadados, tamanho e capas: casos com informações ausentes, nomes editados, três proporções, original preservada, imagens inválidas, reinstalação.
- [ ] Diagnóstico: copiar diagnóstico de falhas e desempenho, distinguir erros do app de falhas do aparelho.
- [ ] CI conjunta e testes físicos. Não declarar um defeito encerrado apenas por ter commit ou CI verde.

## Observações
- Toque fantasma relatado no Moto E7 é uma condição do aparelho, não um defeito confirmado do Forja.
- Desempenho do N64 não tem medições físicas de FPS registradas. Não inventar resultados.
- Ideias futuras ficam em PLANEJAMENTO_FUTURO.md; esta lista separa relatos concretos de testes preventivos.
- A cada relato novo, registrar sintoma, versão/aparelho/motor quando conhecidos, ação para reproduzir, evidência, correção e resultado de reteste. Atualizar o registro junto ao conjunto de correções, não a cada microcommit.
- APK pessoal permanece aguardando autorização após CI verde. Preservar visual, motores, assinatura e dados. Não alterar o Forja antigo.


## Revisão adicional — varredura e catálogo (17/12/2026)
- F-06: corrigido o descarte de entradas já contabilizadas quando o orçamento de descoberta chega exatamente a zero. O limite continua sendo aplicado às novas listagens; cancelamento e limites de profundidade/jogos permanecem. Falta teste integrado de limite, volume grande e SD.
- F-07: leitura do catálogo ROM rejeita UTF-8 malformado inclusive em comentários. Adicionados testes host para título/versão, chave sistema+SHA, duplicatas idênticas, conflitos, campos inválidos e catálogo ausente. Testes host adicionados; execução do parser e suíte host completa, CI Android e teste físico ainda precisam de evidência verificável. O catálogo real e as capas licenciadas não foram incorporados.
- Nenhum APK novo e nenhuma alteração na main. Commits intermediários usam [skip ci] para agrupar a próxima validação.

## Revisão adicional — tamanho e metadados de compactados
- F-08: tamanho de pasta PC validada nativamente não usa mais apenas a entrada quando o total é desconhecido. ROMs em pacote múltiplo mostram tamanho individual e tamanho do pacote separadamente; após extração, o tamanho da árvore identificada é registrado separadamente do espaço de extração. Estimativas de pacotes PC são rotuladas. A identidade e o tamanho do arquivo-fonte continuam inalterados.
- F-07: consulta ao catálogo ROM após extração usando SHA já verificado; edição manual de título/versão permanece prioritária. Nenhum catálogo comercial incluído. Testes de regressão adicionados. CI e dispositivo pendentes.

## Revisão adicional — menus nativos e slots
- F-14: conferida a grade compartilhada ForjaPanels 4x4 nos adaptadores Ren'Py 7/8, MV/MZ, RGSS e NES/SNES/N64. Tradução e teclado continuam ausentes nos consoles sem suporte; espaços não são botões. Mantida a posição do atalho de velocidade nos consoles. Nos motores PC, o atalho na mesma posição recebe o nome Desempenho, pois os callbacks existentes abrem ajustes de desempenho e não aplicam um multiplicador universal de tempo. Esta alteração de rótulo é uma decisão de implementação, não uma nova função de velocidade PC. Ajuste de acessibilidade para não anunciar duas vezes a mesma ação.
- Slots dos cartuchos: modo Carregar deixa slots vazios inativos e visualmente atenuados, mas mantém o slot disponível no modo Salvar. Não altera o formato do estado, identidade, miniatura ou nomes. Testes Android e físicos ainda pendentes.
- F-09/F-07: busca de capas locais passa a aceitar variações de caixa dos nomes convencionais, com limite de 4096 entradas e rejeição de ambiguidade no fallback; não inclui imagens externas nem prova que toda capa de jogo seja reconhecida.

## Revisão adicional — integridade de saves e recuperação
- F-13: gravação do cofre seleciona uma geração completa e verifica hashes inclusive de escopos ocupados; não gira índice inválido sobre a geração anterior. Se a recuperação encontrou fallback válido, republica o índice mesmo sem alterações; desativa limpeza de blobs quando há divergência/índice ilegível. Se nenhuma geração válida existir, recusa backup e conserva arquivos; não tenta reconstrução especulativa. Verificação completa de hashes pode aumentar duração do backup, a medir no Moto E7.
- Restauração verifica cancelamento e ocupação do destino imediatamente antes de publicar a cópia. Não mistura gerações. F-12/F-13: ponteiro de slot de cartucho rejeita dados extras e par incompleto; miniatura temporária redimensionada é liberada após gravação. Formato e identidade permanecem.
- Instrumentação adicionada para índice atual malformado, blob atual corrompido, republicação de fallback e bloqueio quando todas as gerações são inválidas. Testes Android ainda não executados; recuperação de dados reais não comprovada. Nenhum APK.

## Revisão adicional — apresentação de vídeo e diagnóstico N64
- F-10: JNI sinaliza buffer de vídeo efetivamente atualizado (mantém compatibilidade com array de dimensões de dois elementos). Java evita copiar pixels de quadros duplicados ou não lidos, mantendo apresentação, áudio e passos de emulação. Diagnóstico N64 inclui contagem de cópias e underruns de áudio no intervalo; não prova ganho físico. Teste N64Probe cobre leitura suprimida e retomada com flag. Host/CI/Android ainda pendentes.
- Novas ideias de saves importados e visibilidade da pasta raiz registradas no planejamento, sem implementação nesta atualização.

## Revisão adicional — ícones e preparação da validação
- F-14: componente compartilhado de opções secundárias com arte vetorial do menu, aplicado às configurações e ações de slots dos cartuchos. Ícones de categoria provisórios onde ainda não há arte específica. Não cobre ainda todos os submenus PC/WebView.
- Atualizada instrumentação que ainda esperava a grade antiga: posições, callbacks reais, espaços sem ação, rótulo PC, opções com ícones e recursos não vazios. Testes ainda não executados. Nenhum APK, main intacta.

## Validação final 1.0.8 pós-vistoria — 18/12/2026
- Código `e0d356714990fed3e4d52d4877f5ce366e6b19d0`: [CI Android 50349122111](https://github.com/MxlFall/Forja_Emulador/actions/runs/50349122111) e [quatro grupos 50349122087](https://github.com/MxlFall/Forja_Emulador/actions/runs/50349122087) verdes. F-12 e F-14: editor de layout aberto por ação acessível real nos testes NES/SNES; preservada verificação da abertura, do cancelamento do rascunho e dos controles após quick save. F-13: testes sintéticos do cofre, incluindo Long, StringSet vazio e não vazio, fallback e proteção contra geração inválida, aprovados. Nenhum encerramento de relato físico por estes resultados.
- Os checklists anteriores incluem critérios de teste em aparelho que a CI não substitui. Priorizar backup independente, dados descartáveis, atualização assinada, descoberta interna/SD e reteste dos relatos antes de considerar a 1.0.8 plenamente confirmada no Moto E7.

## 1.0.9 — Atalhos com estado único (19/12/2026)
- Regressão relatada: botões opostos multiplicavam atalhos e, nos cartuchos, o de mostrar sumia junto com o de ocultar. Implementada a unificação e a migração de perfis em todos os motores ativos (ver PROGRESSO.md). Validar fisicamente: adicionar somente um atalho, alternar duas vezes, reabrir editor, confirmar a posição e skin; abrir/fechar menu pelo mesmo botão; verificar áudio; em VN, iniciar/parar skip e observar interrupção automática. Repetir com perfil antigo contendo só ocultar, só mostrar e ambos, inclusive gamepad. Não considerar relato encerrado por teste sintético.

- CI 50449211149 interrompida na integridade de fontes originais (não no teste de atalho). Fontes fixadas restauradas e adaptação movida ao staging; não alterar os locks. Testes de instrumentação passam a injetar toques no mesmo controle físico de tela em NES/SNES/N64, sem depender somente de performClick. Ainda é necessária execução integrada e confirmação em aparelho.


## Migração controlada de visibilidade da pasta Forja — preparação
- A validação Android anterior ao código novo está verde em 50449861016 (4bb044f); não equivale a testar a migração.
- Testes host passaram: raiz e volume, conflito de duas pastas, marcador antes/depois, preservação de bytes de saves, reversão com save mais recente, preferências tipadas, layout/slots/capas da biblioteca, ROMs de um mesmo ZIP, edição de manifestos com recuperação, destino ocupado e origem divergente.
- Ensaio Android adicionado: reescrita de URI SAF com grant pai, origem externa inalterada, recusa de grant incorreto, membros de ZIP, configurações locais e registros de extrações. A execução ainda é pendente.
- Para concluir: executar uma troca real em fixture SAF, nos dois sentidos e em SD/interno; simular encerramento após cada fronteira de persistência; conferir jogos, configurações, traduções, saves, capas, extrações e perfis. Naquela revisão, a interface de renomear ainda estava desabilitada. Ver integração abaixo; não testar com dados reais antes da validação conjunta.


### Integração da migração — lote 1.0.9
- Interface e coordenador nativo conectados; recuperação antecipada na inicialização; publicação dos registros privados, preferências, perfis, identificadores, capas e biblioteca em fases recuperáveis; cópias públicas mantêm o nome do diretório original. O bridge normal fica bloqueado durante operação pendente.
- Teste Android do coordenador com backend de filesystem simula a interrupção entre rename e publicação, reabre o journal, confere saves e preferências e reverte visibilidade preservando o save novo. Ainda não executado no CI deste commit. Não confundir o backend de fixture com teste real de DocumentsUI/SAF em SD. Caso o provedor, permissões ou dados existentes não permitam confirmar identidade, a operação deve recusar ou permanecer em recuperação, nunca mesclar.


### Save rápido VN não localizado na pasta externa (1.0.8, 19/12)
- Confirmado por inspeção: slots rápidos Ren'Py entram na área privada e são espelhados no retorno ao launcher; arquivo .data e índice Confs/arquivos.json. Relato físico não permite afirmar se houve falha de cópia. Identidade PC incompleta e autorização também podem impedir o espelhamento.
- 1.0.9: recuperação/conferência do vínculo PC, indicação explícita de cópia verificada/índice localizado/vazia/indisponível, caminho, arquivo do slot rápido e ação manual de confirmação. Atualizar biblioteca não passa a carregar saves nem a declarar verificação integral. Teste em todos os cinco sistemas adicionado à instrumentação; validar Ren'Py 7/8 e RPGM nas famílias de motores reais e cartuchos no aparelho, retorno pelo menu, reinício, SD, e recuperação com fixture descartável. Evitar limpar dados reais até backup comprovar presença e integridade. CI anterior 50503494010 falhou em lint SAF; correção incluída no novo lote.


### Cópia durante o jogo e recuperação de sessão interrompida
- O lote 1.0.9 passa da cópia somente no retorno à execução em segundo plano com duas amostras estáveis e observação de escritas. O arquivo privado continua sendo a origem compatível com o motor. Não afirmar que todos os saves já estão externamente disponíveis antes da confirmação: os ticks são espaçados, o tempo de I/O depende do dispositivo, permissões e espaço. Registro privado permite retomar a cópia após fechamento anormal; não sobrevive a limpar dados do aplicativo.
- Validar com jogos descartáveis nos cinco sistemas: salvar e permanecer no jogo, observar a atualização externa, alterar controles, repetir, interromper o processo e reabrir; testar armazenamento cheio, permissão revogada, escrita concorrente e transição de raiz. Teste Android sintético incluído; não equivale a executar todos os jogos reais.


### Traduções alteradas na biblioteca, antes de abrir o jogo
- Corrigido o vínculo para extração e alterações de tradução VN/RPGM; guardar catálogo, patch, estado e histórico após uma edição/importação/restauração/toggle ou extração, mesmo sem abrir partida. No tradutor offline a conferência ocorre após fechar o painel. A falta de identidade/raiz deve deixar a edição privada disponível e a cópia não confirmada.
- Ensaio host de payload de ambas as plataformas aprovado. Instrumentação nova usa catálogo/ZIP/edições/histórico sintéticos, registro pendente e recuperação externa, verifica que os slots anteriores não mudam. Validar no Android, incluindo cancelar seletor, editar com armazenamento revogado, reabrir, trocar visibilidade da raiz e retomar rascunho offline. Não confundir teste do cofre com confirmação do fluxo de UI no aparelho.


### Validação Android 50508845395 — preferências persistidas
- Falha reproduzida na leitura do XML real do fixture: caminho não canônico da área privada fornecido pelo Android. A proteção contra links continua ativa. Resolução compartilhada da raiz confiável e teste de rejeição de link arbitrário, mais ensaio de cofre relativo à área privada real (chaves sintéticas únicas, não limpar dados).
- Smoke Ren'Py/RPG Maker passou; o Bloco 7 não chegou à conclusão verde. Reexecutar a instrumentação completa com revisão de tradução incluída. Após aprovação, encerrar o lote de código, salvo regressão nova, e entregar candidato pessoal mediante autorização.


### Validação dos lotes 127/128
- Android 52049498232 e VN 52049498268 verdes no commit 4b0c2af. Logs Android confirmam slots NES/SNES sem miniatura e preservação do índice danificado, cancelamento da seleção de slot PS1 preservando continuidade, reinício explícito/cancelamento/disco/cartão/slot rápido e reinstalação simulada. Aparelho físico pendente.

### Lote 129 — P1, botão Avançar VN/RPG Maker (relato 1.1.7–1.1.9)
- Reprodução: tocar Avançar, soltar, tocar novamente; deveria iniciar/parar avanço rápido. Na integração anterior, o Ren'Py recebia apenas dismiss/pulso Space e não apresentava o estado de skip; RGSS/MV/MZ não mantinham o avanço após soltar Z.
- Correção: Ren'Py 7/8 usa Skip() nativo somente na borda real de pressionamento, sem duplicar cliques nem reexecutar toques perdidos; a arte e estado acompanham o motor, que pode parar conforme as regras do jogo. Ao liberar a entrada (menu/foco/saída), solicita parar de modo idempotente. RPG Maker usa exclusivamente no botão Avançar padrão uma sequência contínua de Z (500 ms pressionado, 100 ms solto), alternada pelo próximo toque e cancelada por menu, pausa, perda de foco, cancelamento de toque, remapeamento e descarte. A propriedade da entrada automática é isolada do OK e da tecla Z manual; comandos personalizados não mudam. Nenhum motor novo, nenhum dado/configuração persistente novo.
- PASS local: teste periódico Ren'Py 7/8 (dois toques, estado real, nenhuma repetição indevida, recuperação de journal, parada explícita/nativa, slots e RAM); Java RPG Maker RGSS/MV/MZ (início/parada, repetição, toque no intervalo, cancelamento, entrada manual independente, scheduler indisponível e callback obsoleto); âncoras de staging do overlay compartilhado/retro, RGSS e MV/MZ verificadas. Testes simulam callbacks/teclas; não são prova física do diálogo.
- Pendente: CI integrada e teste em cada motor no Android (toque, ícone e parada imediata, reabertura, menus, OK). RPG Maker não tem uma API universal de skip de diálogo: Z pode confirmar outras ações/escolhas durante a repetição conforme o jogo; o usuário deve interromper quando necessário. Ren'Py respeita as preferências/restrições nativas de skip. Não publicar APK/release nem mesclar main.

### Bloco 130 — revisão agrupada das ações da sessão VN/RPG Maker
- Lote 129: preparação VN 52052016858 aprovada. Android 52052016974 interrompido no preflight pela proteção contra disparo duplo ao soltar controle (performClick). O callback original não deve ser reexecutado: a liberação agora envia apenas feedback de acessibilidade, preservando a propriedade de teclas e o teste de preflight (não enfraquecido).
- **P1 — Carregar estado na biblioteca:** o launcher encaminhava VN/RPGM para slots demonstrativos. A ação usa o mesmo lançamento autorizado que Continuar, com modo inicial restrito, validado no Intent. Ren'Py 7/8 abre a lista nativa em modo carregar após estado real; RGSS abre a lista de cópias verificadas em modo recuperar (não carrega save diretamente no VM; mantém o procedimento existente de recuperação separada); MV/MZ espera o bridge de slots e a primeira restauração de continuidade antes de abrir a lista nativa. Não cria saves ao listar/cancelar; nenhum motor novo.
- **P1 — Reiniciar:** a ação da biblioteca antes se confundia com Continuar. Encaminha agora à confirmação nativa existente em cada motor; o usuário ainda confirma explicitamente após iniciar o runtime. Cancelar deixa a sessão em curso, preservando saves/slots. Sem novo formato de save. A repetição de Intent após um reinício RPGM não reapresenta o modo inicial; erro ao preparar o reinício informa e não fecha o jogo. MV/MZ espera o motor, respeita cancelamento e possui timeout; não considera bridge ausente um reinício bem-sucedido.
- **Verificação local:** teste ponta a ponta do roteamento JS dos dois motores (Continuar/Carregar/Reiniciar, cancelamento, resposta obsoleta, pedido duplicado, compactado, nenhuma queda para slot de demonstração); testes retro dos sete consoles, estabilidade, busca, refresh, RPGM, checkpoint MV/MZ, Ren'Py periódico e lógica de Avançar. Âncoras efetivas de staging Java verificadas no overlay comum/retro, VN, RGSS e MV/MZ; parse Java aprovado. Preflight completo/CI Android e VN pendentes, não confundir com execução física do painel ou confirmação.
- **Execução por blocos completos:** agrupar correções relacionadas e seus testes (fluxos de sessão e controles, dados existentes, desempenho e estabilidade, regressão final). Evitar commits e builds separados por ajuste trivial; rodar CI integrada uma vez por bloco após testes locais. Guardar todas as falhas identificadas, sem publicar APK candidato até fechar P0/P1 de código e CI. As demais opções e medições físicas seguem em aberto; nenhum APK/release publicado.
