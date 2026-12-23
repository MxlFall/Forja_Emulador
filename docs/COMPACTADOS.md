# Leitores de compactados — revisão pendente

Origem: MxlFall/Forja, branch forja-rebuild, commit 4611f30fb3eddaa545845ca2437b37ed546be71e, app/build.gradle, ForjaRarImport.java, ForjaSevenZipImport.java e ForjaRar5Import.java. Nenhum arquivo do repositório antigo foi alterado.

Versões reutilizadas para validação interna: Apache Commons Compress 1.27.1 (Apache-2.0), XZ for Java 1.10 (public domain), Junrar 7.5.5 (termos UnRAR-derived; somente leitura, sem recriar compressor). Identificações preliminares, não uma auditoria dos textos de licença dos artefatos. Antes de distribuir: conferir licenças/NOTICE e dependências transitivas, revisar avisos de segurança atuais e atualizar versões se necessário, validar APK e casos malformados. preReleaseBuild bloqueado enquanto essa revisão não estiver concluída.

RAR5 do projeto anterior usa libarchive/JNI; não presumir que Junrar suporta RAR5. Recuperar fonte e processo de build verificável, revisar licença e ABIs. Não adicionar binários desconhecidos. Senhas e multipartes não incluídos nesta rodada. Nenhum motor integrado.

## RAR5 recuperado
O script tools/build_rar5.sh e runtime/rar5/forja_rar5.c do Forja anterior foram localizados e adaptados. A compilação interna busca a revisão exata 68acf70c1fb6e490e45bbd0c29590945c29a069d do libarchive, fixa NDK 27.2.12479018, inclui COPYING no APK e confere as três ABIs. A versão e os avisos de segurança ainda devem ser revisados antes de distribuir. RAR5 selecionado pela assinatura do arquivo, sem novos motores. A proteção por senha e testes de amostras reais ainda faltam. A compilação da nova integração não foi confirmada no momento do commit.

CI 49131029490: libarchive compilou, mas a ligação armeabi-v7a falhou por divergência entre API 29 do CMake e API 23 do clang (__write_chk, nl_langinfo). Ajustado clang armeabi-v7a para API 29, sem remover proteções do linker. Revalidação pendente.

## Senhas (validação interna)
Zip4j 2.11.5 (licença declarada Apache-2.0, conferir artefato e segurança antes de release) é candidato para leitura ZIP comum, ZipCrypto e AES. Commons Compress recebe senha para 7z e Junrar para RAR4 com cabeçalhos legíveis. Cabeçalhos RAR4 cifrados e RAR5 cifrado continuam sem suporte; multipartes não incluídos. Não persistir senha ou incluí-la em JSON de catálogo, manifesto, logs ou backup. A ponte WebView usa String transitória inevitável; o array nativo é zerado ao final. Não reutilizar senha entre operações nem afirmar limpeza garantida de todas as cópias de memória. A compilação e testes de criptografia ainda não foram confirmados. CI 48 confirmou o leitor RAR5 sem senha.

## Validação unificada 5I
Testes JVM com fixtures geradas de RAR4/RAR5 armazenados, 7z, ZIP64 e ZIP criptografado. A CI compila o adaptador JNI também para host e executa a mesma rotina de leitura, inclusive fluxo ZIP de 3 GiB em destino de teste sem gravar arquivo extraído e teste 7z com senha quando o gerador de amostra estiver disponível. Os testes não equivalem à validação SAF física nem cobrem todos os métodos RAR. A revisão de avisos de segurança atuais não foi realizada (busca externa indisponível), a release continua bloqueada. Sem novo leitor de RAR5 criptografado.

CI 50: falha em CorruptHeaderException (Invalid End Archive Header) da fixture RAR4. Corrigido ENDARC_HEAD com flag 0x4000 e CRC correspondente. Amostras normais RAR4 e RAR5 foram lidas localmente pela libarchive até EOF e o conteúdo conferiu byte a byte; Junrar e os demais testes aguardam nova CI. Adicionados casos de CRC alterado nos dois RARs. O teste de 3 GiB refere-se ao tamanho descompactado em fluxo, não a um compactado físico de 3 GiB.

CI 51 confirmou as amostras normais RAR4/RAR5/ZIP64 e rejeitou RAR4 com CRC alterado, mas aceitou RAR5 com dados corrompidos. Agora o leitor verifica os CRC32 dos cabeçalhos RAR5 em Java, compara os nomes/tamanhos com o índice JNI e usa o CRC32 original no fluxo de extração. RAR5 não vazio que contenha apenas hash BLAKE2sp (sem CRC32) será recusado por segurança até existir verificador independente. Não desativar os testes negativos. Revalidação pendente; não afirmar que criptografia RAR5 foi resolvida.

CI 52 concluída com sucesso: RAR4/RAR5/ZIP64/7z, ZIP AES, ZIP_STANDARD, 7z protegido, fluxo ZIP de 3 GiB e rejeições passaram. RAR criptografado completo e BLAKE2sp sem CRC32 ainda não disponíveis. Auditoria atual de licenças/vulnerabilidades e testes físicos pendentes. Grupo 6A avança manutenção segura de armazenamento sem concluir essas pendências.

CI 53 aprovada, incluindo manutenção seletiva de armazenamento. Grupo 6B preserva formato JSON de backups e adiciona transporte em blocos e limite de 32 MiB; ver PROGRESSO.md. Não resolve o RAR protegido nem substitui auditoria e testes físicos.
