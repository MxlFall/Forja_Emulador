# Forja 1.1.19

## Inventário anterior às alterações

Base conferida em 3c9bafd, versionCode 29, 1.1.18. O artefato protegido ARM da execução 52660981516 tem ID 18208617348 e SHA-256 d25371a19846b68982f5265827c3d3099d8c23fbc720d03879c7d16086f321e2 no GitHub. Esse digest identifica o pacote de distribuição. A verificação da assinatura e do pacote instalado pertence ao fluxo Android. A correção local de apresentação EGL e checkpoint do PSP é posterior a essa base.

Inspeção do guia de 22 páginas e dos pontos de entrada ativos. Referência visual local do launcher em Chromium com biblioteca sintética, sem acesso ao Android. O teste validate-interface.mjs passou na base.

|Área|Inventário e riscos identificados|
|---|---|
|Biblioteca|Início por fabricante, Consoles com sistemas vazios, Todos, Favoritos, Histórico, pesquisa por título, filtros, ordenação, lista, grade e seleção múltipla. Manter o catálogo completo para adicionar e configurar.|
|Jogo|Continuar, reiniciar, carregar, favorito, opções, detalhes, edição, capas, localizar, exportar, gerenciar e remover. Menu longo sem seções. O formulário também serve à adição de jogos de PC.|
|Dados|O GameVault106 valida sistema, identidade, aliases e SHA. sync106 recupera configurações, biblioteca e capas. As consultas de jogos ainda não abertos não devem criar pastas. Preservar árvore nova e legada, recuperação, backup, versões, migração, pastas fixadas, permissões e arquivos compactados.|
|Configurações|Geral, console e jogo. As linhas das preferências e seus índices participam das chaves de edição. Separar a apresentação dos identificadores. Incluir recursos, diagnóstico, tradução, plugins e opções específicas somente quando disponíveis.|
|Cartuchos|NES, SNES, GB, GBC, GBA, N64 e PS1 compartilham RetroActivity, com opções próprias de vídeo, sistema, velocidade, paleta, BIOS, disco e entrada. Importação nativa de estados em Importados.|
|PSP|Menu independente com 14 ações, reinício com troca de renderizador, controles, perfis, áudio e diagnóstico. Estados restritos à sessão e identidade verificadas. Manter proteção contra estado externo não confiável.|
|PC|Ren’Py, RPG Maker WebView e RGSS usam o gerador de painéis. Manter teclado, tradução, autoavanço, opções de compatibilidade e importação de saves pelo gerenciador da biblioteca.|
|Editor e perfis|Layout e tela são editores diferentes. Preservar ajustes por passo e barra, X/Y, toque, grupos, desfazer, alinhar, catálogo, combos, mapeamento, skins, duplicação, padrões e bloqueio universal. Alterar os geradores e preservar as fontes legadas fixadas.|

## Forja — Dark Legacy

O Início reúne os 14 grupos internos em 13 destinos visuais. Celular apresenta Android antigo e Java ME. A entrada Java ME continua com o suporte que já existia no catálogo. O agrupamento não renomeia pastas, motores nem chaves de preferências. Não há novos motores.

As 13 imagens de 640 × 360 são arquivos locais do ZIP fornecido, 82.544 bytes no total. O CSS arredonda os cantos em 12 pixels lógicos. Listas, tamanho e proporção de capas de jogos continuam configuráveis e separados das duas colunas de fabricantes e consoles. Na aba Consoles, o último jogo removido retira a plataforma da grade. Entrando pelo fabricante, a lista completa de plataformas continua acessível.

### Comparação visual do launcher

Capturas de navegador com dados de teste. A versão de referência e a nova usam os recursos da própria interface. A biblioteca de demonstração não contém jogos comerciais. As capturas não comprovam desempenho no Android.

| Tela | Base 1.1.18 | 1.1.19 |
|---|---|---|
| Início | ![Início anterior](auditoria119/inicio-118.png) | ![Início Dark Legacy](auditoria119/inicio-119.png) |
| Configurações | ![Configurações anteriores](auditoria119/ajustes-118.png) | ![Configurações reorganizadas](auditoria119/ajustes-119.png) |

| Restante da grade | Celular | Consoles com jogos |
|---|---|---|
| ![Fabricantes](auditoria119/fabricantes-119.png) | ![Celular](auditoria119/celular-119.png) | ![Consoles](auditoria119/consoles-119.png) |

![Editar em paisagem](auditoria119/editar-119.png)

### Metadados

Em Editar jogo, separe desenvolvedores e gêneros com ponto e vírgula. A lupa aceita buscas livres e combinações. Por exemplo, `#2009 #Ação` exige ambas e `#RPG | #Aventura` aceita qualquer uma. A busca ignora acentos e maiúsculas. As tags derivam dos campos, sem uma segunda lista de textos salvos.

O documento opcional `metadados.json` fica junto da identidade na pasta do jogo em `.Forja`. A associação usa o sistema e a identidade do cofre. A leitura não cria pastas para jogos ainda não abertos. Uma edição explícita pode criar a pasta para guardar os campos. Se a pasta estiver inacessível, o launcher mantém a gravação pendente. O reconhecimento automático não substitui um documento presente. Um arquivo inválido ou de outra identidade é preservado. Os dados de catálogo não condicionam a abertura do jogo.

A base local contém 13.438 registros parciais do Libretro Database e No-Intro, com atribuição nos TSV e licença CC BY-SA 4.0 em `assets/licenses`. O gerador `scripts/build-tags156.py` usa a revisão fixada no catálogo original. Só entram identificadores SHA-1 presentes para aquele sistema. Não há pesquisa por aproximação do título. Também são lidos campos explícitos de package.json no RPG Maker. A quantidade de jogadores descreve o jogo original. O limite reconhecido pode ser corrigido manualmente dentro do intervalo do sistema.

### Evidências por motor

| Escopo | Alterações e preservação | Verificação local concluída | Pendente no Android |
|---|---|---|---|
| NES e SNES | Painel e editor compartilhados, opções específicas, tags e importação de estados | Identidade, catálogo, leitor de estados portáveis e compilação | Abrir, jogar, salvar, retomar e importar |
| GB, GBC e GBA | Mesma organização com os filtros próprios do núcleo | Catálogo, identificação, controles e compilação | Renderização, entrada e áudio |
| N64 | Preservados os perfis de vídeo e efeitos da base | Ritmo de apresentação, recuperação, limites e compilação | Medir FPS, áudio e efeitos no Moto E7 |
| PS1 | Mantidos BIOS, discos, DualShock e número de jogadores | Carregamento de configurações, controles e compilação | Verificar troca de disco e cartões em sessão |
| PSP | Menu comum com opções agrupadas e diagnóstico. Correção de vídeo e continuidade no commit 01b5686 anterior à parte visual | Programa de teste, áudio, entrada, Memory Stick, reabertura, EGL/GLES e simulação JNI. Sobrescrita de slots e proteção contra arquivos inválidos | Conferir superfície Android e velocidade em hardware ARM. Wolverine não foi medido nessa versão |
| Ren’Py 7 e 8 | Menus, editor, tradução, teclado e autoavanço | Testes de parada rápida, revisões de slot, continuidade, importação e isolamento | Conferir partidas e toques nos dois runtimes |
| RPG Maker MV/MZ e RGSS | Edição, menus, teclado e tradução | Detecção, inicialização, áudio, continuidade, controles RGSS e exportação | Validar sessões e arquivos nos motores instalados |

A importação de estados usa a aba Importar dos núcleos compatíveis. A importação de saves de PC fica no menu do jogo local descompactado, quando suportada. O PSP continua validando a procedência dos estados. Um save do jogo e um estado do emulador não são intercambiáveis.

### Validação

- Passaram os 12 scripts MJS e as verificações locais de arquivos, cópias, migração, perfis, 50 layouts, slots, tradução e fontes legadas. A compilação Java local usou o android.jar e a assinatura da interface do tradutor no lugar do pacote ML Kit. A integração completa depende do Gradle no GitHub.
- O teste scripts/browser/interface156.cjs usa Playwright com uma biblioteca sintética e o JavaScript preparado por webview74.py. Percorre 13 fabricantes e 43 plataformas, 27 páginas de configuração em duas orientações, cinco temas, cinco dimensões, reabertura, filtros e edição. A verificação de cada imagem compara tamanho intrínseco, proporção renderizada e posição dos contadores. O teste de interface também confere os hashes dos WebP de origem.
- O fluxo Android foi configurado para guardar capturas do launcher, do menu em retrato e paisagem e dos slots. O teste do cofre inclui leitura após novo vínculo, metadados manuais, entrada inválida e correspondência automática. O verificador do APK compara os bytes dos 13 WebP, dos seis catálogos e da folha de estilos com os recursos do projeto.
- A validação Android, a atualização sobre a versão anterior e a verificação da assinatura exigem os fluxos do GitHub. O ambiente local não oferece emulador Android nem os aparelhos do proprietário. A aprovação dos testes automatizados não representa uma medição em cada jogo e aparelho físico.
