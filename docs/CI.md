# Configuração de CI

## Workflows ativos

Os workflows ativos ficam em `.github/workflows`. Os arquivos em `runtime/rpgm/legacy-source/.github/workflows` são fontes legadas e não são carregados pelo GitHub porque não estão no diretório raiz de workflows.

| Workflow | Disparos |
| --- | --- |
| `android-personal.yml` | `push` em `main` para arquivos relevantes e `workflow_dispatch` manual de emergência |
| `android-release.yml` | somente `workflow_dispatch` manual |
| `android-validation.yml` | `push` nas branches já configuradas, `pull_request` para `main` e `workflow_dispatch` |
| `forja-108-preflight.yml` | `push` na branch `forja/update-108` e `workflow_dispatch` |
| `translation-dependency-audit.yml` | `push` com filtros de caminho em qualquer branch, `pull_request` para `main` e `workflow_dispatch` |
| `verify-signing.yml` | `push` em `main` para seus arquivos e `workflow_dispatch` |
| `vn-runtime-validation.yml` | `push` em `main` com filtros de caminho, `pull_request` para `main` e `workflow_dispatch` |

## APK pessoal e assinatura

O `push` em `main` do `android-personal.yml` usa `arm_only=true` e mantém a confirmação de uso pessoal já exigida pelo Gradle. O disparo manual continua disponível e exige `personal_use=true`; seu input `arm_only` continua aceitando `false` para incluir x86_64. Não há trigger de `pull_request` nem de `push` em outras branches, e o job também valida `github.ref` antes de gerar o APK.

Pull requests são validados pelos workflows de teste e compilação, sem executar a assinatura com os secrets de release e sem publicar artefatos. O `android-release.yml` permanece manual porque `docs/release-review.json` ainda não contém revisão e aprovações de distribuição. Isso evita gerar um APK de release público automaticamente enquanto essas aprovações estiverem pendentes.

## Nomes de APKs e artefatos

Os APKs usam `Forja-v<versionName>-<variante>-<ARM64|UNIVERSAL>.apk`. A variante `personal` aparece como `pessoal`; builds universal incluem x86_64 e builds `arm_only` incluem apenas as ABIs ARM. Os artefatos de APK e o ZIP pessoal incluem a versão e a arquitetura no nome. A retenção agrupa esses nomes por família, incluindo os nomes legados, para não criar um limite separado para cada versão.

## Permissões

Os workflows mantêm `contents: read`. Os jobs `retention` recebem `actions: write` apenas no nível do job e somente após sucesso em `push` para `main` ou `workflow_dispatch` em `main`. Os jobs de build e validação continuam com `contents: read`. Nenhum workflow ativo cria pull requests, portanto não é necessário conceder `pull-requests: write`.

## Retenção de artefatos

`actions/upload-artifact` controla o tempo de retenção, não a quantidade. O utilitário `.github/scripts/prune-artifacts.py` complementa essa configuração com uma política conservadora:

- Pull requests não publicam artefatos e não contornam o limite por uploads temporários.
- Os cinco artefatos mais recentes de cada nome exato configurado em `FORJA_ARTIFACT_NAMES` são sempre preservados.
- Opcionalmente, `FORJA_ARTIFACT_GROUPS` usa entradas `grupo=padrao[|padrao...]` para agrupar nomes versionados e legados na mesma retenção; os cinco são preservados por grupo.
- Artefatos além desse conjunto só são removidos depois de cumprir o prazo configurado em `FORJA_ARTIFACT_RETENTION_DAYS` e o `expires_at` do GitHub. Durante a janela de retenção, pode haver temporariamente mais de cinco para evitar exclusão prematura.
- A limpeza com permissão de escrita só executa após sucesso em `push` para `main` ou `workflow_dispatch` em `main`.
- Uploads de pushes em branches diferentes de `main`, quando existem, ficam apenas com a retenção por tempo e não recebem limpeza com permissão de escrita.

Os prazos configurados são: APKs pessoais de 1 dia, APK de release de 7 dias e inventários, relatórios VN e audits de tradução de 1 dia.

A alteração não apaga artefatos já existentes. Para simular a limpeza sem deletar nada, execute `python3 .github/scripts/prune-artifacts.py --dry-run` com `GITHUB_REPOSITORY`, `FORJA_ARTIFACT_NAMES` ou `FORJA_ARTIFACT_GROUPS`, `FORJA_ARTIFACT_RETENTION_DAYS` e a autenticação do `gh` configuradas.
