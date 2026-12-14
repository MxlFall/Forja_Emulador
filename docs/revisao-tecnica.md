# Revisão técnica da base Forja — 13/12/2026

Referência: 037ed7c31fd78bccf727b356308fbaeb8ce1cb19, CI 49157272905 aprovada; RAR5 protegido CI 49153724383; RAR4 protegido CI 49152606407.

## Evidências revisadas
- Manifesto Android: sem INTERNET e acesso geral de armazenamento, backup de sistema desativado, cleartext desativado, Activity launcher exportada por necessidade. WebView usa assets locais, acesso file/content desativado e navegação externa recusada.
- ZIP/RAR4/RAR5/7z: rejeição de caminhos inválidos, links/tipos especiais, conflitos, arquivos divididos e metadados corrompidos; contagem de bytes de 64 bits, espaço livre, buffers limitados e leitura de volta. ZIP 3 GiB testado. RAR4/5 protegidos validados com fixtures sintéticas armazenadas; não equivalem a arquivos comprimidos reais.
- Cópias privadas/públicas: identificação por jogo e árvore, hashes e confirmação explícita antes da exclusão. SAF externo não fornece transação atômica; alterações concorrentes do provedor não podem ser eliminadas completamente.
- RAR5: limite acumulado PBKDF2 e reaproveitamento de buffers adicionados nesta revisão. O limite protege tempo de processamento sem reduzir o tamanho máximo do arquivo; pode rejeitar arquivos com muitos salts de alto custo.
- Assinatura: workflow manual, certificado permanente fixado, sem publicar chave, barreira documentada de autorização; três recursos gráficos recuperados.

## Dependências diretas declaradas
| Componente | Versão |
| --- | --- |
| Apache Commons Compress | 1.27.1 |
| XZ for Java | 1.10 |
| Junrar | 7.5.5 |
| Zip4j | 2.11.5 |
| libarchive | d114ceee6de08a7a60ff1209492ba38bf9436f79 |

A coleta Gradle registra módulos resolvidos, SHA-256, avisos existentes e licenças declaradas em POM. Metadados vazios ou herdados exigem revisão da fonte upstream. Não são uma licença concedida por si só. O código da revisão não consultou base atual de vulnerabilidades nem verificou todos os textos de licença upstream; não afirmar ausência de CVEs.

## Bloqueios reais de distribuição
1. Conferir inventário produzido e obrigações de cada licença; consultar base atual de vulnerabilidades, inclusive libarchive.
2. Marca textual substituída por desenho próprio autorizado pelo proprietário, sem Saltblack Combat.
3. Chave de assinatura permanente configurada e validada na CI 49161893169; testar em Android 10 real, incluindo arquivos reais comprimidos/cifrados.
4. Marcar aprovações em docs/release-review.json somente com evidências. Os estados continuam não aprovados; a compilação de distribuição permanece bloqueada. 

## Evidência do inventário CI 49158426531

O relatório efetivamente resolvido contém oito módulos Maven: Commons Compress 1.27.1, Commons Codec 1.17.1, Commons IO 2.16.1, Commons Lang3 3.16.0 (todos com LICENSE.txt e NOTICE.txt), Junrar 7.5.5 (UnRar License declarada, aviso ausente), Zip4j 2.11.5 (Apache 2.0 declarada, aviso ausente), XZ 1.10 (0BSD declarada, aviso ausente) e SLF4J API 1.7.36 (declaração e aviso ausentes na coleta). O libarchive inclui COPYING. A ausência de aviso na coleta não significa ausência de licença. Necessário obter textos aplicáveis das versões e verificar obrigações transitivas; consulta atualizada a vulnerabilidades ainda pendente. Aprovações de distribuição continuam falsas.

Chave permanente aprovada (49161893169), base Android aprovada (49161893194). Não é necessário recadastrar a assinatura.

## Uso pessoal e distribuição
O proprietário informou que não possui licença de distribuição da marca e que a fonte é oferecida para uso pessoal. Os termos exatos não foram verificados. A variante `personal` serve exclusivamente a teste privado pelo proprietário, com confirmação explícita, assinatura permanente, repositório privado e marca original por secret. Não aprova a licença pública, não publica GitHub Release e não substitui a auditoria pendente. Se o repositório continuar público, compilar localmente com os recursos privados, sem Actions de uso pessoal.

Marca própria vetorial integrada. Não é necessário adquirir Saltblack Combat nem cadastrar segredo de marca. As outras duas aprovações de distribuição permanecem falsas.

## Identidade visual definitiva
Substituição aprovada pelo proprietário: os dois SVGs do ZIP foram restaurados byte por byte. O ícone nativo usa as mesmas curvas do símbolo. PNGs reconstruídos localmente com hashes exatos do ZIP; o script exige igualdade antes de substituir o PNG histórico no checkout de compilação. CairoSVG 2.8.2, Pillow 12.3.0, Cairo 1.18.4 e zlib 1.3.1 usados na conferência local; se ambiente CI divergir, a geração falha em vez de aceitar arte diferente. Nenhuma mudança em motores ou certificado.

## Revisão conjunta de licenças e segurança — 13/12/2026
A identidade visual passou na CI 49173329909; não foi alterada. Os oito módulos Maven resolvidos foram comparados com seus hashes observados nessa execução e registrados em docs/dependency-lock.json. O Gradle rejeita mudança silenciosa de dependências, inclusive entre variantes. Isso não equivale a verificar assinatura upstream. O coletor tenta localizar textos de licença em JARs binários e sources, sem inventar textos. O relatório indica qualquer licença ausente e preserva o COPYING do libarchive. O script de auditoria consulta OSV durante a compilação, exclusivamente com coordenadas públicas e commit fixado, e distingue indisponibilidade de ausência de resultados conhecidos. Não é certificação de segurança; não cobre código próprio, vulnerabilidades desconhecidas, todas as ferramentas de build ou testes físicos. A release exige relatório sem achados e sem textos faltantes, além das aprovações documentadas existentes. ZIP com intervalos de dados sobrepostos ou nomes acima de 4096 bytes é rejeitado; limite de 2048 cabeçalhos RAR4 cifrados limita custo de KDF sem limitar tamanho de jogo. Fixtures de sobreposição e testes de auditoria adicionados. Ainda não foram obtidos os resultados do novo relatório ou evidência de licenças faltantes. Sem liberar APK público.

## Resultado efetivo da revisão conjunta
CI 49174259973, job 151271991502, consulta OSV em 13/12/2026 às 22:47 UTC. Compilação, testes e integridade binária passaram. Junrar 7.5.5 tem quatro avisos (GHSA-89m4-43j5-vhhx, GHSA-h9h9-2rmf-rvhp, GHSA-hf5p-q87m-crj7, GHSA-j273-m5qq-6825); Commons Lang3 3.16.0 tem GHSA-j288-q9x7-2f5v. Textos ausentes para Junrar, Zip4j, SLF4J e XZ, mesmo após resolução de sources. A distribuição continua bloqueada. Adicionada tentativa de resolução de versões candidatas apenas no classpath host de testes, seguida por auditoria de coordenadas resolvidas e fixtures de compactados (sem fixture 3 GiB repetida). Resultado não altera dependências do APK, não atualiza lock automaticamente, não comprova licenças ou aprovação. Próximo passo: avaliar versões exatas, achados, testes e textos originais antes de promover.

## Promoção de versões candidatas
CI 49181521139 / job 151295297298: Junrar 8.1.2, Commons Lang3 3.22.0, SLF4J 2.0.17 (transitiva) passaram nos testes de compactados e auditoria OSV sem correspondências. Lock substituído com oito hashes exatos observados; nenhuma versão dinâmica de produção. A validação host também exige o mesmo lock. A CI completa repetirá o APK interno e ZIP 3 GiB. Para textos faltantes, o coletor de recursos tenta tags correspondentes à versão nos repositórios upstream configurados, lê somente arquivos de licença/avisos sem executar código, registra commit e SHA-256, e só permite release depois de revisar e fixar a origem. Tags candidatas podem não existir; falha permanece explicitamente pendente. Nenhuma aprovação pública ou física nesta etapa.

## Fechamento da revisão das dependências Maven
CI 49194831771 aprovada, OSV sem correspondências no momento da consulta. Artefato 16709374240 baixado, hash do ZIP conferido e textos analisados. Nenhum texto faltante. Apache 2.0: entregar LICENSE/NOTICE e preservar atribuições; MIT (SLF4J): preservar aviso de copyright e permissão; XZ: texto permissivo em COPYING; Junrar: licença UnRAR permite manusear/extrair RAR, proíbe usar código para recriar algoritmo de compressão RAR. Forja não implementa compressão RAR. A restrição UnRAR deve permanecer documentada em qualquer redistribuição aplicável. Os três commits upstream e SHA-256 dos 14 textos foram fixados e a auditoria/validação APK exige os bytes exatos. COPYING do libarchive incluído; sua descrição informa que os avisos dos arquivos individuais prevalecem, portanto a revisão nativa detalhada e os testes físicos/arquivos reais comprimidos e cifrados permanecem pendentes para distribuição pública. O APK pessoal assinado já tem workflow privado separado; agora também exige a auditoria antes de usar a chave. Nenhum lançamento público autorizado.

## APK de teste pessoal com repositório público
Por solicitação do proprietário, não exigir mudança de visibilidade para o teste: GitHub Actions de repositórios privados está sem minutos disponíveis. O fluxo pessoal usa o mesmo certificado permanente e auditoria obrigatória, mas em repositório público só envia ZIP criptografado AES-256 com senha aleatória exclusiva fornecida como secret FORJA_TEST_PASSWORD no ambiente forja-release, sem reutilizar segredo da assinatura. A senha não é enviada como entrada pública nem impressa. Teste de integridade e verificação de metadados AES de todos os arquivos precedem upload; artefato expira em um dia. APK claro fica no runner temporário, não é artefato público. Distribuição final continua com barreiras existentes e revisão nativa pendente. Não equivale a aprovação de distribuição ou de testes físicos.
