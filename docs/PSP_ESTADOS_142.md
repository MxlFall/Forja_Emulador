# PSP — persistência de estados: contrato e pendências
27/12/2026 • branch de integração isolada, sem APK e sem alteração da main.

## Prova de execução 141
- Núcleo PPSSPP v1.20.4 fixado pelo commit `fa50bb1976065c4f8b1b47af227d367fe9771555`; ensaio de compilação anterior aprovado em ARM64, ARM32 e x86_64.
- `12ef50c00eae4994a70352a7484ac92b259b562e` introduziu a prova de execução nativa `52200007458`. Fixture PBP original aceita pelo leitor Java; o mock de contrato passou localmente com Mesa EGL. Isso não substitui o teste com a implementação PSP real.
- O ensaio executa apenas código próprio, verifica a saída de vídeo e a recepção de áudio, botão Cross, gravação de marcador no Memory Stick e preservação após fechar/reabrir. Não é um teste de qualidade de áudio, compatibilidade comercial, desempenho ARM, captura, slot ou UI.

## Constatações da auditoria do fonte fixado
- `libretro/libretro.cpp`: `retro_serialize_size` arredonda a medida e pausa a thread GL, deixando-a pausada intencionalmente. Quando GPU ainda não está pronta, retorna 128 MiB apenas como estimativa. Não chamar durante pré-boot; medir sozinho e abandonar pode congelar o jogo. `retro_run` não retoma uma thread em PAUSED; `retro_serialize` e `retro_unserialize` retomam quando concluem.
- O parâmetro size não é usado para limitar `retro_serialize` ou `retro_unserialize` após o boot. A escrita usa `CChunkFileReader::MeasureAndSavePtr`, a leitura `LoadPtr`. O comentário do primeiro identifica risco de excesso em buffers fornecidos; o segundo não recebe limite. Em pré-boot a leitura chega a enfileirar um buffer de tamanho informado.
- `Common/Serialize/Serializer.h/.cpp`: o checkpoint entre medida e escrita não é uma barreira de memória; strings manipulam ponteiros diretamente. Um SHA-256 detecta corrupção acidental, mas não autentica nem torna seguros estados externos. Não reutilizar importador genérico do RetroSaves ou o limite de ~24 MiB de cartuchos.
- `libretro/LibretroGraphicsContext.cpp`: `ContextDestroy` para a thread de emulação e faz DeviceLost. O núcleo elimina ctx em retro_unload_game; manter EGL válido até o encerramento.

## Implementado nesta etapa
`PspSlot142`: envelope de estado exclusivo PSP, identidade exata do build e imagem, tamanho delimitado, checksum do cabeçalho e payload, IO em blocos de 64 KiB, arquivo temporário no mesmo diretório com fsync e publicação por movimento atômico. O teto provisório de 128 MiB evita entradas ilimitadas e deverá ser medido nos motores reais; não é o tamanho obrigatório de um estado. A verificação não entrega o payload ao núcleo. Não altera a origem, slots existentes ou dados do Memory Stick. Não há importador de estados.
`PspSlot142Test`: aprovado localmente pela JVM, com buffer direto, posição original preservada, jogos/builds diferentes, truncamento, excesso, adulteração, nome de traversal/symlink, tamanho inválido, preservação do estado anterior e limpeza de temporários.

## Portões antes de habilitar slots e continuidade
1. Provar execução e ciclo de saída do núcleo real no Android, depois repetir em ARM.
2. Alterar exclusivamente a integração de fonte fixada, de modo que a medição e a gravação sejam uma operação na thread correta com retomada garantida também nos erros. Não recorrer à medida de 128 MiB de pré-boot como tamanho real. Medir atual tamanho, pico de memória e desempenho, detectar divergência antes de exceder capacidade, testar falta de espaço e capacidade insuficiente.
3. A leitura só será habilitada após limitar os acessos do deserializador (inclusive strings, contagens e tamanhos dinâmicos), testar estados truncados/adulterados sem chamar o core em caminhos não autorizados, confirmar mesma identidade do build e imagem, detectar efeitos parciais e recuperar sessão. Não tratar um checksum como autenticação. Uma chave privada de instalação, se considerada, não deve inviabilizar a recuperação após reinstalação; resolver essa condição antes de adotar formato dependente de chave.
4. Integrar ao vault .Forja, publicando par de estado/miniatura e ponteiro atual apenas após gravação completa. Capturas, saves nativos e continuidade têm escopos distintos. Não alterar o Memory Stick do jogo para restaurar slot de outro jogo. Regressão de atualização/reinstalação e falta de permissões, testar preservação de slot anterior.
5. Não expor ação Jogar PSP, slots ou continuidade como concluídos enquanto motor, armazenamento, UI, controles, perfis, áudio/vídeo e regressões não estiverem validados. Não gerar APK definitivo intermediário.

## Atualização 143 — diagnóstico de execução
- CI 52200007458: compilação x86_64, carga do núcleo real e negociação GL passaram; o teste falhou por não obter o framebuffer vermelho. Não prova ainda execução da fixture, áudio, controles ou persistência.
- O frontend usa agora um FBO próprio RGBA8 + depth/stencil GLES3, conforme callback get_current_framebuffer; a captura lê esse FBO, não o framebuffer padrão do pbuffer. O programa de teste escreve marcador de início independente de vídeo e alterna entre duas áreas VRAM sem sobreposição. A nova CI roda em software e GLES3, com Memory Sticks independentes e diagnóstico limitado (frame, dimensão, RGBA, áudio, marcador). Software não é fallback para aprovação da prova GL.
- PASS local: reconhecimento PBP, mock de contrato GLES3/Mesa, mock XRGB8888 software. Ambos exigem boot marker, cores, Cross, gravação e reabertura. Prova real no Android continua condicionada ao resultado da nova CI.
