# Java ME · inicialização e teclado

Base do Forja 1.1.20 em `75ae395d`. Correção restrita ao Java ME, sem migração de dados ou mudança de versão.

## Diagnóstico

O conversor DEX aceitava os cinco JARs. Isso deixava passar referências a classes e métodos ausentes até a carga da classe ou a primeira chamada. Além disso, alguns MIDlets chamam `getResourceAsStream` por meio de uma classe do sistema como `String`. Nesse caso, o carregador do jogo não era consultado. No ensaio local anterior à correção, Velozes & Furiosos 6 continuou enviando quadros pretos e Zombie Infection encontrou uma referência nula durante o desenho. A mensagem do aparelho, por si só, não identifica qual jogo apresentou cada falha.

O conversor agora redireciona essa chamada para os recursos da própria suíte em memória. O arquivo original continua intacto. Foram adicionados enumeração de registros RMS, retângulos arredondados, operações de sprites, chamadas da Nokia e composição ortográfica de sprites M3G. O processo segue isolado. A tela de erro oferece um diagnóstico copiável com etapa da execução, versão do Android, resolução e indicação de imagem recebida.

## Ensaios com arquivos autorizados

O ensaio local usou uma JVM com permissões restritas, adaptador gráfico em memória e áudio indisponível. Em cada inicialização foram enviados OK, as duas teclas de função, 5, 2, 8 e cima em dois ciclos. A tabela registra uma execução de cerca de 13 segundos por título. Um quadro conta como visível se mais de dez amostras RGB em uma grade de passo 7 forem diferentes de preto. A última coluna conta as variações do resumo das amostras, incluindo a primeira imagem. Uma animação também pode produzir variações sem intervenção do usuário.

| Jogo | Versão | Quadros visíveis / recebidos | Variações |
|---|---|---:|---:|
| Velozes & Furiosos 6 | 1.1.2 | 269 / 271 | 15 |
| X-Men Origins Wolverine | 4.10.83 | 150 / 178 | 13 |
| Xango Tango | 1.0.0 | 264 / 264 | 36 |
| XIII 2 | 1.0.4 | 130 / 130 | 18 |
| Zombie Infection | 1.0.8 | 218 / 218 | 45 |

A conferência das 122 referências distintas a membros de Java ME e Nokia encontrou assinaturas correspondentes. As cinco suítes e três amostras anteriores converteram para DEX. Os arquivos privados e o adaptador experimental ficaram fora do repositório.

## Regressão reproduzível

O fluxo `midp-quick162.yml` usa um programa próprio em processo isolado nos emuladores Android 10 e 13. O teste independente inclui uma tela preta que aguarda o toque em OK. A verificação exige imagem, atalhos no topo, ausência de sobreposição em ambas as orientações, captura PNG com pixels esperados, tecla 5 e persistência RMS após fechar e abrir. O programa da validação geral segue direto para a imagem, pois só o teste independente inclui o recurso `wait.bin`.

Os testes locais de geometria cobrem os seis modos de vídeo, sete tamanhos de tela, seis densidades, duas orientações e treze ajustes do teclado. Os testes de RMS cobrem filtros, ordenação, atualização, reabertura, exclusão, falha de escrita e truncamento.

## Limites

Falta testar os cinco jogos no Android físico, incluindo áudio, resposta aos comandos e fases jogáveis. O suporte M3G cobre apenas as operações de composição 2D implementadas. O player Android continua sem controle MIDI por canal ou de andamento e devolve null para esses controles opcionais. O aplicativo de teste é descartável e não usa a assinatura permanente.
