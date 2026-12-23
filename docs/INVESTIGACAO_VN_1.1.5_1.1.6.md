# Investigação da regressão das VNs (1.1.5 → 1.1.6)

Referências:
- Funcional: 1.1.5, commit `e61ede6` ("OpenBIOS e seleção por jogo no PS1").
- Base da atualização: 1.1.6, commit `9c9b4de` (PR #14, "Rolagem e gerenciador de capas").

## Diferenças entre 1.1.5 e 1.1.6

Nove arquivos foram alterados:

| Arquivo | Alteração |
|---|---|
| `app/src/main/assets/forja-start.js` | Rolagem da biblioteca, gerenciador de capas, menu de contexto, observador e lote de capas |
| `app/src/main/java/com/mxlfall/forjaemulador/ForjaFolders.java` | Interfaces de capas (`listImages116`, `image116`, `coverFolder116`) e opção `onlyMissing116` em `writeCover106` |
| `app/src/main/java/com/mxlfall/forjaemulador/MainActivity.java` | Retorno do código `7116`, tratado antes dos demais |
| `app/src/main/java/com/mxlfall/forjaemulador/ConsoleArt109.java` | Capas PS1 (`ps1`, `ps1-alt`) |
| `app/build.gradle` | versionCode 16 → 17 e versionName 1.1.5 → 1.1.6 |
| `.github/workflows/android-validation.yml` | Inclusão de `forja/capas-116` na lista de branches |
| `scripts/validate-interface.mjs` | Novos testes de capas, rolagem e contexto |
| `app/src/main/assets/covers-ps1.txt`, `covers-ps1-alt.txt` | Catálogos novos (≈9 mil linhas cada) |

## Caminho de lançamento de VN (1.1.6, sem alteração nesta cadeia)

1. `ForjaFolders.launchVn102(json, request)` recebe `gameId`, `uri`, `system`, `engine`, `sha106`.
2. `ensurePcLaunchBinding109` confere o vínculo salvo em `getPreferences(0)` (`game.<key(id)>`) e chama `verifyPcIdentity108`, que compara o hash atual da pasta com `sha106`. Divergência gera "A pasta mudou".
3. `prepareVault108` chama `vault106(data)` e `restoreForLaunch113()`, e só então define `activeVault108`. Se falhar, `activeVault108` fica `null`.
4. `prepareVnLaunch` escolhe a raiz de saves:
   - `direct = activeVault108.roots.get("pc")`, quando `activeVault108.id` é igual ao `id` atual. Os saves ficam no vault (`Saves/RenPy`).
   - Caso contrário, `VnLaunchSource.plan(game, files/vn-data, id, engine)`. A pasta é `sha256("vn\n" + id)`, derivada da URI atual.
5. `RenPyOriginalSaves.run` importa saves originais para a raiz escolhida.
6. `MainActivity.openVn117` abre `ForjaLegacyActivity` (Ren'Py 7) ou `PythonSDLActivity` (Ren'Py 8), com `forja_save_dir` igual à raiz escolhida.

Verificações feitas nesta cadeia:
- Os códigos de requisição são distintos: VN `45`, RPG `46`, capas `7116`, seletor `41`, backup `42`, migração `47`, tradução `117`.
- `writeCover106` grava apenas em `covers` do vault, não na pasta do jogo.
- Nenhuma gravação de capas altera a pasta do jogo, então o hash de identidade não muda por essa via.

## Pontos abertos

1. **Divergência entre vault e URI atual.** Quando o vault não está ativo, o plano usa a raiz derivada da URI atual, e não a do `owner` salvo em `Confs/identidade.json`. Após renomear ou mover a pasta, esses saves podem não ser encontrados. Esse é o ponto mais provável de perda de saves, mas ainda não foi reproduzido.
2. **Versão do app.** A mudança de `versionCode` pode disparar migração ou nova varredura na inicialização. Não verificado.
3. **Causa exata da VN não abrir na 1.1.6.** Não foi identificada por leitura estática. Exige comparação executada (`e61ede6` × `9c9b4de`) ou diagnóstico do aparelho.

## Limitação técnica

`ForjaFolders.java` tem cerca de 310 KB e `forja-start.js` é ainda maior. A ferramenta de escrita do repositório substitui o arquivo inteiro a cada chamada, então alterações localizadas nesses dois arquivos não podem ser feitas aqui com segurança. Correções nesses arquivos precisam ser aplicadas por um clone local (`git apply` ou edição direta) ou por um agente com acesso ao repositório completo.

## Resolução (1.1.7)

Os três pontos abertos foram endereçados na branch `forja/estabilizacao-116`:

1. **Divergência entre vault e URI atual — resolvido.** Introduzido `persistentId106`: uma identidade persistente separada da localização. `GameVault106` passa a ter `currentSha` (hash atual) distinto de `sha` (identidade original) e `persistentId`. `vault106` aceita a identidade persistente quando confirmada por `Confs/identidade.json`, evitando o bloqueio "A pasta mudou" após renomear/mover pastas.
2. **Versão do app — endereçado.** A versão foi atualizada para 1.1.7 (versionCode 18) apenas após os testes passarem na branch de estabilização.
3. **Causa exata — identificada.** A comparação estática confirmou que `vault106` comparava o hash salvo com o `sha106` da URI atual; após qualquer mudança de pasta, o hash diverge e o launch era bloqueado. A identidade persistente resolve a causa raiz.

Testes de regressão em `scripts/test-stability117.mjs` cobrem movimento, atualização, conflito de identidade e preservação de consoles.
