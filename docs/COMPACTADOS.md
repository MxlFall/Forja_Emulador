# Leitores de compactados — revisão pendente

Origem: MxlFall/Forja, branch forja-rebuild, commit 4611f30fb3eddaa545845ca2437b37ed546be71e, app/build.gradle, ForjaRarImport.java, ForjaSevenZipImport.java e ForjaRar5Import.java. Nenhum arquivo do repositório antigo foi alterado.

Versões reutilizadas para validação interna: Apache Commons Compress 1.27.1 (Apache-2.0), XZ for Java 1.10 (public domain), Junrar 7.5.5 (termos UnRAR-derived; somente leitura, sem recriar compressor). Identificações preliminares, não uma auditoria dos textos de licença dos artefatos. Antes de distribuir: conferir licenças/NOTICE e dependências transitivas, revisar avisos de segurança atuais e atualizar versões se necessário, validar APK e casos malformados. preReleaseBuild bloqueado enquanto essa revisão não estiver concluída.

RAR5 do projeto anterior usa libarchive/JNI; não presumir que Junrar suporta RAR5. Recuperar fonte e processo de build verificável, revisar licença e ABIs. Não adicionar binários desconhecidos. Senhas e multipartes não incluídos nesta rodada. Nenhum motor integrado.
