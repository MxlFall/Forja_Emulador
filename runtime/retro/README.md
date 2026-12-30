# Adaptador de cartuchos · Forja 1.0.6

Uso pessoal sem redistribuição. Fontes oficiais em [FCEUmm](https://github.com/libretro/libretro-fceumm) e [Snes9x](https://github.com/libretro/snes9x). As revisões completas e os hashes SHA-256 estão em `sources.json`. Cada hash cobre, em ordem, o caminho de cada arquivo rastreado, NUL e o hash binário SHA-256 de seu conteúdo.

FCEUmm usa a GPL v2 (ver Copying e cabeçalhos individuais). Snes9x e sua porta Libretro restringem o uso a fins pessoais não comerciais. Não se presume compatibilidade para redistribuição por haver carregamento dinâmico. O projeto público contém o adaptador e instruções para obter as fontes, sem incorporar o código nem os binários dos núcleos. O APK pessoal não é licenciado aqui para distribuição. A validação não publica APK. São compiladas bibliotecas independentes com símbolos locais e apenas uma sessão por vez. Não há RetroArch, download em execução, ROM ou BIOS incluída. O adaptador usa o cabeçalho Libretro sob licença MIT. As licenças dos filtros NTSC, os avisos individuais de libretro-common e os avisos do LLVM são copiados para assets/licenses/retro no pacote privado. Para distribuir seria necessário rever licenças do conjunto e fornecer todo o código correspondente exigido.

Para reproduzir, usar Linux, git, make, Python 3, JDK 17, gcc/g++, headers EGL/GLES3 e Mesa no host e NDK 27.2.12479018 sob ANDROID_HOME. Na raiz, executar `bash runtime/retro/test-host.sh` e depois `python3 runtime/retro/build.py "$FORJA_VN_GENERATED"` sobre a saída integrada VN/RPGM. Gerar também o script da biblioteca com `python3 scripts/webview74.py "$FORJA_VN_GENERATED"` (esbuild 0.25.12, MIT, SHA-512 fixado, apenas em tempo de compilação). Os workflows android-validation e android-personal fazem a preparação Android. O carregador usa a API 1, negociação de opções v0, porta 1 digital, framebuffer em memória e PCM estéreo. A proporção e o relógio vêm do núcleo. Região é aplicada ao reabrir. A velocidade altera também a altura do som. O modo Alta suaviza a imagem. Padrão preserva os pixels, e Leve limita as apresentações perto de 30 Hz sem reduzir os passos de emulação. Há corte de bordas e opções de paleta NES para a próxima inicialização. Chips especiais dependem do núcleo e não são certificados individualmente.

Os programas sintéticos de autoria própria em tests/Cartridges.java são montados apenas nos testes. Alteram a cor de fundo, geram som e escrevem os bits dos controles na memória de bateria. O ensaio local usa o mesmo JNI e compara a RAM após restaurar. O teste instrumentado abre a biblioteca em um AVD limpo, usa a pasta Documents/.Forja e alterna os motores. Nenhum desses ensaios mede o desempenho do Moto E7.

Dados privados em files/cartridges por sistema e SHA-256 do arquivo. A memória de bateria e o RTC independem da versão do núcleo. Os estados incluem revisão e ABI. Uma troca atômica de índice publica cada par de estado e miniatura. O título de exibição não participa da identidade do save.

FDS exige seleção de uma BIOS legal do usuário (disksys.rom, 8192 bytes). A imagem fica no armazenamento privado, sem modificar o arquivo escolhido. R ejeta/insere e L troca o lado. Os testes de FDS usam um programa próprio no vetor de reset que testa a inicialização, os dois lados mapeados, a serialização e o vídeo. Ele não contém firmware da Nintendo e não executa jogos de disco. O teste UNIF usa NROM-128. Não há certificação de compatibilidade de todos os mappers.

## Nintendo 64

[Mupen64Plus-Next](https://github.com/libretro/mupen64plus-libretro-nx/tree/8623e490a8773fcb6c10f424cebbdb0ac44e88ea), GPL v2 e avisos dos componentes em sources.json. A compilação confere o hash do conjunto rastreado e aplica ao adaptador uma correção para propagar o resultado de carregamento do Mupen. O gitlink de gnulib não é usado. Somente GLideN64 com GLES 3, RSP HLE, recompilação dinâmica nos ARM e interpretador em x86_64. Os avisos seguem no APK em assets/licenses/retro.

A imagem Z64 normalizada identifica também cópias V64 e N64. A revisão do cabeçalho é independente da versão comercial. O estado serializado depende de revisão, ABI e RAM. O núcleo fornece uma imagem de memória conjunta de 296960 bytes com EEPROM, SRAM, FlashRAM e bancos de Controller Pak. A troca do contexto gráfico encerra a sessão em caso de perda irreversível. A imagem permanece na GPU durante a partida. O Forja usa uma superfície EGL separada para exibir a imagem com o filtro, a proporção e os ajustes do usuário. Capturas e miniaturas leem a imagem sob demanda, sem avançar o jogo. Se o aparelho recusar a apresentação direta, o Forja retorna à cópia por CPU. Em “Perfil do N64 ao abrir”, Desempenho reduz as cópias de cor e profundidade por padrão. Se algum efeito parecer incorreto, é possível restaurar uma das cópias em “Efeitos no perfil Desempenho” ou selecionar Qualidade para restaurar ambas. Compatibilidade usa a cópia por CPU. As alterações entram em vigor ao reabrir o jogo. As taxas do núcleo indicam o ritmo nominal.

N64Probe monta um programa MIPS original em memória durante os testes, sem BIOS ou código de jogo comercial. Exercita vídeo VI, áudio AI, leitura do controle SI e retorno ao contador salvo. As provas de host usam Mesa. A instrumentação Android verifica abertura pela biblioteca, toque, imagem, arquivos e retomada. Medições do AVD não representam o Moto E7.

## PlayStation (1.1.5)

O PCSX-ReARMed usa a revisão fixada em sources.json. A compilação Android usa o Android.mk do núcleo, com o NDK do Forja e libchdr. O aplicativo inclui a OpenBIOS livre e a HLE do núcleo. Não inclui jogos nem firmware da Sony.

Use Sony/PlayStation dentro da biblioteca. Para jogos com várias faixas, mantenha o CUE com seus BIN e selecione o CUE. Para vários discos, crie uma lista M3U em UTF-8 com um caminho relativo por linha, até oito discos. Exemplo de conteúdo de Aventura.m3u

    Aventura (Disco 1).cue
    Aventura (Disco 2).cue

Abra sempre a lista para manter os mesmos cartões e estados. Quando o jogo pedir o próximo disco, use Configurações do jogo → Trocar disco. Não reinicie. As referências devem ficar dentro da pasta do descritor ou em subpastas. O leitor de CUE aceita faixas BINARY.

Saves/Retro guarda cart.sram e pcsx-card2.mcd por jogo. Os estados são independentes dos cartões. Uma BIOS externa opcional fica em uma cópia privada de 512 KiB. Ajustes de resolução interna, controle analógico e BIOS valem na próxima abertura. Com DualShock, L1 + R1 + Select alterna o modo analógico. Em Jogadores locais é possível reservar o primeiro controle físico ao jogador 2 e usar o toque para o primeiro.

O teste RetroAndroid gera dois programas MIPS originais e verifica a lista, o controle, a identidade dos discos, os cartões, a retomada e o slot rápido. O reset usado no teste executa o segundo programa para ler seu marcador. A troca normal no menu não faz reset.

### Seleção de BIOS

A opção Automática tenta a BIOS externa se importada, depois HLE e por fim OpenBIOS quando há erro de inicialização ou ausência de vídeo. Um jogo pode produzir vídeo mesmo se travar. Nesse caso, use Opções do jogo → BIOS do PlayStation antes de abrir o jogo. Uma seleção explícita substitui a ordem automática. Para mudar a BIOS durante uma partida, salve no Memory Card e reabra o jogo. A retomada automática é separada por firmware. Os cartões são compartilhados pelas BIOS daquele jogo. Os slots manuais guardam a identificação da BIOS usada ao salvar.

A imagem livre de 512 KiB em app/src/main/assets/ps1 vem de libretro/beetle-psx-libretro na revisão 3837fcdc7f3476a52701557d85212acb7c181797, diretório deps/openbios. A licença MIT e a descrição da correção DMA acompanham a imagem. A auditoria do APK verifica os hashes da imagem e da licença. O Forja verifica a imagem novamente antes de iniciar a OpenBIOS.
