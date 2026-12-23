# Investigação da regressão das VNs (1.1.5 → 1.1.6)

Referências:
- Funcional: 1.1.5, commit `e61ede6` ("OpenBIOS e seleção por jogo no PS1").
- Base da atualização: 1.1.6, commit `9c9b4de` (PR #14, "Rolagem e gerenciador de capas").

## Diferenças entre 1.1.5 e 1.1.6

Nove arquivos foram alterados:

| Arquivo | Alteração |
|---|---|
| `app/src/main/assets/forja-start.js` | Rolagem da biblioteca, gerenciador de capas, manipulação de contexto, observador e lote de capas |
| `app/src/main/java/com/mxlfall/forjaemulador/ForjaFolders.java` | Novas interfaces de capas (`listImages116`, `image116`, `coverFolder116`) e opção `onlyMissing116` em `writeCover106` |
| `app/src/main/java/com/mxlfall/forjaemulador/MainActivity.java` | Retorno do código `7116`, antes dos demais |
| `app/src/main/java/com/mxlfall/forjaemulador/ConsoleArt109.java` | Capas PS1 (`ps1`, `ps1-alt`) |
| `app/build.gradle` | versionCode 16 → 17 e versionName 1.1.5 → 1.1.6 |
| `.github/workflows/android-validation.yml` | Inclusão de `forja/capas-116` na lista de branches |
| `scripts/validate-interface.mjs` | Novos testes de capas, rolagem e contexto |
| `app/src/main/assets/covers-ps1.txt`, `covers-ps1-alt.txt` | Catálogos novos (≈9 mil linhas cada) |

## Verificações feitas

- Nenhum dos nove arquivos altera diretamente `VnLaunchSource`, `GameVault106`, `LocalGameDiscovery121`, `PcGameValidator` ou as activities do Ren'Py (`org.renpy.android.ForjaLegacyActivity` e `PythonSDLActivity`).
- Os códigos de requisição são distintos: VN `45`, RPG `46`, capas `7116`, seletor de pastas `ForjaFolders.REQUEST`.
- A versão alterada em `build.gradle` pode afetar qualquer lógica que compare `versionCode` ou `installedVersion()` na inicialização. Esse ponto ainda não foi verificado.

## Pontos de identidade observados

- `GameVault106` vincula a pasta ao jogo por `Confs/identidade.json` (sistema, SHA-256, `owner` e aliases de URI SAF).
- `VnLaunchSource.plan()` deriva o diretório privado de saves e slots do SHA-256 de `"vn\n" + id`. Quando `id` é a URI atual, uma mudança de URI pode apontar para uma base privada diferente da que contém os saves.
- A gravação de capas da 1.1.6 chama `vault106()`, o que pode criar ou vincular o diretório de um jogo antes de ele ser aberto. Esse é um efeito indireto a verificar.

## Pendências

1. Rastrear o caminho completo do clique na biblioteca até `openVn117`, incluindo onde `plan()` recebe `id` e de qual fonte.
2. Verificar se a gravação de capas pela 1.1.6 cria ou altera vínculos em jogos VN.
3. Verificar se a mudança de `versionCode` dispara migração ou varredura na inicialização.
4. Validar em build comparativo (`e61ede6` × `9c9b4de`) com o mesmo teste de VN.
