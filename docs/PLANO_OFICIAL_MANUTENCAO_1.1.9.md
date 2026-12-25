# Plano Oficial da Manutenção 1.1.9

> **Natureza deste documento:** planejamento e sequência de trabalho; nenhuma correção foi implementada. A fonte é `docs/AUDITORIA_MANUTENCAO_1.1.9.md`, que permanece inalterada. A base auditada é a versão 1.1.8, `versionCode 19`, no commit `af7f8b1`.
>
> **Escopo:** somente arquivos de workflow, documentação e configurações de CI quando houver necessidade posterior. Este plano não altera código do aplicativo e não autoriza commit, push ou PR.

## 1. Resumo executivo

A auditoria encontrou **15 achados: 2 críticos (🔴), 9 importantes (🟡) e 4 melhorias (🟢)**. Os dois primeiros devem ser tratados como bloqueios de segurança antes de uma eventual 1.1.9: ou são corrigidos com testes, ou o comportamento perigoso deve permanecer desativado/bloqueado.

A ordem abaixo não segue apenas a severidade. Ela começa pela contenção de perda de dados e pela identidade, passa pela migração entre aparelhos, preserva o sistema local de capas e só depois trata apresentação e compatibilidade de motores. Itens estruturais ficam explicitamente fora da 1.1.9.

### 1.1. Os 15 achados

| ID | Achado e localização principal | Severidade | Impacto para o usuário | Dificuldade técnica | Risco da correção | Dependências |
|---|---|---|---|---|---|---|
| **F01** | **Reconciliação de duplicatas pode perder dados locais** — `app/src/main/assets/forja-start.js:2393-2442` | 🔴 | Histórico, contadores, slots, configurações, controles, cheats, traduções e capas indexadas por ID podem ficar órfãos ou perder valores quando uma duplicata é removida. Os arquivos externos não são apagados por essa função. | Média | Alto se campos forem copiados isoladamente; pode criar associações erradas entre vaults. | Chave sistema+SHA; migração de `playCount`, slots, mapeamentos/preferências, `V4.configs`, perfis, cheats, `F11.nativeRefs`, traduções do editor e `coverRecords38`; política de conflito e identidade persistente. |
| **F02** | **Identidade persistente ambígua pode direcionar tradução ao vault errado** — `ForjaFolders.java:1528-1562`, `:1683-1707`, `:4177-4190`; editor em `:4119-4155` (`TextMirror109`) | 🔴 | Se dois vaults copiados tiverem o mesmo `persistentId` e proprietários diferentes, a tradução pode escolher ou editar o catálogo errado. É um risco condicional estático, não uma falha reproduzida em aparelho. | Média | Médio; exigir unicidade pode bloquear migrações legítimas se hash e aliases não forem tratados corretamente. | Vínculo único, confirmação por hash, aliases, `persistentId`, resolvedor de proprietário e `TextMirror109`; preservar as proteções de `GameVault106.java:86-92`. |
| **F03** | **Cópia parcial entre aparelhos não é reconhecida automaticamente** — `LibraryData109.java:44-78`, `PcSaveImport109.java:45-61`, `PortableState109.java:38-76`, `GameVault106.java:458-486` | 🟡 | Copiar somente pastas soltas pode exigir ação manual e não recuperar todos os saves nativos aninhados. O vault completo continua sendo o caminho principal. | Média/alta para recursão e associação por motor | Médio/alto; recursão pode importar arquivos estrangeiros ou duplicados. | Distinção entre vault completo e pastas soltas; regras de migração de legado; casos de teste por motor; importadores atuais com limites de entradas. |
| **F04** | **Restauração preserva dados locais e ignora cópias em escopos ocupados** — `GameVault106.java:217-263` e `:338-388` | 🟡 | Dados do aparelho antigo podem não ser utilizados automaticamente quando o novo aparelho já possui dados; o usuário pode acreditar que a migração falhou. | Média | Alto se a correção virar sobrescrita silenciosa, perdendo saves ou configurações novas. | Manifestos, escopos ocupados, preferências locais, backup e um fluxo explícito de escolha do usuário. |
| **F05** | **Busca online de capas ainda existe, contrariando a diretriz local** — `ConsoleArt109.java:14-83`, chamada em `ForjaFolders.java:3721-3734`, interface em `forja-start.js:2574-2600` | 🟡 | Viola a diretriz de sistema local, consome dados e expõe o título público do jogo a requisições externas. | Média | Médio; remover somente a interface pode deixar código morto e preferências confusas. | Caminho online, interface, preferências, cache, chamada JavaScript/nativa, `ConsoleArt109.adjacent()` e catálogos locais. |
| **F06** | **Classificação por extensão/pasta pode ocorrer antes do reconhecimento por conteúdo** — `LocalGameDiscovery121.java:204-252`; consulta posterior em `ForjaFolders.java:1760` | 🟡 | Extensão desconhecida/renomeada ou arquivo movido sem pista suficiente pode não ser descoberto mesmo com hash conhecido. | Média/alta | Alto se a classificação por conteúdo for ampliada sem limites de falsos positivos e custo. | Extensão, indicações de pasta, hash/persistent ID, verificação PS1, `RomCatalog108` e medições de varredura. |
| **F07** | **Alternativa de nomes pode publicar títulos genéricos como `Version`** — `forja-start.js:1842-1847`, `:2133-2168`; alternativa em `ForjaFolders.java:1721` | 🟡 | A biblioteca pode exibir `Version`, `Game` ou outro nome genérico no lugar de um título útil. | Baixa/média | Baixo/médio; é necessário preservar de títulos legítimos e edições manuais. | `validTitle118`, `group.name`, nome do arquivo/pasta e edições manuais. |
| **F08** | **Metadados internos incompletos para VN compilado e PS1** — `VnLaunchSource.java:88-140`, `Cartridge105.java:106-112`, `ForjaFolders.java:1721-1746` | 🟢 | VN distribuído somente compilado e discos PS1 podem perder título/versão internos e cair no nome da pasta ou arquivo; não há perda de save associada. | Média/alta para VN compilado; média para PS1 | Alto se houver desserialização de RPYC sem casos de teste reais. | Fontes `.rpy`, RPYC, metadados PS1 e casos de teste reais. |
| **F09** | **PS1 CUE com faixas AUDIO é rejeitado** — `Cartridge105.java:56-75`; limitação em `runtime/retro/README.md:32` | 🟡 | Discos PS1 válidos com faixas de áudio podem ser recusados; não ocorre em todos os jogos. | Média, com testes de CUE e do motor | Médio/alto; aceitar a linha sem tratar a faixa pode quebrar a leitura do disco. | Parser CUE, faixas AUDIO, casos de teste e motor PS1. |
| **F10** | **Capas copiadas com nomes não canônicos não são lidas pelo vault** — `LocalGameCover.java:11-39`, `ForjaFolders.java:384-399`, `:3769-3807`, `LibraryData109.java:61-75`, importador em `forja-start.js:1600-1602` | 🟡 | Nomes canônicos funcionam, mas um vault com somente `cover.png`, `poster.jpg` ou `boxart.webp` não é reconhecido pelo leitor do vault. | Baixa/média | Baixo/médio; unificar nomes pode alterar a precedência entre capas existentes. | Duas convenções de nomes, formatos aceitos, precedência de capas e leitores do vault. |
| **F11** | **Formatos de capa restritos** — `LocalGameCover.java:11`, `:135-151`; `forja-start.js:313`, `:1600-1602` | 🟢 | BMP, GIF e AVIF não são aceitos nesses caminhos. JPG/JPEG, PNG e WebP já são aceitos; GIF estático não foi testado isoladamente. | Média | Médio; decodificadores e limites de memória precisam de testes. | Decodificadores, cache, tamanho da biblioteca e distinção entre GIF estático e animado. |
| **F12** | **Importação de tradução copiada exige catálogo disponível** — `ForjaTranslations.java:59-97`, `:122-149`, `:220-270` | 🟡 | Um ZIP copiado para instalação limpa não é importado isoladamente sem o catálogo correspondente; é necessário preparar os textos originais primeiro. Conflitos existentes são preservados. | Média | Médio; aceitar catálogo do ZIP sem validação pode permitir pacotes incompatíveis. | Catálogo do jogo, `catalog.json`, `rgss-catalog.hex`, manifesto, IDs, campo `source` e resolução de identidade de F02. |
| **F13** | **Catálogo expõe consoles sem motor, enquanto o inicializador os rejeita** — catálogo em `forja-start.js:239-241`, rejeição em `:4630-4635`, `RpgLaunchSource113.java:8-13` | 🟡 | O usuário vê consoles que não podem ser executados e pode ficar em dúvida sobre o que funciona. Não é uma falha de execução confirmada. | Baixa/média para rotulagem ou ocultação | Baixo se for somente apresentação; médio se ocultar registros existentes sem migração. | Catálogo de referência, motores integrados e registros do usuário; não adicionar consoles. |
| **F14** | **Ambiguidade de nomes com variantes de maiúsculas em `PcGameValidator.child()`** — `PcGameValidator.java:20-28`; contraste em `LocalGameCover.java:68-85` | 🟢 | Pode escolher arbitrariamente um arquivo em bibliotecas com variantes como `Game.ini` e `game.ini`; não confirmado em jogos reais. | Baixa | Baixo/médio; rejeitar ambiguidade pode quebrar jogos legados com nomes duplicados. | Ordem de `folder.list()`, nomes com variação de maiúsculas/minúsculas e compatibilidade legada. |
| **F15** | **Limite de 6.000 entradas no diretório de dados do vault** — `GameVault106.java:61-63`, `ForjaFolders.java:1535-1536` | 🟢 | Um diretório com mais de 6.000 entradas pode falhar na construção ou leitura dos vínculos; o contador inclui arquivos e subpastas. | Média/alta para paginação e limites | Médio; remover o limite sem paginação pode degradar o dispositivo. | `listFiles()`, `dirs.length>6000`, paginação e limites de varredura. |

## 2. Critérios usados para ordenar o trabalho

1. **Preservar dados antes de melhorar funcionalidades:** contenção de F01 e proteção de F02 vêm antes de qualquer migração de dados, reconciliação ou edição de tradução.
2. **Estabilizar identidade antes de mesclar registros:** F02 define quem é o proprietário legítimo; F01 só pode ser reativado depois que a migração completa puder ser testada.
3. **Definir conflito antes de instruir migração:** F04 estabelece que dados locais não serão sobrescritos silenciosamente; F03 e F12 documentam o procedimento seguro depois.
4. **Preservar o caminho local antes de remover o remoto:** F10 estabiliza nomes e precedência de capas; F05 remove/desativa a busca online sem apagar `adjacent()` ou catálogos locais.
5. **Isolar mudanças de alto risco:** F09 só avança na 1.1.9 com casos de teste CUE e teste do motor. F06, F08, F11, F14 e F15 ficam na categoria C.
6. **Não transformar pendência de validação em defeito:** duplicação de controles, consumo de espaço, menus, telas de controles e avanço rápido de VN exigem evidência ou teste físico antes de virar correção.

## 3. Ordem lógica de implementação

A ordem contém todos os 15 achados. Os itens identificados como **futuro** fazem parte do roteiro, mas não da liberação 1.1.9.

| Ordem | ID | Escopo recomendado | Por que ocupa esta posição em relação ao próximo |
|---:|---|---|---|
| 1 | **F01** | **A — contenção imediata:** desativar a reconciliação automática. A correção completa fica em B e só reabilita o fluxo após testes. | A contenção interrompe uma perda reproduzida sem depender de um redesenho de identidade. F02 vem depois para definir a identidade que permitirá reabilitar ou migrar registros com segurança. |
| 2 | **F02** | **A/B — bloquear ambiguidade e exigir vínculo único com hash.** | F02 deve vir antes de qualquer migração de tradução ou reativação de F01; caso contrário, uma associação ambígua pode ser propagada para novos registros. |
| 3 | **F04** | **B — fluxo explícito de conflito, com backup e escolha do usuário.** | Depois que identidade e duplicatas estão protegidas, é preciso definir como restaurar em escopos ocupados. F03 e F12 só devem orientar o usuário com base nesse comportamento. |
| 4 | **F03** | **A — documentar vault completo versus pastas soltas e importação manual.** A recursão fica em C. | A documentação deve refletir o comportamento de conflito de F04 e evitar prometer importação parcial automática que o código não oferece. A recursão completa exige testes posteriores. |
| 5 | **F12** | **A — documentar a preparação do catálogo para traduções.** A importação automática segura fica em C. | As instruções de tradução dependem da identidade de F02 e do cenário de migração de F03; não se deve relaxar a validação do catálogo antes desse preparo. |
| 6 | **F10** | **A — documentar nomes canônicos e importação manual; B somente se houver unificação de nomes.** | A convenção local de capas precisa estar estável antes de remover a busca online em F05, para não deixar o usuário sem uma forma confiável de obter capas. |
| 7 | **F05** | **B — desabilitar/remover o caminho online e sua interface, preservando o sistema local.** | F05 vem depois de F10 porque a remoção do caminho remoto só é segura quando capas locais, nomes e precedência continuam funcionais. |
| 8 | **F07** | **B — aplicar a política de título seguro às alternativas.** | O ajuste de nomes vem depois da estabilização de identidade, migração e capas; assim, não se renomeiam registros enquanto suas associações ainda estão sendo corrigidas. |
| 9 | **F13** | **A — marcar consoles sem motor como indisponíveis, sem apagar registros.** | A apresentação do catálogo só deve ser alterada depois que nomes e registros da biblioteca estão estáveis; não se deve misturar ocultação de consoles com migração de dados. |
| 10 | **F09** | **B condicional — somente com casos de teste CUE e teste do motor PS1; caso contrário, C.** | O parser e o motor têm risco alto e suas mudanças devem ser isoladas das alterações de dados e interface. A rejeição de segurança permanece até que a leitura do disco seja validada. |
| 11 | **F06** | **C — classificação por conteúdo mais ampla e limitada.** | A descoberta arquitetural deve vir antes de F08: metadados só podem ser confiáveis depois que a descoberta dos jogos estiver estável. |
| 12 | **F08** | **C — metadados de VN compilado e PS1 com casos de teste reais.** | F08 depende de uma descoberta confiável de F06 e exige testes específicos de RPYC/PS1; não deve ser tentado na 1.1.9. |
| 13 | **F11** | **C — BMP, GIF e AVIF, com testes de decodificador e memória.** | Os formatos adicionais vêm depois da base local de capas de F10 e são isolados das mudanças de metadados de F08 para não combinar dois riscos de compatibilidade. |
| 14 | **F14** | **C — ambiguidade de maiúsculas/minúsculas, salvo evidência real.** | É uma correção localizada de compatibilidade, mas rejeitar nomes pode quebrar legados; deve ser testada separadamente antes de qualquer mudança arquitetural de paginação. |
| 15 | **F15** | **C — paginação e limites de varredura para o limite de 6.000 entradas.** | F15 é o item mais estrutural de escalabilidade e deve vir por último; remover o limite sem paginação pode degradar o aparelho. |

## 4. Separação entre correções pequenas, médias e estruturais

Um mesmo achado pode ter uma **contenção pequena agora** e uma **correção completa que exige testes**. A distinção evita confundir documentação ou bloqueio temporário com a solução definitiva.

### A) Correções pequenas — podem ser feitas imediatamente

- **F01 — contenção:** desativar a reconciliação automática enquanto a migração completa não for validada. Isso não é a correção definitiva; é o bloqueio de risco.
- **F02 — proteção imediata:** bloquear explicitamente a tradução quando a propriedade for ambígua, em vez de escolher o primeiro vault.
- **F03 — documentação:** informar que o vault completo é o caminho suportado e que pastas soltas/parciais exigem importação manual. Não implementar recursão.
- **F10 — documentação e importação manual:** publicar os nomes canônicos aceitos e orientar a importação manual, preservando a precedência atual. Unificar nomes em código é trabalho B.
- **F12 — documentação:** explicar que o catálogo correspondente precisa ser preparado antes de importar o ZIP. Não aceitar catálogo não validado.
- **F13 — apresentação:** marcar consoles sem motor como indisponíveis, sem adicionar consoles e sem apagar registros existentes.

### B) Correções médias — exigem testes

- **F01 — correção completa, somente para reativar a reconciliação:** migrar todos os campos relacionados, definir conflitos e testar duplicatas com valores diferentes. Se isso não for concluído, F01 permanece desativado.
- **F02 — resolvedor de identidade:** exigir unicidade e confirmação por hash, tratar aliases e testar vaults copiados, migrações legítimas e `TextMirror109`.
- **F04 — conflitos de restauração:** adicionar backup e escolha explícita do usuário; nunca sobrescrever silenciosamente dados locais.
- **F05 — sistema exclusivamente local:** desabilitar ou remover o caminho online, a interface e preferências associadas, preservando `ConsoleArt109.adjacent()` e catálogos locais.
- **F07 — títulos genéricos:** aplicar `validTitle118` às alternativas, testando títulos legítimos, nomes de pasta/arquivo e edições manuais.
- **F09 — CUE com AUDIO, condicional:** somente avança se houver casos de teste de discos com áudio e teste no motor PS1. Sem isso, permanece em C.
- **F10 — unificação de nomes, opcional:** somente se escolhida como correção de código, com testes de precedência; a documentação de A é o mínimo da 1.1.9.

### C) Correções estruturais — devem esperar a reorganização futura

- **F03 — importação parcial recursiva:** requer associação por motor, tratamento de duplicados e testes por formato nativo.
- **F06 — reconhecimento por conteúdo mais amplo:** requer limites, medições de falso positivo e custo de varredura.
- **F08 — VN compilado/RPYC e metadados PS1:** requer casos de teste reais e não deve envolver desserialização apressada.
- **F11 — BMP, GIF e AVIF:** requer validação de decodificadores, memória e comportamento de GIF estático/animado. JPG/JPEG já é suportado e não é defeito.
- **F12 — importação automática segura de tradução:** somente depois de um desenho que valide catálogo e identidade sem relaxar as proteções atuais.
- **F14 — variantes de maiúsculas/minúsculas:** fica para o futuro salvo evidência de ocorrência real.
- **F15 — limite de 6.000 entradas:** requer paginação e limites de varredura, não simples remoção da proteção.
- **F01 — migração completa, se não validada para a 1.1.9:** pode permanecer como trabalho futuro enquanto a reconciliação automática estiver desativada.

## 5. Cobertura dos 12 pontos solicitados

Os pontos F03/F04, F09, F10/F11 e F12 já aparecem na auditoria. Os demais são tratados abaixo como tema presente parcialmente, proteção existente ou item não confirmado; não se deve inventar um novo defeito para fechar a lista.

| Ponto solicitado | Apareceu na auditoria? | Classificação explícita para item ausente ou pendente | Encaminhamento |
|---|---|---|---|
| **Reconhecimento automático de capas copiadas de outro aparelho** | **Presente parcialmente:** F03 e F10 tratam cópia parcial e nomes não canônicos; o vault completo tem fluxo previsto. | O cenário completo **necessita teste físico**. Não é um item ausente sem cobertura. | **Deve entrar na manutenção 1.1.9 como validação e documentação** do vault completo e dos nomes canônicos; não abrir novo defeito sem reprodução. |
| **Reconhecimento automático de traduções copiadas de outro aparelho** | **Presente parcialmente:** F12 exige catálogo e F02 trata identidade ambígua. | O cenário de dois aparelhos **necessita teste físico**. | **Deve entrar na 1.1.9 como documentação e validação** do preparo do catálogo; fluxo automático seguro fica em C. |
| **Reconhecimento da pasta de dados dos jogos** | **Presente:** F03 e F04 distinguem vault completo, pastas soltas e destinos ocupados. | O teste com dois aparelhos **necessita teste físico**. | **Deve entrar na 1.1.9 como validação/documentação**; não prometer importação automática de pastas soltas. |
| **Arquivos de controle duplicados** | Não apareceu como defeito confirmado. A seção 6.1 registra multiplicação estrutural de escopos que pode ser intencional para compatibilidade. | **Foi auditado mas não é defeito confirmado; necessita medição/teste físico.** | Não entrar na 1.1.9 como correção sem evidência. Medir duplicatas e espaço; se confirmado, avaliar na reorganização futura. |
| **Excesso de arquivos ocupando espaço** | Não apareceu como defeito confirmado. F15 trata limite de entradas, não prova de consumo excessivo de disco. | **Não foi auditado quantitativamente; necessita teste físico/medição de armazenamento.** | Não entrar na 1.1.9 como limpeza ou correção sem evidência; futuro se houver medição. |
| **Nomes numéricos dos arquivos de tradução** | Não apareceu como achado. Verificação dirigida confirmou `textos_%04d.json` na exportação e `textos_[0-9]{4}.json` na importação. | **Foi auditado mas não é defeito:** é o protocolo intencional de exportação/importação. | Não entrar na 1.1.9 como correção. |
| **Importação de capas JPG/JPEG, BMP, GIF estático e AVIF** | **Presente em F11.** JPG/JPEG são aceitos; PNG e WebP também. BMP, GIF e AVIF não são aceitos nesses caminhos; GIF estático não foi testado isoladamente. | JPG/JPEG: **foi auditado mas não é defeito**. BMP/GIF/AVIF: limitação já registrada; qualquer suporte novo **necessita testes de decodificador e, quando aplicável, teste físico**. | Não adicionar BMP/GIF/AVIF na 1.1.9; ficam em C. Preservar JPG/JPEG e os demais formatos já aceitos. |
| **Botão de avanço rápido das Visual Novels** | Não apareceu como defeito confirmado. Verificação dirigida: `runtime/vn/port_controls.py:28` substitui o `Skip()` legado por `QueueEvent("dismiss")`; `:345-346` desativa `skipping` e usa o rótulo `Avançar`. | **Não foi auditado como defeito na auditoria original; a verificação dirigida não confirma um botão quebrado.** O avanço normal existe; o avanço rápido legado foi deliberadamente desativado. Se houver expectativa de usar `Skip`, **necessita teste físico e auditoria dirigida do motor**. | Não entrar na 1.1.9 como correção sem requisito. Restaurar avanço rápido é mudança funcional, não um patch pequeno; pode entrar na 1.1.9 somente como verificação de regressão, não como nova funcionalidade implementada neste plano. |
| **Parser CUE com trilhas AUDIO do PS1** | **Presente:** F09. | **Necessita casos de teste CUE e teste do motor/dispositivo.** | Pode entrar na 1.1.9 somente se os testes passarem; caso contrário, fica em C. Nunca remover a rejeição de segurança sem validar a leitura do disco. |
| **Padronização dos menus e configurações** | Não apareceu como defeito individual confirmado. A seção 6.2 pede teste visual; F13 é um caso específico de apresentação. | **Foi auditado mas não é defeito confirmado; necessita teste visual/físico.** | Não entrar como padronização geral na 1.1.9 sem evidência. F13 é tratada isoladamente; padronização ampla fica para o futuro se confirmada. |
| **Inconsistência entre telas de edição de controles** | Não apareceu como defeito confirmado. O relatório registra rascunho separado do layout ativo e necessidade de teste visual. | **Foi auditado mas não é defeito confirmado; necessita teste físico/visual.** | Não entrar na 1.1.9 como correção sem reprodução; futuro se a inconsistência for confirmada. |
| **Reconhecimento de versões diferentes do mesmo jogo** | Presente como **proteção**, não como defeito dedicado: `GameVault106.java:86-92`, `:111-117` e `forja-start.js:2270` bloqueiam/orientam versão conflitante. | **Foi auditado mas não é defeito; necessita teste físico com versões reais.** | **Deve entrar na 1.1.9 como teste de regressão**, não como nova correção, salvo falha reproduzida. Versões diferentes não devem ser mescladas automaticamente. |

### Síntese da cobertura

- **Já são achados:** F03, F04, F09, F10, F11 e F12, com os escopos indicados acima.
- **São proteções ou comportamento intencional, não defeitos:** nomes numéricos de tradução, JPG/JPEG, versões diferentes e a desativação deliberada do avanço rápido legado de VN.
- **Não foram confirmados como defeitos:** duplicação de controles, consumo excessivo de espaço, padronização geral de menus, inconsistência entre telas de controles e avanço rápido de VN.
- **Teste físico continua obrigatório** para os cenários de dois aparelhos, versões reais, CUE/PS1 e qualquer mudança de interface ou motor.

## 6. Testes de regressão obrigatórios antes de liberar a 1.1.9

1. **Identidade e duplicatas:** dois vaults com o mesmo `persistentId`, aliases válidos, hash divergente e duplicatas com `playCount`, slots, controles, cheats, traduções e capas diferentes.
2. **Celular antigo → novo aparelho:** vault completo e pastas soltas; saves, slots, configurações, controles, traduções e capas; destino vazio e destino ocupado.
3. **Conflitos:** backup criado, escolha explícita do usuário e ausência de sobrescrita silenciosa.
4. **Capas:** nomes canônicos e alternativas documentados, precedência existente, JPG/JPEG/PNG/WebP e ausência de requisições remotas após F05.
5. **Nomes e catálogo:** títulos genéricos, edições manuais preservadas e consoles sem motor marcados como indisponíveis sem perda de registros.
6. **PS1:** casos de teste CUE `BINARY` e `AUDIO`, somente se F09 for alterado, com teste no motor.
7. **VN:** avanço normal e, somente se houver requisito específico, avanço rápido; não confundir `QueueEvent("dismiss")` com `Skip()`.
8. **Controles e interface:** medições antes de qualquer limpeza, teste visual das telas de edição e teste de versões diferentes do mesmo jogo.

## Plano Oficial da Manutenção 1.1.9

Esta é a sequência oficial recomendada. Os itens 1–10 compõem o plano da possível 1.1.9; os itens 11–15 preservam a ordem do roteiro futuro e **não autorizam alterações na 1.1.9**. Os itens da categoria C ficam fora desta versão.

1. **F01 — conter a reconciliação automática de duplicatas.** Desativar o comportamento enquanto a migração completa de todos os campos e os testes de conflito não estiverem prontos; não reabilitar antes de F02.
2. **F02 — proteger a identidade persistente.** Exigir vínculo único e confirmação por hash ou bloquear explicitamente a tradução ambígua, preservando as proteções de `GameVault106`.
3. **F04 — tratar conflitos de restauração sem perda de dados.** Implementar backup e escolha explícita do usuário; se o fluxo não for validado, manter a preservação local e documentar a limitação, sem sobrescrita silenciosa.
4. **F03 — documentar a migração entre aparelhos.** Distinguir vault completo de pastas soltas/parciais e orientar importação manual; não prometer recursão automática na 1.1.9.
5. **F12 — documentar o preparo de traduções.** Explicar a necessidade do catálogo correspondente e manter a validação de manifesto, IDs e `source`.
6. **F10 — estabilizar a orientação de capas locais.** Documentar nomes canônicos e importação manual, preservando a precedência; qualquer unificação de nomes exige testes próprios.
7. **F05 — restaurar a diretriz de sistema local.** Desabilitar ou remover a busca online de capas e sua interface, mantendo `ConsoleArt109.adjacent()` e os catálogos locais.
8. **F07 — impedir títulos genéricos nas alternativas.** Aplicar a política de título seguro sem sobrescrever títulos legítimos ou edições manuais.
9. **F13 — clareza sobre consoles sem motor.** Marcar como indisponíveis na apresentação atual, sem adicionar consoles e sem apagar registros do usuário.
10. **F09 — avaliar CUE com faixas AUDIO somente com evidência.** Avançar na 1.1.9 somente com casos de teste e teste do motor PS1; caso contrário, manter a rejeição e transferir o item para C.

11. **F06 — classificação por conteúdo mais ampla (futuro, categoria C).** Manter para a reorganização, com limites de falso positivo e custo de varredura.
12. **F08 — metadados de VN compilado e PS1 (futuro, categoria C).** Exigir casos de teste reais antes de qualquer leitura de RPYC ou metadado PS1.
13. **F11 — formatos adicionais de capa (futuro, categoria C).** BMP, GIF e AVIF exigem testes de decodificador e memória; JPG/JPEG já é suportado.
14. **F14 — ambiguidade de maiúsculas/minúsculas (futuro, categoria C).** Tratar somente com evidência real e testes de compatibilidade legada.
15. **F15 — limite de 6.000 entradas (futuro, categoria C).** Exigir paginação e limites de varredura, não simples remoção da proteção.

A importação parcial recursiva de F03, a importação automática segura de F12 e a migração completa de F01 também ficam para o futuro se não forem integralmente validadas nesta versão.
