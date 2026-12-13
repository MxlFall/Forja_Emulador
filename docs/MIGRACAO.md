# Base da migração — Hatchable v50

A interface é a implementação original HTML/CSS/JS, não uma recriação Android. O aplicativo inicial usa WebView com origem HTTPS local e lê os assets incluídos no APK; não depende do site. Os estilos foram importados sem alteração, assim como o catálogo e os 494 desenhos dos controles.

## Pendências antes do primeiro APK
- Confirmar a licença de distribuição da marca Saltblack Combat. O SVG original permanece no Hatchable privado e deverá ser fornecido em private-assets/forja-wordmark.svg. A etapa de preparo reinserirá exatamente o SVG no ponto original. A versão release fica bloqueada se o arquivo estiver ausente.
- Os PNGs do ícone e forja-original.webp não foram disponibilizados em bytes pela leitura do conector. O SVG original do ícone foi copiado e convertido para VectorDrawable; o pacote original de controles contém a arte do botão Forja. Recuperar os arquivos binários faltantes antes da validação visual definitiva.
- Configurar e fazer backup da nova chave permanente, fora do repositório. As variáveis de assinatura são KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS e KEY_PASSWORD. Nenhuma release sem chave.
- Confirmar compilação e comparação visual lado a lado em Android 10. Nenhum APK foi gerado.
- Integrar acesso real a pastas, armazenamento nativo, arquivos, controles físicos, navegação e orientação. As funções web são a referência, não uma garantia de compatibilidade Android.
- Somente após aprovação dessa etapa, migrar VN, RPG Maker e tradução do projeto anterior. Não adicionar motores agora.

## Revisão da referência v50 (CI 55 / grupo 7A)
Comparação direta dos conteúdos entre Hatchable e GitHub: 15 CSS, index.html, app-icon.svg, forja-buttons.json e manifest.webmanifest são idênticos, total de 19 arquivos. O JS de referência tem 369 funções declaradas e 295 identificadores literais de ação, todos presentes no JS Android; as extensões Android mudam comportamentos e exigem testes funcionais. A referência registrada em scripts/hatchable-v50-reference.json fixa os hashes publicados pelo Hatchable e os símbolos, sem copiar marca privada ou binários faltantes. O contrato não comprova fidelidade de renderização, acesso SAF físico ou funcionamento de ações ocultas. Ainda pendentes comparação em Android 10 (retrato/paisagem/TV), testes de menus e configurações, recuperação de PNG/WebP, licenças e assinatura.

## Compatibilidade Android TV (grupo 7B)
Manifesto com launcher móvel e Leanback separados; touchscreen e gamepad não são obrigatórios. Banner provisório usa o ícone Android existente, sem alterar os arquivos visuais do Hatchable. Validação estática adicionada ao CI; requer teste de instalação/launcher, controle remoto, foco e orientação em TV física. O banner não substitui os recursos gráficos originais pendentes.

## Navegação nativa (grupo 7C)
Botão Voltar do Android invoca diretamente a função de navegação original backNav15, sem simular Escape. O teclado físico continua no fluxo de mapeamento existente. Teste estático incluído; requer validação física de modal, editor, teclado e tela de jogo. CI do grupo 7B aprovada (49142155503).

## Foco dos controles (grupo 7D)
A ponte nativa suspende gamepads durante perda de foco ou pausa, zera estados e cancela publicação adiada. Retoma somente com Activity ativa e foco da janela, sem duplicar a ativação. Proteção contra remoção de dispositivo durante leitura de eixos. CI do grupo 7C aprovada (49142791323). Ensaios físicos: abrir e cancelar seletor SAF, abrir painel de notificações, bloquear/desbloquear aparelho, desconectar e reconectar controle com botão/eixo acionado, repetir com dois a quatro controles, verificar teclado/mouse e retorno ao editor. Nenhuma garantia de validação física ainda.

## Orientação e navegação Android (grupo 7F)
A função backNav15 vive no escopo fechado do bundle; a ponte global ForjaNativeBack92 invoca a função original sem simular teclado. A orientação passa pela ponte ForjaDisplay92 com retrato/paisagem/auto e fallback web quando indisponível. TV é detectada em execução; preferências do usuário preservadas, sem forçar orientação em TV ou multiwindow. Não implementa fullscreen nativo nem certifica renderização física. CI 7E aprovada (49144246544); 7F pendente.

## Tela cheia Android (grupo 7G)
Integração da sessão de jogo/editor às barras de sistema do Android (API 29 legado e API 30+ WindowInsetsController), restauradas ao sair/perder foco. TV e tela dividida não recebem imersão; aviso de rotação suprimido quando não aplicável. Solicitações de orientação repetidas são descartadas e novas preferências reaplicadas na renderização do jogo/editor. CI 7F aprovada (49144803798); 7G pendente. Testes físicos de gestos de sistema, rotação, teclado, diálogos SAF, multiwindow e retorno à biblioteca ainda necessários.

## Fechamento da base: recursos e validação
A partir de uma exportação original local do Hatchable, executar `python3 scripts/recover-original-assets.py --source CAMINHO/public`. O importador aceita somente os três arquivos binários com SHA-256 aprovado, não substitui arquivo diferente e não importa a marca privada. Verificar `python3 scripts/recover-original-assets.py --check`. A marca SVG privada precisa de autorização de distribuição e arquivo original local. O CI passa a reutilizar somente bibliotecas JNI com chave exata de fonte, NDK, workflow e código, validando presença e executando fixtures, testes, compilação e lint a cada rodada. A distribuição permanece bloqueada por auditoria e chave permanente; cache não equivale a auditoria. CI anterior 49149762907 aprovada.

## Fechamento — recuperação e licenças
Após interrupção do renderer WebView, a Activity encerra as pontes e apresenta opção explícita de reabertura; dados já gravados permanecem, operações em andamento podem ser interrompidas. Testar no dispositivo com pouca RAM. A tarefa collectDependencyNotices inclui inventário de módulos resolvidos, hashes dos artefatos e avisos disponíveis em META-INF no APK de validação. Ausência de aviso em um JAR não implica ausência de obrigações: revisar termos originais e transitivos antes de liberar distribuição. O bloqueio de release permanece. BLAKE2sp validado na execução 49151223808.

## RAR4 protegido
O candidato usa AES/CBC e SHA-1 do provedor Java, sem biblioteca adicional. Cabeçalhos clássicos são normalizados em cópia privada temporária, preservando dados compactados/cifrados e original. Junrar verifica extração, e Forja confere CRC e conteúdo de destino. Há custo de espaço adicional para o temporário e custo de derivação por cabeçalho. Variantes multipartes, flag de versão de criptografia e RAR5 cifrado continuam rejeitadas. Fixtures sintéticas Python/OpenSSL não substituem testes com arquivos reais e Android. Aguardando CI.

## RAR5 protegido — candidato
Normalizador AES-256/PBKDF2 usa API criptográfica Java e verifica senha, cabeçalhos e checksums protegidos por HMAC, antes/depois da leitura do decoder nativo. Dados armazenados, cabeçalhos cifrados e combinação têm fixtures sintéticas independentes. Dados comprimidos cifrados dependem de aceitação do padding pelo decoder e conferência do conteúdo, sem fixture de compressor real nesta rodada. Sem multipartes ou variantes especiais; custo KDF limitado a log 20, espaço adicional temporário e cancelamento. Nenhum APK distribuído. RAR4 clássico passou na execução 49152606407.

## Geração do APK assinado
O fluxo manual **Gerar APK assinado do Forja** só aceita a branch main e o ambiente GitHub Actions `forja-release`. Antes de executar, recuperar os PNG/WebP originais pelo importador e registrar evidências reais em `docs/release-review.json` (segurança dos compactados, licenças de dependências, direito de distribuição da marca). Todos os estados começam como não aprovados. A aprovação não deve ser usada para substituir auditoria.

Configurar nesse ambiente os segredos FORJA_KEYSTORE_BASE64, FORJA_KEYSTORE_PASSWORD, FORJA_KEY_ALIAS, FORJA_KEY_PASSWORD e FORJA_WORDMARK_BASE64, com backup seguro da chave permanente e da marca autorizada; configurar a variável FORJA_CERT_SHA256 com o SHA-256 hexadecimal do certificado sem separadores. Não colar senhas ou keystore em chats, commits ou logs. A marca deve corresponder ao hash original. Se o arquivo exceder o limite de segredo, usar a compilação local com private-assets/forja-wordmark.svg e as mesmas variáveis de assinatura, após aprovação da revisão. O arquivo de chave é temporário no runner e não é incluído no artefato. A execução manual gera somente o APK assinado e seu checksum, verificando pacote, SDK, certificado, hashes, bibliotecas e avisos. O artefato de Actions pode ser acessível conforme a visibilidade do repositório; não executar antes de autorização de distribuição. O fluxo não cria GitHub Release automaticamente.

O RAR5 protegido passou na CI 49153724383 com fixtures sintéticas armazenadas. RAR4/5 reais comprimidos, Android 10 físico e auditoria ainda pendentes. Sem assinatura ou aprovação não há APK distribuído.

## Revisão técnica de segurança
Ver `docs/revisao-tecnica.md` e evidências em `docs/release-review.json`. O inventário CI de licenças inclui POMs e avisos de dependências; não substitui revisão de termos ou consulta atual de vulnerabilidades. O limite acumulado do KDF RAR5 preserva o limite de tamanho dos arquivos e limita trabalho computacional de sais de custo alto.
