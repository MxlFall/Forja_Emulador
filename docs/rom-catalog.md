# Catálogo offline de títulos do Forja 1.1.2

O aplicativo inclui 19.626 registros de NES, SNES, Nintendo 64, Game Boy, Game Boy Color e Game Boy Advance. O catálogo fornece títulos e algumas revisões. Não inclui jogos nem imagens. Uma edição manual do nome ou da versão continua tendo prioridade.

Os metadados vêm de [Libretro Database e No-Intro](https://github.com/libretro/libretro-database/tree/2e90a30e1d9c97d254d4a8cf1a73c0c92a33c6d8/metadat/no-intro). O Forja selecionou seis plataformas, normalizou títulos, separou revisões e descartou chaves ambíguas. O catálogo adaptado mantém a licença [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). A cópia da licença acompanha o aplicativo em `assets/licenses/libretro-database-CC-BY-SA-4.0.txt`.

## Reprodução

Execute `python3 scripts/build-rom-catalog112.py --check` para verificar a reprodução do TSV com as fontes fixadas pelo script. A opção `--cache DIRETÓRIO` lê os seis arquivos locais por sigla de sistema e extensão `.dat`. Cada origem é conferida por SHA-256 antes da conversão.

## Consulta e compatibilidade

O arquivo `app/src/main/assets/metadata/rom-catalog-v1.tsv` usa UTF-8, cabeçalho `forja-rom-catalog-v1` e campos separados por tabulação. Cada registro contém sistema, chave, título e versão. A versão pode ser omitida em chaves com prefixo `sha1:`. Limites de 8 MiB, 60 mil registros e 256 caracteres por campo de título ou versão.

O vínculo com a pasta de dados continua sendo o sistema e o SHA-256 do jogo. A consulta testa essa identidade primeiro e depois o identificador do catálogo, calculado durante a mesma leitura. Apenas a consulta de título pode ignorar o cabeçalho de copiador do SNES. O N64 usa a ordem de bytes Z64. Uma cópia modificada ou uma edição ausente pode não coincidir com o catálogo. Nesse caso o Forja usa os metadados disponíveis ou o nome do arquivo. Arquivos compactados recebem a identificação do conteúdo após a extração.
