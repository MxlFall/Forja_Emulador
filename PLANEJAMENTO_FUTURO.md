# Forja — Planejamento futuro

Atualizado em 17/12/2026 · Base de referência: 1.0.7 (APK v8).

Este arquivo reúne ideias discutidas, melhorias adiadas e possibilidades para versões futuras. Não é uma autorização para implementá-las imediatamente nem uma lista de requisitos ainda ausentes. Antes de iniciar cada grupo, conferir o código atual, os testes e o estado dos motores. Uma função já implementada deve ser revisada, não reescrita desnecessariamente.

O desenvolvimento em andamento permanece em [PROGRESSO.md](PROGRESSO.md).

## 1. Prioridades e sequência

- [ ] Validar a correção de armazenamento da 1.0.7 em aparelho físico: pasta .Forja, busca geral, seleção manual, cancelamento e cartão SD.
- [ ] Testar os motores existentes (Ren'Py 7/8, RPG Maker, NES, SNES e N64) com jogos de teste; registrar problemas reais.
- [ ] Validar controles Bluetooth/USB em aparelho físico, inclusive com a ajuda do amigo do proprietário.
- [ ] Após o APK 1.0.8 e os testes/correções em aparelho físico, executar o grupo de melhorias gerais **antes** de integrar PS1 e PSP: editor de tela e proporções, saves importados, visibilidade da pasta Forja, tradução, escaneamento e organização da biblioteca, revisão dos controles, combos e pulsar. Conferir o que já existe e completar apenas o necessário.
- [ ] Integrar e validar PS1.
- [ ] Integrar e validar PSP.
- [ ] Planejar os demais consoles conforme compatibilidade, desempenho e disponibilidade de motores.

Ordem confirmada pelo proprietário: primeiro estabilidade e testes físicos do APK 1.0.8; depois as melhorias gerais; em seguida PS1 e PSP; posteriormente os demais consoles e projetos avançados. As melhorias gerais não devem interromper a validação em andamento. Touch avançado, Martelo e multiplayer avançado ficam após a integração e os testes dos consoles. A ordem interna de cada grupo não está fechada.

## 2. Tela, vídeo e gráficos

Base confirmada em NES/SNES/N64: proporção Original (informada pelo núcleo ou derivada da resolução), 4:3 e Preenchimento; posição Centro/Topo/Base; filtro Original/Suavizado. Preferências nativas por jogo, console e geral. A interface WebView também oferece Automática, 4:3 e 16:9; isso não comprova que todos os motores aplicam essas opções.

- [ ] Unificar a configuração de proporção entre a interface e os motores compatíveis.
- [ ] Manter reconhecimento automático da proporção original como padrão.
- [ ] Adicionar 1:1, 5:4, 16:9, 16:10 e proporção personalizada, conforme o motor.
- [ ] Criar Editor de tela, inspirado no editor de controles: mover imagem, redimensionar livremente, ajustar tamanho por porcentagem, bloquear/desbloquear proporção e restaurar tamanho/posição originais.
- [ ] Preservar configurações gerais, por console e por jogo; oferecer opção de herdar padrão.
- [ ] Oferecer escala inteira de pixels para consoles clássicos quando aplicável.
- [ ] Avaliar shaders, filtros adicionais, VSync, frameskip e Vulkan/OpenGL conforme capacidade e compatibilidade de cada motor; evitar promessas universais.

## 3. Controles e entrada

### Pulsar ao toque (melhoria combinada e adiada)

- [ ] Configuração geral de intensidade: Desativado (100%), Suave (+5%), Padrão (+7%), Forte (+10%) e Muito forte (+15%).
- [ ] Aumentar visualmente o controle apenas durante a pressão; voltar ao tamanho original ao soltar ou cancelar.
- [ ] No direcional, pulsar somente a direção pressionada.
- [ ] Aplicar aos cinco modelos de direcionais/joysticks e aos demais botões compatíveis.
- [ ] Não alterar área de toque, posição, tamanho salvo ou mapeamento; evitar deformações e atrasos.
- [ ] Conferir comportamento nos motores nativos e na interface WebView; reaproveitar as opções existentes.

### Outras melhorias e revisões

- [ ] Revisar substituição de direcional por joystick e vice-versa; preservar os modelos disponíveis.
- [ ] Aperfeiçoar modo Touch e revisar multitoque, cancelamento e diagonais; limite físico depende do aparelho.
- [ ] Avaliar botões Turbo com frequência ajustável.
- [ ] Revisar perfis universais, por console e por jogo; o perfil universal não deve apagar os individuais.
- [ ] Revisar combos simultâneos e sequenciais (até seis comandos), sem regredir funções existentes.
- [ ] Validar mapeamento Bluetooth/USB dentro e fora dos jogos, conexão/reconexão e múltiplos controles.
- [ ] Revisar foco e navegação por controle remoto/controle físico em TVs.

## 4. Multiplayer e conectividade

- [ ] Completar multiplayer local e validar atribuição independente de jogadores; meta de até quatro controles físicos onde suportado. Conferido em 18/12/2026: há detecção/associação na interface, mas em main e no candidato 1.0.8 `runtime/retro/frontend.cpp` aceita somente a primeira porta; jogadores adicionais não chegam ao núcleo. Implementar roteamento por porta e testar no grupo futuro, sem alterar o candidato atual.
- [ ] Avaliar Multitap conforme o console.
- [ ] Planejar integração com Martelo, futuro aplicativo de controle remoto.
- [ ] Avaliar multiplayer por Wi-Fi local.
- [ ] Estudar Netplay/P2P, salas e convites, conforme suporte dos motores, latência, sincronização e segurança.

## 5. Tradução

- [ ] Aperfeiçoar o editor manual de traduções e a revisão de textos.
- [ ] Revisar fluxo de exportação/importação, ativar/desativar tradução, progresso e diagnósticos de VN/RPG Maker.
- [ ] Avaliar tradução offline e, separadamente, tradução de ROMs de consoles; depende do formato e viabilidade técnica.

## 6. Biblioteca e armazenamento

- [ ] Avaliar opção de aplicar a visualização escolhida a toda a biblioteca.
- [ ] Aperfeiçoar identificação de jogos por metadados e organização de arquivos associados.
- [ ] Adicionar capas/imagens de fabricantes e consoles conforme os respectivos motores estejam completos.
- [ ] Revisar cache, arquivos temporários e consumo de armazenamento.
- [ ] Validar backups, restauração e recuperação após reinstalação, inclusive no SD.
- [ ] Revisar desempenho da busca em bibliotecas grandes e importação ZIP/RAR4/RAR5/7z (inclusive senha e jogos de até cerca de 3 GB), sem perder cancelamento ou identificação confiável.


### Saves importados e visibilidade da pasta (ideias de 17/12)
- [ ] Adicionar terceira aba Importados ao painel Salvar & Carregar, independente do slot rápido e dos seis slots. Reconhecer arquivos com nomes arbitrários nas pastas Saves/Slots e importar manualmente de origem autorizada, sem confundir blobs internos `.data`, índices, miniaturas ou saves gerenciados com arquivos importáveis.
- [ ] Validar formato, identidade de jogo, versão/ABI do núcleo e integridade quando disponíveis; distinguir incompatível de identidade desconhecida. Nunca carregar automaticamente nem sobrescrever saves existentes. Ren'Py/pickle e outros formatos executáveis exigem tratamento seguro; compatibilidade entre emuladores não é garantida. Permitir copiar para slot após validação e confirmação, renomear/exportar/apagar com proteção do original.
- [ ] Configurações > Armazenamento > Visibilidade da pasta Forja: padrão oculto `Documents/.Forja`, alternativa visível `Documents/Forja`. Renomear somente a raiz, preservar o arquivo real `.nomedia` e todos os arquivos internos. Reconhecer ambas as formas, renovar a autorização SAF se necessário, revalidar caminhos e identidade de jogos, preservar saves, perfis, capas e histórico; nunca mesclar duas raízes existentes nem renomear durante jogo/backup/extração/busca. Testar reversão e falha de permissão, SD e reinstalação. Visibilidade em gerenciadores não garante remoção instantânea de mídias previamente indexadas.
- Estas duas ferramentas foram discutidas e ficam planejadas para grupo autorizado após as correções em curso; ainda não implementadas.

### Escaneamento não bloqueante — melhoria discutida após teste da 1.0.7

- [ ] Substituir o nome do arquivo/jogo em destaque por barra de progresso e porcentagem geral do escaneamento, com contagem de itens processados quando disponível. Na descoberta inicial, quando o total é desconhecido, mostrar progresso indeterminado; não inventar porcentagens nem indicar 100% antes do término.
- [ ] Permitir minimizar o progresso e continuar usando a interface, inclusive navegar na biblioteca e abrir jogos já disponíveis, sem cancelar a busca. Manter indicador de progresso acessível na opção **Arquivos** do menu inferior; tocar para consultar detalhes ou cancelar. Exibir conclusão, cancelamento ou erro com clareza.
- [ ] Avaliar descoberta rápida, inclusão incremental de jogos encontrados, cálculo de identidade SHA-256 em segundo plano e cache de arquivos inalterados, preservando a associação de saves e perfis. Não bloquear a biblioteca enquanto a identificação completa estiver pendente; impedir associações incorretas de dados.
- [ ] Reduzir concorrência de leitura e consumo de CPU durante jogos, especialmente no Moto E7. Validar em bibliotecas com cerca de mil jogos e VNs grandes; testar armazenamento interno e SD.
- [ ] O trabalho em segundo plano solicitado é dentro do aplicativo. Execução persistente com o aplicativo fechado é uma possibilidade separada, sujeita às restrições do Android e à autorização do proprietário.

## 7. Desempenho, compatibilidade e qualidade

- [ ] Avaliar redução do tamanho do APK sem remover componentes necessários ou licenças.
- [ ] Otimizar aparelhos mais fracos, especialmente Moto E7 / Android 10.
- [ ] Revisar diagnóstico copiável, captura de erros nativos e compatibilidade de vídeos nos motores.
- [ ] Testar celular, tablet e TV, incluindo paisagem, controles externos e armazenamento removível.
- [ ] Manter predefinições Leve/Padrão/Alta e configurações por jogo, console e geral onde aplicável.

## 8. Consoles de fases posteriores

Além de PS1 e PSP: GB/GBC/GBA, NDS/3DS, plataformas SEGA, Atari, PS2, GameCube e Java ME são possibilidades de etapas posteriores. A lista não implica suporte confirmado nem ordem definitiva. Avaliar requisitos de hardware e licenças antes de integrar.

## 9. Regras para próximas atualizações

- Preservar visual, organização e funções aprovadas do Forja/Hatchable v50.
- Manter o aplicativo gratuito, sem anúncios ou funções pagas.
- Agrupar alterações relacionadas em etapas completas; evitar microetapas e commits desnecessários.
- Não introduzir melhorias não autorizadas durante hotfixes.
- Priorizar correções e testes reais; aprovação de CI não substitui teste físico.
- Preservar assinatura permanente, compatibilidade de atualização, dados dos jogos e saves.
- Atualizar este arquivo quando houver uma ideia nova ou decisão; marcar como concluído somente após verificação apropriada.
- Não alterar o repositório antigo Forja sem autorização específica.

## Nota de escopo

Registro consolidado das conversas disponíveis e da lista de planejamento discutida. Não representa uma auditoria integral de todos os chats nem de todo o código. Itens de avaliação (por exemplo, shaders, Turbo, P2P e tradução de ROMs) são possibilidades, não compromissos de implementação. Revisar prioridades com o proprietário antes de iniciar cada atualização.
