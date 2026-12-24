# Configuração de CI

## Workflows ativos

Os workflows ativos ficam em `.github/workflows`. Os arquivos em `runtime/rpgm/legacy-source/.github/workflows` são fontes legadas e não são carregados pelo GitHub porque não estão no diretório raiz de workflows.

| Workflow | Disparos |
| --- | --- |
| `android-personal.yml` | `push` em `main` para arquivos relevantes e `workflow_dispatch` manual de emergência |
| `android-release.yml` | somente `workflow_dispatch` manual |
| `android-validation.yml` | `push` nas branches já configuradas, `pull_request` para `main` e `workflow_dispatch` |
| `forja-108-preflight.yml` | `push` na branch `forja/update-108` e `workflow_dispatch` |
| `translation-dependency-audit.yml` | `push` e `pull_request` para `main` com filtros de caminho, além de `workflow_dispatch` |
| `verify-signing.yml` | `push` em `main` para seus arquivos e `workflow_dispatch` |
| `vn-runtime-validation.yml` | `push` e `pull_request` para `main` com filtros de caminho, além de `workflow_dispatch` |

## APK pessoal e assinatura

O `push` em `main` do `android-personal.yml` usa `arm_only=true` e mantém a confirmação de uso pessoal já exigida pelo Gradle. O disparo manual continua disponível e exige `personal_use=true`; seu input `arm_only` continua aceitando `false` para incluir x86_64.

Pull requests são validados pelos workflows de teste e compilação, sem executar a assinatura com os secrets de release. O `android-release.yml` permanece manual porque `docs/release-review.json` ainda não contém revisão e aprovações de distribuição. Isso evita gerar um APK de release público automaticamente enquanto essas aprovações estiverem pendentes.

## Permissões

Os workflows mantêm `contents: read`. Os jobs `retention` que removem artefatos antigos recebem `actions: write` apenas no nível do job; os jobs de build e validação continuam com `contents: read`. Nenhum workflow ativo cria pull requests, portanto não é necessário conceder `pull-requests: write`.

## Retenção de artefatos

`actions/upload-artifact` controla o tempo de retenção, não a quantidade. O utilitário `.github/scripts/prune-artifacts.py` complementa essa configuração mantendo os cinco artefatos mais recentes de cada nome configurado em `FORJA_ARTIFACT_NAMES` após execuções bem-sucedidas que não sejam de pull request.

- APKs pessoais: retenção de 1 dia.
- APK de release: retenção de 7 dias, com limite de 5 artefatos.
- Inventários, relatórios VN e audits de tradução: retenção de 1 dia, com limite de 5 artefatos.
- Artefatos de pull request não são deletados pelo utilitário; eles expiram pela retenção configurada.

A alteração não apaga artefatos já existentes. Para simular a limpeza sem deletar nada, execute `python3 .github/scripts/prune-artifacts.py --dry-run` com `GITHUB_REPOSITORY`, `FORJA_ARTIFACT_NAMES` e a autenticação do `gh` configuradas.
