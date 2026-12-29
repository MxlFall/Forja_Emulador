# Saves e slots na versão 1.1.16

Cada jogo mantém uma pasta em `- Dados dos Jogos`. O Forja conserva os nomes e a estrutura que os motores usam para abrir os dados existentes.

| Motor | Arquivos em uso | Ao salvar na mesma posição |
|---|---|---|
| Ren’Py | `Saves/RenPy/RenPy7` ou `Saves/RenPy/RenPy8`, cada um com seus próprios Saves e Slots | O motor grava na mesma posição. A cópia do slot recebe o nome escolhido no menu. |
| RPG Maker | `Saves/RPG Maker` | MV e MZ substituem a mesma chave. XP, VX e VX Ace publicam o novo índice antes de descartar a cópia anterior. |
| NES, SNES, GB, GBC, GBA, N64 e PS1 | `Saves/Retro` | O estado e a miniatura passam a usar o novo índice. Só depois disso o Forja remove o par substituído. |
| PSP | `Saves/PSP` | O jogo controla o Memory Stick. Um slot do Forja já ocupado recebe o novo estado por substituição atômica. |

## Arquivos de recuperação

As pastas superiores `Saves` e `Slots` também recebem arquivos de recuperação com extensão `.data`. O índice registra a integridade e o destino de cada arquivo. O nome de um slot pode aparecer como `RenPy8 - Slot 1 - Ato 2 [identificador].data`. O identificador distingue nomes iguais e permite concluir a gravação antes de remover a versão anterior. Os índices antigos com nomes de 64 caracteres continuam legíveis.

A gravação confirmada de uma posição em uso mantém uma cópia recuperável atual. O Forja confere os índices antes de excluir arquivos substituídos. Arquivos ainda referenciados por uma recuperação protegida, arquivos avulsos, saves automáticos distintos do próprio jogo e estados antigos sem vínculo comprovado permanecem no aparelho. Os relatórios temporários do Ren’Py deixam de entrar nas novas cópias de progresso.

Renomeie pelo menu do jogo. Para transferir a biblioteca, preserve toda a pasta do jogo, inclusive seus índices. Mover ou apagar arquivos à mão pode impedir a restauração.
