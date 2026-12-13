# Base da migração — Hatchable v50

A interface é a implementação original HTML/CSS/JS, não uma recriação Android. O aplicativo inicial usa WebView com origem HTTPS local e lê os assets incluídos no APK; não depende do site. Os estilos foram importados sem alteração, assim como o catálogo e os 494 desenhos dos controles.

## Pendências antes do primeiro APK
- Confirmar a licença de distribuição da marca Saltblack Combat. O SVG original permanece no Hatchable privado e deverá ser fornecido em private-assets/forja-wordmark.svg. A etapa de preparo reinserirá exatamente o SVG no ponto original. A versão release fica bloqueada se o arquivo estiver ausente.
- Os PNGs do ícone e forja-original.webp não foram disponibilizados em bytes pela leitura do conector. O SVG original do ícone foi copiado e convertido para VectorDrawable; o pacote original de controles contém a arte do botão Forja. Recuperar os arquivos binários faltantes antes da validação visual definitiva.
- Configurar e fazer backup da nova chave permanente, fora do repositório. As variáveis de assinatura são KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS e KEY_PASSWORD. Nenhuma release sem chave.
- Confirmar compilação e comparação visual lado a lado em Android 10. Nenhum APK foi gerado.
- Integrar acesso real a pastas, armazenamento nativo, arquivos, controles físicos, navegação e orientação. As funções web são a referência, não uma garantia de compatibilidade Android.
- Somente após aprovação dessa etapa, migrar VN, RPG Maker e tradução do projeto anterior. Não adicionar motores agora.
