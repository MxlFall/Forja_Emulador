# Forja 1.1.10 — sequência revisada (27/12/2026)

A versão continua 1.1.10 (versionCode 21 no código atual). O planejamento mais recente inclui PSP, ao contrário de CANDIDATO_138.md, que descrevia o escopo anterior. Não publicar nem gerar o APK pessoal antes dos quatro envios abaixo. Manter o pacote e a assinatura permanente; validar atualização sobre a versão instalada (incluindo 1.1.9 e 1.1.10, se aplicável) sem desinstalar, bem como instalação limpa separada. Rever o versionCode antes da geração se já houver build pessoal 21 instalado: a versão de atualização deve ser compatível com a instalada, sem downgrade. Não alterar a chave.

## Envio 1 — correções gerais
- Armazenamento: raiz .Forja única e persistente, criação segura caso inexistente, escolha explícita em múltiplas raízes; nenhum uso, remoção ou mistura automática da Forja antiga. Provar normal saves, slots, capturas, reabertura, restore e atualização; armazenamento interno e cartão, falta de acesso/espaço/conflitos.
- Avançar: Ren'Py 7/8 com parada prioritária; verificar equivalente RGSS1/2/3/MV/MZ. O teste de Java confirma o cancelamento imediato do produtor de repetição e a liberação de Z; ainda é necessário provar a entrega ao motor em Android.
- Testar controles, busca automática/geral/manual VN/RPGM, capas e traduções, configurações, todos os sete consoles atuais e todos os motores PC integrados. Não introduzir outros recursos.
- Estado: correções e testes host executados; preflight integrado aguarda fontes completas/CI Android. Não gerar APK pessoal nesta etapa.

## Envio 2 — PSP, integração nova
- Não reutilizar as branches forja/psp-117 ou forja/psp-117-preservado nem apagá-las. Partir da base corrigida e aprovada. Não embutir o XAPK fornecido. O arquivo de referência PPSSPP v1.20.4 tem base e split armeabi-v7a; não possui split arm64-v8a. ClassicBoy Pro é referência funcional apenas, não fonte de código ou de interface.
- Selecionar uma revisão oficial verificável do PPSSPP ou da porta Libretro compatível; revisar as licenças de cada componente, gitlinks e dependências, fixar revisão/hashes e compilar a partir de fontes para ARM32, ARM64 e ambiente de validação. Não redistribuir binários ou código sem verificar os termos; preservar o fluxo exclusivamente pessoal.
- O frontend nativo atual negocia hardware rendering apenas para N64; não é suficiente habilitar um ícone PSP. Verificar contrato real da porta escolhida (EGL/GLES, formatos de vídeo, diretórios de sistema e save separados, áudio, formatos, memória, pausa, contexto perdido e teardown). Se houver necessidade de um adaptador separado, mantê-lo isolado e com lifecycle próprio.
- Conservar a UI e os recursos originais do Forja. Integrar discovery e validação real de ISO/CSO/PBP conforme o motor comprovadamente suportar, controles PSP e analógico, perfis centralizados, retorno e menus. Não mostrar formatos/menus não suportados como funcionais.
- Saves normais do PSP são arquivos/diretórios (Memory Stick), não apenas SRAM; definir escopo de dados separado sob .Forja, validar identidade/path traversal/links, preservar SAVEDATA e não misturar arquivos de sistema/cache com progresso. Estados devem ter vínculo ao jogo, revisão/ABI, miniatura e publicação segura. Integrar captura numerada e localização visível.
- Exercitar uma fixture PSP original/licenciada para vídeo, áudio, controle, saves normais, slots 1–6, continuar, pausa/retorno e atualização; não incluir jogos ou firmware de terceiros. Regressão de todos os outros motores. Sem APK pessoal até os demais envios.

## Envio 3 — desempenho
- Foco N64 e PSP: medir tempo por frame, FPS, underruns de áudio, RAM e estabilidade; revisar cópias de frames, pacing, resolução e defaults existentes sem mudanças silenciosas de compatibilidade. Em PSP, começar com configuração conservadora adequada a aparelhos fracos e não prometer ganho antes de medição.
- PS1: somente regressão, sem nova otimização específica neste ciclo, para preservar a melhora verificada pelo proprietário. Comparar as mesmas cenas/configurações no Moto E7 e Redmi 12C quando disponíveis.
- Não alegar que testes x86 comprovam desempenho ARM. Repetir abertura, controles, saves e slots após cada ajuste.

## Envio 4 — validação e APK
- Executar a matriz integrada Android/VN em commit final, testes de atualização/reinstalação, verificação ELF/ABI e licenças. Nenhuma falha crítica de dados ou abertura pode ser ignorada. Confirmar versões, main e branch; obter autorização específica para atualizar main/disparar assinatura.
- Gerar APK pessoal ARM32/64 com assinatura permanente, mesmo applicationId, não depurável; conferir certificado e SHA-256 reais, versão, motores, ABIs, ZIP protegido. Nenhuma publicação pública. Não usar APK debug nem contornar a assinatura.
- Após o candidato, teste físico de atualização sem desinstalar/limpar dados e instalação limpa separada com backup. Só chamar estável depois da validação em aparelho.
