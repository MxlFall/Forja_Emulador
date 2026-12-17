# Catálogo de ROMs — 1.0.8

A integração aceita um catálogo offline opcional em `app/src/main/assets/metadata/rom-catalog-v1.tsv`. Nenhum banco de terceiros ou registro comercial foi incluído nesta rodada. Antes de incorporar dados reais, verificar fonte, licença, versão, integridade e condições de redistribuição. ClassicBoy é apenas referência funcional; não copiar o banco do APK.

Formato UTF-8, primeira linha exatamente `forja-rom-catalog-v1`, demais linhas com quatro campos separados por TAB: sistema (nes/snes/n64), SHA-256 minúsculo de 64 dígitos, título, versão (pode ser vazia). Limites: 8 MiB, 60 mil registros, título/versão até 256 caracteres. Conflitos na mesma chave são omitidos. Índice ausente ou inválido mantém metadados internos ou nome do arquivo.

SHA corresponde à identidade já usada no Forja: bytes integrais NES/SNES e imagem normalizada Z64 para N64. Não é CRC32, nem SHA de PRG/CHR sem cabeçalho. Não converter catálogos CRC diretamente para SHA; criar correspondência por método verificável e licenciado. A consulta não altera identidade, saves, slots ou arquivos. Nomes e versões editados manualmente mantêm prioridade. A inclusão de capas licenciadas e catálogos completos, suporte de arquivos compactados antes da extração e formatos alternativos equivalentes continuam pendentes.

Validação: teste de reconciliação JS isolado passou; parser Java, integração e testes físicos pendentes. Nenhum APK gerado.
