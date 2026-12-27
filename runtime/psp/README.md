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
