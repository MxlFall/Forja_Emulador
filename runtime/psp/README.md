# Prova PSP 140 (não é integração ainda)
A referência enviada pelo proprietário foi PPSSPP v1.20.4. O candidato usa o
código-fonte oficial dessa versão, a porta Libretro contida no próprio
repositório e o gitlink FFmpeg exato. Não usa o XAPK ou o código das branches PSP
antigas. A prova da compilação é independente da CI principal e não produz APK,
não publica binários nem habilita o botão Jogar do PSP.

A tag anotada aponta para o commit e a árvore de `sources140.json`. A tag
não possui assinatura verificada no GitHub; a prova fixa os objetos Git
e verifica os gitlinks (não afirma autenticidade criptográfica do autor).
A licença do motor inclui GPL v2, avisos de PSPSDK e outros componentes;
a análise de licenças, notices, fontes correspondentes e assets é uma etapa
obrigatória antes do empacotamento pessoal. Não copiar o conjunto inteiro de
assets ou binários do APK de referência. Não distribuir publicamente.

## Etapas deste ensaio
1. Leitor de imagem limitado: ISO9660 PSP_GAME/PARAM.SFO/SYSDIR/EBOOT.BIN,
   CSO v1 (2048 bytes/setor), EBOOT PBP PSP, rejeitando EBOOT PS1.
   Fixtures criadas pelo teste, sem ROM comercial.
2. Build com NDK 27.2, API 29, FFmpeg reconstruído a partir do submódulo
   em diretório novo (sem as bibliotecas pré-compiladas existentes upstream).
   O FFmpeg inicia sem assembly para isolar o ensaio; otimização é posterior.
3. CMake target ppsspp_libretro para ARM32, ARM64, x86_64, STL estática,
   validar dependências/símbolos/arquitetura e LOAD 16 KiB. CI só registra
   tamanho e SHA-256, não envia binários nem APK.

## Próxima integração (depende da compilação)
- O núcleo fornece `GET_SYSTEM_DIRECTORY/PPSSPP` (assets em área privada,
  separada dos dados que podem ser alterados pelo jogador) e
  `GET_SAVE_DIRECTORY` (Memory Stick; PSP/SAVEDATA). Escopo específico
  de dado em .Forja, não o diretório de BIOS do PS1 nem SRAM de cartuchos.
- A porta pede contexto GLES2 em Android; obter contexto GLES3 compatível
  no frontend, testar renderização/leitura e destruir o contexto enquanto
  o ponteiro interno ainda existe. PPSSPP libera o objeto de contexto em
  retro_unload_game; não chamar seu callback de destruição depois disso.
- Resolução PSP 480x272 inicial. Estado serializado pode usar dezenas de
  MiB; não reutilizar limite de 24 MiB sem revisão. Medidas de tamanho e
  pausa da thread de emulação nas funções de serialização são específicas:
  testar guarda de capacidade e retomada, não importar estado arbitrário.
- Integração só será considerada concluída com boot, áudio, vídeo, input,
  controles PSP (analógico), Memory Stick persistente, slots, continuidade,
  capturas, menus/saída, atualização e regressões no motor real. O teste
  de parsing e o build standalone não provam execução do emulador.

## Registro de validação — 27/12/2026
- Ensaio `52162244989`: concluído com sucesso nas três arquiteturas Android
  arm64-v8a, armeabi-v7a e x86_64 (build de FFmpeg e PPSSPP, verificação ELF).
  O ensaio não produz um APK nem executa jogos no Android.
- Em `forja/psp-110-integracao`: `PspStorage140` valida raiz e cria um
  Memory Stick exclusivo por jogo, slots separados e prova de gravação;
  `PspLaunch140` prepara a imagem com identidade SHA-256 e vínculo em cache
  privado, sem copiar a ROM; o contrato de perfis PSP usa 12 comandos e
  analógico, sem expor L2/R2/L3/R3 do PS1. Esses componentes não estão
  conectados ao lançamento, ao catálogo ou ao vault Android ainda.
- Executar `bash scripts/test-psp-preflight140.sh` para repetir os testes em
  Java e a projeção dos perfis nativos (requer as fontes VN originais fixadas
  para o teste do editor de controles). O vínculo evita cópia desnecessária
  mas não impede a modificação concorrente da mídia por outro aplicativo:
  a origem não deve ser modificada durante o jogo.
- Antes de habilitar PSP, integrar `PspStorage140` ao vault e `PspLaunch140`
  à descoberta/lifecycle do núcleo; provar diretórios GET_SYSTEM_DIRECTORY e
  GET_SAVE_DIRECTORY, contexto GL destruído antes de retro_unload_game,
  tamanho e retomada da serialização, segurança de estados e carga de
  dados. Não usar o caminho PS1 para PBP PSP nem importar estados arbitrários.

## Ensaio 141 — execução nativa
- `tests/fixture141.py` gera um EBOOT.PBP original de 4068 bytes, ELF MIPS
  escrito especificamente para o ensaio. Sem jogo comercial. A tela começa
  vermelha e, ao pressionar Cross, torna-se verde e escreve um marcador
  via sceIo no Memory Stick. O marcador deve sobreviver a fechar/reabrir
  sem alteração da imagem original.
- `core141.h` é um protótipo de frontend exclusivo do ensaio, dono de um
  contexto EGL/GLES3, sessão de uso único e buffers limitados a 480x272 e
  4096 frames de áudio estéreo por chamada. Destrói o contexto do core
  antes de descarregar a sessão, com EGL ainda ativo.
- `tests/mock_core141.cpp` exercita o contrato de callbacks com EGL
  verdadeiro no host (não executa o programa PSP). Passou em Mesa software
  com compilação C++17 `-Wall -Wextra -Werror`. A validação Java e o
  teste com o núcleo oficial x86_64 são etapas separadas da CI, ainda
  não demonstradas por esse ensaio local.
- A CI dedicada compila e ensaia o núcleo real em Android 10 descartável,
  sem uso de segredos, geração de APK ou envio de binários. O teste mede
  recebimento de frames de áudio, não qualidade sonora, nem desempenho.
  A execução com ROM, arquitetura ARM, interface, slots, continuidade,
  capturas e integração .Forja ainda dependem de validação posterior.

## Prova JNI e slot — lote 145
- A prova real 52203224689 PASS em Android virtual x86_64, em software e
  GLES3: boot independente, mudança por Cross, áudio, save nativo e reabertura.
- A ponte JNI própria usa buffers limitados e thread de emulação única.
  Envia frame ARGB, áudio estéreo, dimensões e analógico; exporta tamanho,
  captura e restauração de estado limitada a 128 MiB, sem importação solta.
- A instrumentação descartável exerce a JNI no processo de aplicativo
  Android, sem assinatura do Forja, e usa o envelope de slot com checksum,
  identidade do binário e do jogo, leitura e escrita de estado, em ambos
  os renderizadores. O teste ainda precisa passar com o core real.
- A prova ocorre na branch temporária de integração JNI, para não cancelar
  a CI de armazenamento já em andamento. Não é o APK pessoal.

## Candidato de integração ao aplicativo — lote 146
- PspTicket146 transfere uma sessão autorizada e exclusiva à Activity
  não exportada. ForjaFolders usa o vault PSP, sem misturar SRAM/BIOS.
- PspActivity146 reutiliza o editor de controles existente; renderiza
  e entrega áudio na thread do motor, pausa em menu/background,
  usa pasta de capturas autorizada e PspStates146 para slots.
- Continuidade automática só para estado criado pela instalação atual;
  estado externo é preservado, não carregado ou substituído sozinho.
  Estados manuais exigem confirmação. A prova de JNI mede o estado real.
- stage-app146.py empacota as três arquiteturas da fonte fixada,
  apenas a configuração mínima já provada e avisos upstream na validação.
  É um candidato privado: a auditoria completa de ativos/avisos,
  desempenho em ARM físico e testes de compatibilidade continuam gates.
- CI da branch forja/psp-110-app executa compilação, verificação APK,
  regressões gerais e teste de Activity com programa original, controle
  físico emulado, save e saída. Sem alterar main ou chave de assinatura.
