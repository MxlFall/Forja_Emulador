# Portabilidade RPG Maker — Grupo 1, bloco 5

Fonte: `MxlFall/Forja`, branch `forja-rebuild`, commit `4611f30fb3eddaa545845ca2437b37ed546be71e`.

A árvore legacy-source preserva 70 arquivos originais, comparados por blob Git e tamanho, incluindo os motores MV/MZ, infraestrutura RGSS1/2/3 (XP/VX/VX Ace), saves, controles, reprodução de mídia, desempenho, compatibilidade Node/NW, testes, dependências fixadas, avisos de licença e workflows históricos. Os workflows arquivados não são ativados. A tradução foi preservada como fonte, mas não é habilitada nesta etapa (bloco 6.5). Não copiar a interface antiga sobre o launcher atual.

O detector original reconhece 2000/2003, mas o commit não contém um runtime EasyRPG correspondente. Portanto, reconhecimento não significa execução; não declarar esses motores portados.

`validate-port.py` verifica os blobs originais e executa testes de host existentes. Próxima integração no mesmo bloco 5: conectar atividades e recursos originais MV/MZ ao launcher novo, adaptar a preparação dos jogos/dados e empacotar RGSS fixado com SDL isolado. A revisão de controles, ferramentas e desempenho RPGM pertence ao bloco 6. Nenhum binário ou APK de distribuição gerado aqui. A distribuição de RGSS exige revisão GPL/código-fonte correspondente, preservando avisos.

Integração 113: launcher RPG Maker usa a autorização SAF e a cópia privada verificada, sem aceitar caminho arbitrário da interface. Activity MV/MZ privada em :modern, ponte de mídia/saves original e dados privados por origem; o staging também aceita payload RGSS isolado validado (`--rgss`) sem misturar SDL/JNI. Por enquanto o CI integrado gera MV/MZ; as bibliotecas RGSS precisam ser construídas a partir da origem fixada e validadas antes de habilitar XP/VX/Ace. Testes Android reais ficam no bloco 7; layout/perfis e ferramentas RPGM no bloco 6.

Revisão 114: o wrapper RPGM deve ser instalado dentro da inicialização do launcher, antes de renderizar; o teste `scripts/test-rpgm-bridge.mjs` cobre o contrato simulado da ponte. `preflight.py` executa o staging moderno com o catálogo atual, verifica fontes, aliases e manifesto antes dos builds pesados. Continuam obrigatórios o build Android combinado, testes originais e validação real. RGSS clássico ainda precisa de payload compilado.

Integração RGSS: `build-native.py` reutiliza a receita histórica em checkout isolado do mkxp-z fixado e cópia descartável das fontes Forja; compila as três ABIs, preserva avisos, verifica ELF/JNI/revisões e inventário, reutiliza arte atual via adaptador original. CI usa cache somente com verificação a cada build. `stage_classic_java()` também é chamado no preflight, e o payload final exclui Activity e assets de fixture. XP/VX/Ace só devem ser declarados integrados quando o build combinado passar; testes reais no bloco 7. Nenhum APK distribuído; revisão GPL/código-fonte correspondente ainda necessária.
