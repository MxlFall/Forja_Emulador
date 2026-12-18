# Revisão de dependências do tradutor offline — 14/12/2026

Estado atual (18/12/2026): **SDK integrado ao candidato para uso pessoal; distribuição pública permanece bloqueada**. ML Kit 17.0.3, OkHttp 4.12.0 e Okio 3.6.0 fazem parte do inventário/lock de produção. A CI integrada 50278094973 passou nas verificações APK, lock, OSV e instrumentação (presença das classes, sem testar download ou qualidade dos modelos). A revisão de avisos e termos para distribuição pública segue pendente. O fluxo pessoal exige autorização, certificado permanente e proteção do artefato. As anotações anteriores de não integração descrevem o estado antes da decisão de integração interna de 14/12, não o estado atual.

## Evidência examinada

- CI 49418660667: compilação isolada Android aprovada.
- Artefato 16821573004: SHA-256 52ade288f3c54f7e95798240f95aa96c24e2b3a98c46f27a6508446a94f84aef, verificado localmente.
- Inventário Android: 61 registros, 57 coordenadas Maven distintas.
- Consulta OSV: no-known-matches, tanto no inventário inicial quanto no Android. Não comprova ausência de vulnerabilidades.

## Classificação dos POMs

- 51 coordenadas declaram Apache 2.0. O artefato não contém os textos LICENSE/NOTICE correspondentes; obter textos e avisos de origem exata e conferir antes de aprovar.
- com.google.android.gms:play-services-base:18.5.0, play-services-basement:18.4.0 e play-services-tasks:18.2.0 declaram Android Software Development Kit License (https://developer.android.com/studio/terms.html).
- com.google.mlkit:common:18.11.0 e com.google.mlkit:translate:17.0.3 declaram ML Kit Terms of Service (https://developers.google.com/ml-kit/terms).
- com.google.guava:listenablefuture:1.0 não declara licença no POM obtido. Confirmar licença e avisos da versão exata.

## Decisão e bloqueios

A compilação e a classificação de metadados foram realizadas. A leitura dos termos atuais do fornecedor e dos textos completos de licença não foi possível neste atendimento, pois a navegação web está indisponível. A declaração de licença no POM não equivale a revisão de todos os avisos. Não alterar o lock de produção, não desativar os controles de distribuição e não declarar o tradutor integrado. Revisar direito de redistribuição, tratamento de dados técnicos e avisos aplicáveis antes da inclusão no APK.

A revisão documental não requer recompilar os motores. A validação Android 49418334212 é independente e continua válida para o código a que se refere.

## Pesquisa aprofundada e integração interna — 14/12/2026

O relatório "Revisão de Licenças do Tradutor Offline (Forja Emulador)" revisou termos ML Kit/Google APIs e Android SDK, Apache 2.0, ListenableFuture e privacidade. Não identificou impedimento geral ao uso integrado em APK Android independente, condicionado aos termos. Preservar avisos proprietários e textos Apache/NOTICE aplicáveis, não redistribuir modelos avulsos, informar métricas e atualizações. Fontes: https://developers.google.com/ml-kit/terms , https://developers.google.com/terms , https://developer.android.com/studio/terms.html , https://policies.google.com/privacy . O relatório não contém todos os textos versionados dos artefatos transitivos; aprovação de distribuição não concedida.

Integração interna: 57 hashes Android observados combinados com oito módulos de arquivos; duplicatas idênticas consolidadas e divergentes rejeitadas. Fornecedor original adaptado incorporado, permissão de download, aviso de privacidade e atribuição, verificação no DEX. Coleta e revisão dos avisos exatos ainda obrigatórias na validação geral. Nenhum modelo avulso no APK. Testar em aparelho com modelos instalados e rede desligada antes de afirmar funcionamento offline.
