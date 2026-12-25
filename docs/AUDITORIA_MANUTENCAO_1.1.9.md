# Auditoria de manutenção — possível versão 1.1.9

## 1. Escopo e base auditada

- Repositório: `MxlFall/Forja_Emulador`.
- Base estática auditada: commit `af7f8b19c488474326840b117b1607efc315c73d` (`af7f8b1`), na branch `main`.
- Versão da base: `1.1.8`, `versionCode 19` (`app/build.gradle:18-19`).
- Objetivo: identificar problemas pequenos ou médios que possam ser corrigidos sem alterar a arquitetura, antes de uma possível versão intermediária `1.1.9`.
- Esta entrega é **somente auditoria e planejamento**. Nenhum código do aplicativo foi alterado, nenhum PR foi criado para esta auditoria e nenhuma correção foi implementada.

A base atual deve ser tratada como referência de estabilidade. Os achados abaixo são recomendações para revisão, não autorizações para modificar o aplicativo.

## 2. Método e limites da auditoria

A revisão foi estática e percorreu descoberta e reconhecimento de jogos, identidade persistente, cofres de dados (vaults), saves, slots, configurações, controles, traduções, capas, compactados, interface, catálogo de consoles e adaptadores dos motores atuais. Também foi executado um caso de teste Node isolado do trecho de reconciliação de duplicatas de `forja-start.js`.

Limitações importantes:

- Não houve teste físico em dois aparelhos, SAF real, gamepads, toque, BIOS, N64 ou PS1.
- Não foi feito teste de campo com bibliotecas reais de grande porte.
- Os resultados de CI e os documentos históricos não comprovam a validação em dispositivo.
- Quando uma conclusão depende de uma condição incomum ou da alcançabilidade de uma tela, ela é marcada como condicional; não foi transformada em bug confirmado sem evidência.
- Não foram adicionados consoles nem proposta de reintrodução de busca online de capas ou metadados.

## 3. Resumo executivo

| Severidade | Quantidade | Significado nesta auditoria |
|---|---:|---|
| 🔴 Crítico | 2 | Pode perder metadados ou associações locais, ou direcionar uma edição a um vault errado em condições específicas. |
| 🟡 Importante | 9 | Funciona em parte, mas gera comportamento inesperado, confusão ou limitação relevante para a migração. |
| 🟢 Melhoria | 4 | Pode esperar pela reorganização futura ou por medições adicionais. |

**Recomendação geral:** não liberar uma 1.1.9 que mantenha a reconciliação automática de duplicatas e a resolução ambígua de identidade sem correções ou bloqueios de segurança. Os demais itens importantes podem ser priorizados pelo impacto no cenário de cópia entre aparelhos. Itens 🟢 devem ficar para a reorganização futura, exceto ajustes de documentação de baixo risco.

## 4. Cenário obrigatório: celular antigo para novo aparelho

O cenário foi dividido entre cópia do **vault completo** e cópia de **pastas soltas**. Essa distinção é essencial para não afirmar que todo o cenário está quebrado.

| Cenário | Comportamento encontrado | Avaliação |
|---|---|---|
| Vault completo copiado, incluindo `Confs/identidade.json`, hash, `persistentId` e manifestos; mesmo conteúdo e rescaneamento | Há fluxo de vínculo e restauração para saves, slots, configurações, controles, traduções e capas. A identidade persistente procura preservar a associação mesmo com mudança de localização. | Comportamento previsto no código; ainda requer teste em dois aparelhos reais. |
| Jogo renomeado ou movido, com mesmo conteúdo e identidade válida | A identidade por hash e `persistentId` pode preservar a associação após rescaneamento; a classificação por extensão/pasta pode impedir a descoberta quando não há pista suficiente. | Depende de F06; teste físico pendente. |
| Somente `Saves`, `Slots`, `Controles`, `Traduções` ou `Capas` copiados soltos | Não há importação automática geral dessas pastas soltas. Importação manual existe, mas com caminhos e limites específicos. | 🟡 Importante: o usuário precisa saber que a cópia parcial não será reconhecida automaticamente. |
| Saves nativos aninhados, como `Saves/RenPy7`, `Saves/RenPy8`, `Saves/RPG Maker` ou `Saves/Retro` | Os importadores de arquivos soltos examinam somente as entradas imediatas de `Saves` e `Slots` e não fazem uma varredura recursiva completa. A migração de legado tem regras próprias e não garante a importação de qualquer save solto. | 🟡 Importante para importação parcial; o vault completo continua sendo o caminho principal. |
| Destino já contém dados privados ou preferências | A restauração preserva o destino ocupado e as chaves locais existentes; não há um fluxo explícito para escolher qual cópia usar em conflito. | 🟡 Importante: evita sobrescrita, mas pode fazer a cópia antiga não ser utilizada automaticamente. |
| ZIP de tradução copiado para instalação limpa | A importação exige um catálogo disponível; normalmente `catalog.json` para VN, ou catálogo clássico preparado a partir de `rgss-catalog.hex`. Sem catálogo, o ZIP não é importado isoladamente. | 🟡 Importante para migração de traduções. |

**Conclusão do cenário:** copiar o vault completo é o caminho suportado pelo desenho atual. Copiar apenas pastas de dados soltas não deve ser prometido como reconhecimento automático. Em conflitos, o comportamento atual favorece a preservação dos dados locais, mas não oferece uma experiência explícita de resolução.

## 5. Achados detalhados

### F01 — 🔴 Reconciliação de duplicatas pode perder dados locais

- **Localização:** `app/src/main/assets/forja-start.js:2393-2442`, especialmente a chave `g.system+':'+g.sha106` em `:2415` e a remoção da duplicata em `:2437`.
- **Evidência:** a reconciliação preserva apenas `favorite`, `last`, nome personalizado, `cover` legado e aliases. Não migra `playCount`, slots, mapeamentos/preferências, `V4.configs`, perfis, cheats, `F11.nativeRefs`, traduções do editor ou `coverRecords38` indexado por ID.
- **Causa provável:** a identidade de reconciliação usa somente sistema+SHA e a mesclagem foi implementada como combinação de campos visuais, não como migração completa do registro.
- **Evidência executada:** um caso de teste Node com dois registros com o mesmo `system` e `sha106` removeu a duplicata, mas manteve `primary.playCount = 1` enquanto a duplicata tinha `99`; `last` foi atualizado e `cover` foi copiado somente do campo legado.
- **Impacto:** os arquivos externos não são apagados por essa função, mas histórico e associações locais podem ficar órfãos ou perder valores.
- **Dificuldade estimada:** média; exige política de conflito e migração de todos os campos relacionados, não apenas `playCount`.
- **Risco de corrigir agora:** alto se a correção apenas copiar campos isoladamente; pode criar associações erradas entre vaults.
- **Recomendação:** **corrigir antes da 1.1.9 ou desativar a reconciliação automática até que a migração completa e os testes de conflito sejam feitos.** Não liberar o comportamento atual como solução definitiva.

### F02 — 🔴 Identidade persistente ambígua pode direcionar tradução ao vault errado

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/ForjaFolders.java:1528-1562` (`persistentOwnerIdentity106`), `:1683-1707` (`persistentOwner106`) e uso na tradução em `:4177-4190`; editor privado em `:4119-4155` (`TextMirror109`).
- **Evidência:** `persistentOwnerIdentity106` retorna o **primeiro** proprietário cujo `persistentId` coincide, sem exigir unicidade e sem comparar o hash do conteúdo. O caminho de tradução usa esse proprietário para escolher o diretório. `TextMirror109` pode deixar o editor privado utilizável mesmo quando a resolução do vault falha.
- **Condição necessária:** dois vaults copiados com o mesmo `persistentId` e proprietários distintos; a tradução pode escolher ou editar o catálogo errado. Esse cenário é um risco estático condicional, não um defeito reproduzido em aparelho.
- **Proteção existente:** o lançamento em `GameVault106.java:86-92` lança `Identidade ambígua` em casos de correspondência múltipla. Essa proteção não deve ser removida; o ponto é que o caminho de tradução precisa aplicar uma regra equivalente antes de escolher o diretório.
- **Causa provável:** a resolução do proprietário usa o primeiro item que satisfaz a condição, sem transformar ambiguidade em erro.
- **Dificuldade estimada:** média.
- **Risco de corrigir agora:** médio; exigir unicidade pode bloquear migrações legítimas se o hash e os aliases não forem tratados corretamente.
- **Recomendação:** **corrigir antes da 1.1.9:** exigir vínculo único e confirmação por hash, ou bloquear explicitamente a tradução ambígua. Não contornar a proteção do inicializador.

### F03 — 🟡 Cópia parcial entre aparelhos não é reconhecida automaticamente

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/LibraryData109.java:44-78`; `PcSaveImport109.java:45-61`; `runtime/retro/java/com/mxlfall/forja/PortableState109.java:38-76`; `GameVault106.java:458-486`.
- **Evidência:** `LibraryData109` examina entradas diretas de `Capas`, `Saves` e `Slots`; `PcSaveImport109.list` lista somente `Saves` e `Slots` diretamente sob o vault, com limite de 2.048 entradas visitadas e 256 resultados; `PortableState109` também procura somente os dois diretórios imediatos. A migração de legado em `GameVault106` tem regras específicas e não garante a importação de todos os saves PC soltos.
- **Causa provável:** os importadores foram projetados para arquivos soltos selecionados manualmente, não para uma varredura recursiva de todas as gerações nativas.
- **Impacto:** copiar somente pastas de dados pode exigir ação manual e não recuperar todos os saves nativos aninhados.
- **Dificuldade estimada:** média/alta para recursão e associação por motor; não é um patch trivial.
- **Risco de corrigir agora:** médio/alto, porque recursão pode importar arquivos estrangeiros ou duplicados.
- **Recomendação:** **documentar o requisito do vault completo na 1.1.9 e deixar a importação parcial recursiva para a versão futura**, com casos de teste por motor antes de qualquer implementação.

### F04 — 🟡 Restauração preserva dados locais e ignora cópias em escopos ocupados

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/GameVault106.java:217-263` e `:338-388`.
- **Evidência:** `occupied108` considera um escopo ocupado quando existe e tem entradas; `restoreScope108` retorna imediatamente se o destino estiver ocupado. Na restauração de preferências, `if(p.contains(k)...) continue;` faz valores locais existentes prevalecerem sobre os copiados.
- **Causa provável:** política de não sobrescrita para evitar perda de dados, sem uma interface de conflito.
- **Impacto:** no cenário de cópia, dados do aparelho antigo podem não ser utilizados automaticamente quando o novo já tem dados.
- **Dificuldade estimada:** média.
- **Risco de corrigir agora:** alto se a correção virar sobrescrita silenciosa; pode perder saves ou configurações novas.
- **Recomendação:** **priorizar na 1.1.9:** adicionar fluxo explícito de conflito, com backup e escolha do usuário; não sobrescrever silenciosamente. Se o fluxo não couber na versão, documentar a limitação e adiar a implementação.

### F05 — 🟡 Busca online de capas ainda existe, contrariando a diretriz local

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/ConsoleArt109.java:14-83`; chamada em `ForjaFolders.java:3721-3734`; interface e requisições em `app/src/main/assets/forja-start.js:2574-2600`.
- **Evidência:** `ConsoleArt109.preview` constrói URLs remotas e baixa imagens com `HttpURLConnection` quando `online` é true. A interface oferece “Buscar ao exibir” e “Buscar capas ausentes” e informa que o GitHub recebe o pedido pelo título público.
- **Causa provável:** caminho remoto legado não foi removido quando a busca online de capas/metadados foi abandonada.
- **Impacto:** viola a diretriz de sistema local, consome dados e expõe título público a requisições externas.
- **Dificuldade estimada:** média, porque há interface, preferências, cache e chamada JavaScript/nativa.
- **Risco de corrigir agora:** médio; remover apenas a interface pode deixar código morto e preferências confusas.
- **Recomendação:** **corrigir na 1.1.9:** desabilitar ou remover o caminho online e a interface correspondente, preservando `ConsoleArt109.adjacent()` e os catálogos locais. Não reintroduzir busca online.

### F06 — 🟡 Classificação por extensão/pasta pode ocorrer antes do reconhecimento por conteúdo

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/LocalGameDiscovery121.java:204-252`; consulta posterior ao catálogo em `ForjaFolders.java:1760`.
- **Evidência:** `classify` depende principalmente de extensão e indicações de pasta. A verificação de conteúdo PS1 é limitada a `bin`/`iso`/`img` nos deslocamentos `32768`, `37648` e `37656`; `bin` sem sistema preferido pode ser rejeitado. O `RomCatalog108` é consultado depois que o sistema já foi classificado.
- **Causa provável:** descoberta otimizada por extensão antes de uma alternativa completa por conteúdo.
- **Impacto:** renomear a pasta mantendo extensões pode funcionar por hash/persistent ID; extensão desconhecida ou renomeada, ou arquivo movido sem indicação, pode não ser descoberto mesmo com hash conhecido.
- **Dificuldade estimada:** média/alta; exige medir falsos positivos e custo de varredura.
- **Risco de corrigir agora:** alto se a classificação por conteúdo for ampliada sem limites.
- **Recomendação:** **deixar para a reorganização futura**, salvo uma alternativa limitada e bem testada. Não fazer uma mudança arquitetural na 1.1.9.

### F07 — 🟡 Alternativa de nomes pode publicar títulos genéricos como `Version`

- **Localização:** `app/src/main/assets/forja-start.js:1842-1847` e `:2133-2168`; alternativa de pasta em `ForjaFolders.java:1721`.
- **Evidência:** `validTitle118` rejeita metadados internos genéricos, mas as alternativas `group.name`, nome do arquivo e nome da pasta não passam pela mesma validação em todos os caminhos. `VnLaunchSource.genericTitle()` e `RpgMetadata.clean()` protegem metadados internos, não a alternativa de pasta ou arquivo.
- **Causa provável:** validação aplicada ao metadado nativo, mas não ao nome alternativo usado na criação do registro.
- **Impacto:** a biblioteca pode exibir `Version`, `Game` ou outro nome genérico no lugar de um título útil.
- **Dificuldade estimada:** baixa/média.
- **Risco de corrigir agora:** baixo/médio; é necessário preservar títulos legítimos e nomes personalizados.
- **Recomendação:** **corrigir na 1.1.9:** aplicar a mesma política de título seguro à alternativa e escolher um nome alternativo consistente, sem sobrescrever edição manual.

### F08 — 🟢 Metadados internos incompletos para VN compilado e PS1

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/VnLaunchSource.java:88-140`; `Cartridge105.java:106-112`; `ForjaFolders.java:1721-1746`.
- **Evidência:** `VnLaunchSource.metadata()` lê somente fontes `.rpy`; não lê `.rpyc`. VN distribuído somente compilado pode perder título/versão internos e cair no nome da pasta. `Cartridge105.disc()` retorna título vazio e linhas `TITLE` do CUE são ignoradas; não há metadados PS1 equivalentes em `localGroup121`.
- **Causa provável:** decisão de não desserializar RPYC e ausência de metadados PS1.
- **Impacto:** títulos genéricos ou nomes de arquivo na biblioteca; não é perda de save.
- **Dificuldade estimada:** média/alta para VN compilado; média para PS1.
- **Risco de corrigir agora:** alto se houver desserialização sem casos de teste reais; pode quebrar compatibilidade.
- **Recomendação:** **deixar para a versão futura.** Não desserializar RPYC nem inventar metadados na 1.1.9.

### F09 — 🟡 PS1 CUE com faixas AUDIO é rejeitado

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/Cartridge105.java:56-75`; limitação documentada em `runtime/retro/README.md:32`.
- **Evidência:** a regex de `FILE` aceita somente `BINARY`; faixas devem terminar em `.bin`, `.img` ou `.iso`. Linhas não permitidas resultam em `CUE incompatível. Use faixas BINARY.` Discos CUE comuns com `FILE ... AUDIO` e faixas de áudio são recusados.
- **Causa provável:** leitor restrito para não processar faixas não suportadas pelo motor.
- **Impacto:** impede uso de discos válidos com áudio; não ocorre em todos os jogos PS1.
- **Dificuldade estimada:** média, porque exige casos de teste CUE e validação do motor.
- **Risco de corrigir agora:** médio/alto; aceitar a linha sem tratar a faixa pode quebrar a leitura do disco.
- **Recomendação:** **avaliar para a 1.1.9 somente com casos de teste e teste do motor; caso contrário, deixar para a reorganização futura.** Não remover a rejeição de segurança.

### F10 — 🟡 Capas copiadas com nomes não canônicos não são lidas pelo vault

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/LocalGameCover.java:11-39`; `ForjaFolders.java:384-399` e `:3769-3807`; `LibraryData109.java:61-75`; importador em `app/src/main/assets/forja-start.js:1600-1602`.
- **Evidência:** `LocalGameCover` aceita nomes automáticos `cover`, `capa`, `poster`, `folder` e `boxart` na raiz do jogo. Os leitores do vault e o importador aceitam somente nomes canônicos `capa`, `1x1`, `3x4`, `4x3` com `png|jpe?g|webp`.
- **Causa provável:** dois conjuntos de convenções de nomes não foram unificados.
- **Impacto:** nomes canônicos copiados funcionam; um vault contendo somente `cover.png`, `poster.jpg` ou `boxart.webp` não é reconhecido pelo leitor do vault.
- **Dificuldade estimada:** baixa/média.
- **Risco de corrigir agora:** baixo/médio; unificar nomes pode alterar precedência entre capas existentes.
- **Recomendação:** **corrigir na 1.1.9 ou documentar explicitamente a convenção:** unificar nomes ou fornecer importação manual clara, preservando a precedência atual.

### F11 — 🟢 Formatos de capa restritos

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/LocalGameCover.java:11` e `:135-151`; `app/src/main/assets/forja-start.js:313` e `:1600-1602`.
- **Evidência:** PNG, JPEG e WebP são aceitos nesses caminhos; BMP, GIF e AVIF não são aceitos. `coverValid` também limita URLs de dados a `image/(jpeg|png|webp)` e comprimento `<450000`.
- **Causa provável:** escolha de formatos compatíveis com decodificação, cache e tamanho da biblioteca.
- **Impacto:** arquivos em outros formatos não aparecem ou não são importados automaticamente.
- **Dificuldade estimada:** média.
- **Risco de corrigir agora:** médio; decodificadores e limites de memória precisam de testes.
- **Recomendação:** **deixar para a versão futura.** A diretriz local não exige esses formatos adicionalmente.

### F12 — 🟡 Importação de tradução copiada exige catálogo disponível

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/ForjaTranslations.java:59-97`, `:122-149` e `:220-270`.
- **Evidência:** `importZip` executa `catalog(dir)` antes de ler o ZIP; `readCatalog()` exige um catálogo disponível; para VN, normalmente `catalog.json`, e para o formato clássico pode prepará-lo a partir de `rgss-catalog.hex`. Sem catálogo, lança `Extraia os textos do jogo antes de exportar.`
- **Causa provável:** o ZIP é validado contra o catálogo do jogo, não carrega um catálogo autônomo.
- **Impacto:** um ZIP de tradução copiado de outro aparelho não é importado isoladamente em instalação limpa sem o catálogo correspondente; é necessário preparar os textos originais primeiro. Conflitos com traduções existentes são preservados.
- **Dificuldade estimada:** média.
- **Risco de corrigir agora:** médio; aceitar catálogo do ZIP sem validação pode permitir pacotes incompatíveis.
- **Recomendação:** **documentar o preparo na 1.1.9 e deixar um fluxo automático seguro para a versão futura**; não relaxar a validação do catálogo.

### F13 — 🟡 Catálogo expõe consoles sem motor, enquanto o inicializador os rejeita

- **Localização:** catálogo em `app/src/main/assets/forja-start.js:239-241`; rejeição em `:4630-4635`; RPG Maker em `app/src/main/java/com/mxlfall/forjaemulador/RpgLaunchSource113.java:8-13`.
- **Evidência:** o catálogo lista muitos sistemas/cores, incluindo 3DO, 3DS, Arcade, Atari, PSP, PS2 e outros. `startGame()` rejeita sistemas fora de VN/RPG Maker/Android e dos sete carts com `Este console ainda não possui motor integrado.` `RpgLaunchSource113` também declara explicitamente que RPG Maker 2000/2003 está reconhecido, mas sem motor de execução.
- **Causa provável:** catálogo de referência mais amplo que os motores atualmente integrados.
- **Impacto:** confusão sobre o que pode ser executado; não é uma falha confirmada.
- **Dificuldade estimada:** baixa/média para rotulagem ou ocultação, sem adicionar consoles.
- **Risco de corrigir agora:** baixo se for apenas apresentação; médio se ocultar registros existentes sem migração.
- **Recomendação:** **corrigir na 1.1.9:** marcar como indisponível ou ocultar da experiência atual, **sem adicionar consoles** e sem apagar registros do usuário.

### F14 — 🟢 Ambiguidade de nomes com variantes de maiúsculas em `PcGameValidator.child()`

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/PcGameValidator.java:20-28` (método `child`); contraste com `LocalGameCover.CoverNames` em `app/src/main/java/com/mxlfall/forjaemulador/LocalGameCover.java:68-85`.
- **Evidência:** `PcGameValidator.child()` tenta nome exato e depois retorna o primeiro arquivo que satisfaz a comparação sem distinção de maiúsculas e minúsculas em `folder.list()`; não detecta duplicatas ambíguas como `Game.ini` e `game.ini`. `LocalGameCover.CoverNames` rejeita variantes ambíguas.
- **Causa provável:** implementação mais antiga e menos restritiva.
- **Impacto:** pode escolher arbitrariamente um arquivo em bibliotecas com variantes de maiúsculas/minúsculas; não confirmado em jogos reais.
- **Dificuldade estimada:** baixa.
- **Risco de corrigir agora:** baixo/médio; rejeitar ambiguidade pode quebrar jogos legados com nomes duplicados.
- **Recomendação:** **deixar para a versão futura**, salvo evidência de ocorrência real.

### F15 — 🟢 Limite de 6.000 entradas no diretório de dados do vault

- **Localização:** `app/src/main/java/com/mxlfall/forjaemulador/GameVault106.java:61-63` e `ForjaFolders.java:1535-1536`.
- **Evidência:** o código rejeita quando `listFiles()` retorna mais de 6.000 entradas no diretório de dados; a construção/leitura do vínculo falha nesse caso. O contador inclui arquivos e subpastas, não somente diretórios.
- **Causa provável:** limite de segurança para evitar varreduras excessivas.
- **Impacto:** um diretório de dados com mais de 6.000 entradas pode falhar na construção ou leitura dos vínculos.
- **Dificuldade estimada:** média/alta para paginação e limites.
- **Risco de corrigir agora:** médio; remover o limite sem paginação pode degradar o dispositivo.
- **Recomendação:** **deixar para a versão futura/escalabilidade**, sem evidência de biblioteca real afetada na 1.1.9.

## 6. Áreas auditadas sem achado crítico confirmado

### 6.1 Controles, perfis e organização

- A criação, duplicação, renomeação, aplicação e ordenação de perfis existe no `forja-start.js` (camadas de perfis), com rascunho separado do layout ativo.
- O vault possui escopo `profiles` e espelho de controles em `GameVault106.java:131-147`, `:287-328` e `:575-581`.
- Existe multiplicação estrutural de escopos de controles por motor/plataforma em `GameVault106.java:139-141` e `RootMigration109.java:103-131`. Isso **pode ser intencional para compatibilidade**; sem medição de tamanho e uso real, não foi classificado como desperdício confirmado.
- Recomenda-se medir arquivos duplicados e espaço ocupado antes de qualquer limpeza na reorganização futura. Não apagar preferências ou perfis por suposição.

### 6.2 Interface e ferramentas

- As camadas V44/V45 removem, redirecionam ou desabilitam muitas opções de referência/demonstração; elas não devem ser reportadas individualmente como “sem função” sem análise de alcançabilidade.
- O catálogo de consoles sem motor é um achado de apresentação (F13), não prova de falha.
- Menus legados de `coreList()` e `mapping()` não foram tratados como bugs atuais sem provar que ainda são alcançáveis; camadas posteriores redirecionam ou substituem esses caminhos.
- Teste visual em aparelho continua necessário para menus confusos, inconsistências entre telas e opções desabilitadas.

### 6.3 Jogos compactados

- A descoberta de ROM direta rejeita compactados em `LocalGameDiscovery121.java:234-243`; o reconhecimento como referência e a extração formam um fluxo separado em `forja-start.js:2089-2136` e `ForjaFolders.java:3040-3218`.
- Esse fluxo preserva os originais, usa área temporária, hash da árvore e verificação de origem. Não foi confirmada perda de dados nos compactados durante esta auditoria.
- `docs/COMPACTADOS.md` é histórico e contém estados antigos ou contraditórios sobre RAR5 e motores; não deve ser usado sozinho como evidência do comportamento atual.
- O código atual possui caminhos específicos para RAR5 e senhas. As pendências de variantes, testes com arquivos reais e SAF físico devem ser mantidas como limitações de validação, não como afirmação de que todos esses formatos estão indisponíveis.
- Recomenda-se manter a extração manual como caminho seguro e validar arquivos reais antes de ampliar formatos.

### 6.4 Motores e consoles atuais

- Há proteções explícitas para N64 indisponível e para consoles sem motor; esses mecanismos são proteções, não bugs.
- O checkpoint/flush de `runtime/retro/java/com/mxlfall/forja/RetroSession.java` possui proteções de prontidão e `allowResume`; a hipótese de falha por checkpoint com `saves == null` foi rejeitada.
- Não foram confirmadas falhas de N64/PS1, joystick, menu ou salvamento rápido; esses cenários ainda exigem teste em dispositivo e ficam como pendências de validação, não como defeitos comprovados.

### 6.5 Localização e associação de traduções

- `ForjaTranslations.directory` organiza os dados em `translation-data/<sistema>/<digest(sistema+"\n"+uri)>` (`ForjaTranslations.java:18-21`), asociando o catálogo ao jogo pela identidade da origem.
- Os artefatos incluem `catalog.json`, `patch.json`, `enabled`, `manifesto.json`, `textos_*.json` e `import-report.json`. A importação valida o manifesto, o catálogo e os identificadores e o campo `source` antes de aplicar as atualizações (`ForjaTranslations.java:220-270`).
- A cópia entre aparelhos depende da resolução correta dessa identidade; F02 e F12 são, portanto, relevantes para o cenário obrigatório.

## 7. Proteções que devem ser preservadas

1. **Identidade por conteúdo e persistente:** hash SHA-256, `persistentId`, aliases e manifestos evitam dependência exclusiva no nome da pasta.
2. **Vault e backup:** manifestos, gerações anteriores, área temporária e publicação atômica reduzem perda durante migração/restauração.
3. **Não sobrescrita:** restauração de escopos ocupados e preferências existentes preserva dados locais; qualquer mudança deve manter esse princípio.
4. **Traduções:** o ZIP de tradução importado contém somente dados, com validação de catálogo, tokens, tamanhos e preservação de conflitos.
5. **Capas locais:** `ConsoleArt109.adjacent()`, nomes locais e catálogos locais são a base segura; a busca remota deve ser removida ou desabilitada, não a base local.
6. **Compactados:** originais são preservados e extração usa área temporária/verificação; não alterar isso na 1.1.9 sem testes.
7. **Mecanismos de segurança:** `GameVault106` bloqueia identidades ambíguas e conflitos de versão; correções não devem contornar essas proteções. A reconciliação de F01 é limitada ao mesmo sistema+SHA; versões diferentes exigem validação específica e não devem ser mescladas automaticamente.

## 8. Plano recomendado para a 1.1.9

### Prioridade 0 — bloqueadores de dados/identidade

1. Corrigir ou desativar temporariamente `reconcileLibrary109()` até migrar todos os dados associados e testar conflitos.
2. Exigir unicidade e confirmação por hash na resolução de proprietário usada pela tradução; bloquear ambiguidade em vez de escolher o primeiro vault.

### Prioridade 1 — migração e experiência do usuário

3. Documentar claramente que a cópia completa do vault é o caminho suportado e que pastas soltas/parciais exigem importação manual.
4. Adicionar ou planejar fluxo explícito de conflito para escopos ocupados, sem sobrescrita silenciosa.
5. Unificar ou documentar nomes de capas e o preparo do catálogo para importação de traduções.
6. Remover ou desabilitar a busca online de capas e sua interface, mantendo somente o sistema local.
7. Aplicar `validTitle118` à alternativa de nomes e marcar consoles sem motor como indisponíveis, sem adicionar novos consoles.

### Prioridade 2 — versão futura

8. Classificação por conteúdo mais ampla, metadados de VN compilado/PS1, CUE com áudio, formatos adicionais de capa, ambiguidade de maiúsculas/minúsculas e limite de 6.000 entradas.
9. Medição de duplicação de controles e limpeza somente com evidência de espaço/uso.
10. Testes físicos obrigatórios antes de aprovar a 1.1.9: migração real entre dois aparelhos, SAF, saves/slots, controles, traduções, capas, compactados e motores atuais.

## 9. Critérios de aceite sugeridos para uma futura 1.1.9

- Nenhum registro duplicado perde `playCount`, slots, configurações, controles, cheats, traduções ou capas durante reconciliação.
- Dois vaults com o mesmo `persistentId` não são resolvidos pelo primeiro proprietário correspondente; ambiguidade é bloqueada ou confirmada por hash.
- O cenário antigo→novo aparelho distingue vault completo de cópia parcial e apresenta conflito sem apagar dados locais.
- Jogos renomeados ou movidos devem preservar a associação quando conteúdo e identidade persistente são válidos; versões diferentes não devem ser mescladas silenciosamente.
- Capas e metadados devem ser locais; não deve haver requisição remota na interface ou no código nativo.
- Nomes genéricos como `Version` não devem ser publicados como título quando existe alternativa segura.
- Consoles sem motor devem ser apresentados como indisponíveis, sem promessa de execução.
- Testes em aparelho devem cobrir saves, slots, configurações, controles, traduções, capas e compactados.

## 10. Conclusão

A base `1.1.8` possui proteções importantes de identidade, backup e preservação de dados, mas há **dois achados críticos**: F01 foi reproduzido em caso de teste e F02 é um risco condicional estático que merece bloqueio antes de uma 1.1.9. Os problemas de migração parcial, conflitos de restauração, capas online, nomes genéricos e consoles sem motor são importantes e podem ser tratados com mudanças localizadas ou documentação precisa.

**Nenhuma implementação foi feita para esta auditoria.** O próximo passo é a revisão humana deste relatório; correções somente após aprovação e plano de testes. O relatório permanece na área de trabalho local, sem commit ou push.
