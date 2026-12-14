# Preparação da distribuição v0.3.0 (RGSS)
 
Estado: laboratório funcional em Android virtual; distribuição ainda não autorizada por esta revisão.

## Requisitos técnicos
- APK universal com Ren'Py 7/8 e RGSS em arm64-v8a, armeabi-v7a e x86_64; executar smoke no APK combinado.
- Variante de distribuição: retirar atividades exportadas de fixtures, recursos de teste e flag debuggable; manter atividade RGSS não exportada, processo próprio, ícones originais, saves separados.
- Confirmar versão, applicationId com.mxlfall.forja e certificado SHA-256 da alpha6/alpha7; não trocar chave.
- Regressão VN em Android e testes em aparelho ARM com jogos próprios ou autorizados.

## Fontes e licenças
- mkxp-z Android: GPLv3, upstream fixado em 88d16d3fbce67e74a0d219e2ab9e81588184b1a2.
- tools/rpgm-source-lock.json identifica as 13 dependências Git, submódulos e libiconv; tools/rpgm_source_audit.py verifica. Run 47549258927 aprovou.
- O código do Forja que modifica fontes, gera configurações, isola SDL/JNI e compila/instala o motor está no repositório. Preservar revisão exata e scripts de build.
- Preparar fonte correspondente do binário específico, avisos efetivamente aplicáveis e instruções de reconstrução, inclusive fontes das bibliotecas vinculadas, patches, arquivos de interface e scripts. Verificar também componentes Ren'Py, recursos e licenças de terceiros.
- Confirmar com o titular do Forja os termos compatíveis para a obra combinada e a forma de entregar fontes aos destinatários. Não presumir autorização para relicenciar o código, tornar repositório público ou publicar materiais de terceiros. Distribuição de software GPL não implica automaticamente publicar um repositório na internet; obrigações dependem da forma de distribuição e das partes envolvidas.
- A assinatura de produção não contém nem fornece chave privada no pacote de fontes. O certificado público pode ser usado para conferir atualização.
- Não marcar este checklist como aprovação jurídica ou licença concedida; o inventário é técnico.

## Candidato privado do titular
A compilação universal 47599927732 passou os três smoke tests x86 com todos os motores e ABIs embalados. O candidato privado usa a mesma construção nativa e uma atividade RGSS interna sem entradas de fixtures, sem recursos sintéticos e sem debuggable. A Release em rascunho é restrita ao repositório privado do titular, para teste pessoal; não autoriza distribuição a terceiros. O snapshot inclui fontes RGSS originais, dependências fixadas e scripts do Forja, além de avisos nativos. Não constitui declaração de fonte correspondente completa, especialmente para Ren'Py e todas as obrigações de bibliotecas vinculadas. Nenhuma licença do Forja é alterada. Revisão de licenciamento e testes reais continuam pendentes antes de distribuir publicamente.

## Correção da compilação do candidato privado
Run 47605158134: as três ABIs e o snapshot de 93 arquivos foram aprovados. A compilação parou no lint HardcodedDebugMode, pois o manifesto declarava android:debuggable=false diretamente. A correção remove o atributo explícito do XML e mantém release { debuggable false } no Gradle, sem desabilitar lint ou enfraquecer a verificação do APK binário. Novo teste de host exercita o instalador privado antes da compilação nativa, verificando atividade interna, processo RGSS, ausência de fixtures/depuração no XML, configuração de release e inclusão de avisos. Nenhum APK novo foi assinado nesse run; a nova execução está pendente.
