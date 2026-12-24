#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Gera PDF de auditoria do Forja Emulador."""

from fpdf import FPDF


class PDF(FPDF):
    def header(self):
        self.set_font('Helvetica', 'B', 14)
        self.cell(0, 10, 'Forja Emulador - Relatorio de Auditoria', 0, 1, 'C')
        self.ln(5)

    def footer(self):
        self.set_y(-15)
        self.set_font('Helvetica', 'I', 8)
        self.cell(0, 10, f'Pagina {self.page_no()}', 0, 0, 'C')

    def section(self, title):
        self.set_font('Helvetica', 'B', 12)
        self.set_fill_color(230, 230, 230)
        self.cell(0, 8, f'  {title}', 0, 1, 'L', True)
        self.ln(2)

    def subsection(self, title):
        self.set_font('Helvetica', 'B', 10)
        self.cell(0, 6, title, 0, 1, 'L')
        self.ln(1)

    def body(self, text):
        self.set_font('Helvetica', '', 9)
        self.multi_cell(0, 5, text)
        self.ln(2)

    def bullet(self, text):
        self.set_font('Helvetica', '', 9)
        self.multi_cell(0, 5, f'  - {text}')
        self.ln(1)

    def table(self, headers, rows, widths):
        self.set_font('Helvetica', 'B', 8)
        self.set_fill_color(200, 200, 200)
        for h, w in zip(headers, widths):
            self.cell(w, 6, h, 1, 0, 'C', True)
        self.ln()
        self.set_font('Helvetica', '', 8)
        for row in rows:
            for cell, w in zip(row, widths):
                self.cell(w, 6, str(cell)[:40], 1, 0, 'L')
            self.ln()
        self.ln(3)


pdf = PDF()
pdf.add_page()

# Titulo
pdf.set_font('Helvetica', 'B', 16)
pdf.cell(0, 12, 'RELATORIO DE AUDITORIA E OPORTUNIDADES DE MELHORIA', 0, 1, 'C')
pdf.set_font('Helvetica', '', 11)
pdf.cell(0, 8, 'Forja Emulador - Varredura Geral do Codigo', 0, 1, 'C')
pdf.ln(5)
pdf.set_font('Helvetica', '', 9)
pdf.cell(0, 5, 'Data: 24/12/2026 | Base: branch consolidacao/etapa-1 (7eafc37) | PR #19', 0, 1, 'C')
pdf.cell(0, 5, 'Metodo: Analise estatica completa do codigo-fonte e configuracao', 0, 1, 'C')
pdf.ln(8)

# 1. Resumo Executivo
pdf.section('1. RESUMO EXECUTIVO')
pdf.body('O Forja Emulador e um emulador Android baseado em WebView com bridges Java nativas. '
         'A base e funcional e bem testada, mas a varredura identificou:')
pdf.bullet('3 problemas criticos de seguranca/privacidade')
pdf.bullet('1 feature incompleta (F-04 - remocao de busca online foi parcial)')
pdf.bullet('3 dependencias mortas (ML Kit, OkHttp, Okio)')
pdf.bullet('1 arquivo JS monolítico (600KB, 4668 linhas, 565 funcoes)')
pdf.bullet('8 arquivos de dados orfaos (covers-*.txt, ~1.3MB)')
pdf.bullet('Varias funcionalidades planejadas mas nao implementadas')
pdf.ln(4)

# 2. Arquitetura
pdf.section('2. ARQUITETURA ATUAL')
pdf.subsection('2.1 Stack')
pdf.table(
    ['Camada', 'Tecnologia', 'Detalhes'],
    [
        ['UI', 'WebView + HTML/CSS/JS', 'forja-start.js (600KB), 17 arquivos CSS'],
        ['Bridge Java>JS', '@JavascriptInterface', '2 bridges: ForjaFolders, ForjaDisplay92'],
        ['Bridge JS>Java', 'shouldInterceptRequest', 'Assets via https://appassets.androidplatform.net'],
        ['Native', 'JNI (libarchive RAR5)', 'runtime/rar5/forja_rar5.c'],
        ['Emuladores', 'Libretro (C/C++)', 'NES, SNES, N64, GB, GBC, GBA, PS1'],
        ['PC engines', "Ren'Py 7/8, RPG Maker", 'Via AAR integrado'],
        ['Armazenamento', 'SAF + acesso direto', 'Documents/.Forja ou Documents/Forja'],
    ],
    [30, 50, 110]
)
pdf.ln(2)
pdf.subsection('2.2 Permissoes (AndroidManifest.xml)')
pdf.table(
    ['Permissao', 'Necessidade', 'Observacao'],
    [
        ['INTERNET', 'Download ML Kit', 'ML Kit nao integrado - desnecessaria'],
        ['ACCESS_NETWORK_STATE', 'Verificar conectividade', 'Relacionada ao INTERNET'],
        ['MANAGE_EXTERNAL_STORAGE', 'Acesso total storage', 'Broad - considerado intrusivo'],
        ['READ/WRITE_EXTERNAL_STORAGE', 'Android 10 legacy', 'maxSdk 29 - OK'],
        ['VIBRATE', 'Feedback haptique', 'OK'],
    ],
    [50, 60, 80]
)
pdf.ln(4)

# 3. Findings Criticos
pdf.section('3. FINDINGS CRITICOS')

pdf.subsection('3.1 F-04 INCOMPLETO: Busca online de capas ainda funcional')
pdf.body('A remocao da busca online de capas (F-04, PR #17) foi PARCIAL. Os menus JS foram removidos, '
         'mas o backend Java e os dados ainda estao ativos:')
pdf.bullet('ConsoleArt109.java contem URLs hardcoded para GitHub (raw.githubusercontent.com)')
pdf.bullet('ForjaFolders.java:3703 - image116() chama art109.preview(..., online=true, ...)')
pdf.bullet('ForjaFolders.java:3729 - previewConsole109() chama art109.preview(...)')
pdf.bullet('forja-start.js:2697 - manage116() renderiza botoes "Capas online" e "Buscar ausentes online"')
pdf.bullet('8 arquivos covers-*.txt (~1.3MB) ainda nos assets')
pdf.body('IMPACTO: O app ainda faz requisicoes HTTP para GitHub, violando a intencao do F-04.')
pdf.body('RECOMENDACAO: Remover ConsoleArt109.java, os 8 arquivos covers-*.txt, as chamadas '
         'art109.preview() em ForjaFolders.java, e os botoes online em manage116().')
pdf.ln(3)

pdf.subsection('3.2 Dependencias mortas (bloat + attack surface)')
pdf.body('Tres dependencias declaradas em build.gradle mas NUNCA importadas no codigo:')
pdf.table(
    ['Dependencia', 'Versao', 'Uso', 'Status'],
    [
        ['com.google.mlkit:translate', '17.0.3', '0 imports', 'MORTA'],
        ['com.squareup.okhttp3:okhttp', '4.12.0', '0 imports', 'MORTA'],
        ['com.squareup.okio:okio', '3.6.0', '0 imports', 'MORTA'],
    ],
    [70, 30, 40, 50]
)
pdf.body('IMPACTO: APK maior, superfice de ataque desnecessaria, permissao INTERNET injustificada.')
pdf.body('RECOMENDACAO: Remover as 3 dependencias e as permissoes INTERNET/ACCESS_NETWORK_STATE.')
pdf.ln(3)

pdf.subsection('3.3 minifyEnabled false em release')
pdf.body('O build de release nao habilita minificacao/obfuscation:')
pdf.body('  buildTypes { release { minifyEnabled false } }')
pdf.body('IMPACTO: APK ~30-40% maior, codigo mais legivel para reverse engineering.')
pdf.body('RECOMENDACAO: Habilitar minifyEnabled true com regras ProGuard appropriate.')
pdf.ln(4)

# 4. Performance
pdf.section('4. FINDINGS DE PERFORMANCE')
pdf.subsection('4.1 forja-start.js monolítico')
pdf.body('600KB, 4668 linhas, 565 funcoes. Sem code splitting ou modularizacao. '
         'Todo o JS e parseado no startup do WebView.')
pdf.body('RECOMENDACAO: Dividir em modulos ES6 ou arquivos separados por feature.')
pdf.ln(2)
pdf.subsection('4.2 17 arquivos CSS versionados')
pdf.body('v10.css through v24.css + style.css + v4.css - versionamento manual causa duplicacao.')
pdf.body('RECOMENDACAO: Consolidar em 1-2 arquivos CSS.')
pdf.ln(2)
pdf.subsection('4.3 Assets total: 5.9MB')
pdf.table(
    ['Asset', 'Size', 'Observacao'],
    [
        ['assets/ (fontes, logos)', '1.8MB', 'Necessario'],
        ['metadata/', '1.4MB', 'Necessario'],
        ['forja-start.js', '588KB', 'Monolítico'],
        ['ps1/', '524KB', 'Motor PS1'],
        ['covers-*.txt (8 files)', '~1.3MB', 'ORFAOS - remover'],
        ['CSS files', '~100KB', '17 arquivos'],
    ],
    [70, 30, 90]
)
pdf.ln(4)

# 5. Code Quality
pdf.section('5. FINDINGS DE CODE QUALITY')
pdf.subsection('5.1 39 usages de innerHTML no JS')
pdf.body('Embora a funcao esc() exista para sanitizacao, 39 pontos usam innerHTML diretamente. '
         'Alguns padroes sao seguros, outros podem ser risky.')
pdf.body('RECOMENDACAO: Auditar todos os 39 usages, garantir esc() em dados dinamicos.')
pdf.ln(2)
pdf.subsection('5.2 Classes Java com sufixos numericos')
pdf.body('GameVault106, ForjaFolders, VnLaunchSource, RootMigration109, etc. - nomes nao descritivos.')
pdf.body('RECOMENDACAO: Renomear para nomes descritivos sem sufixos numericos.')
pdf.ln(2)
pdf.subsection('5.3 Points positivos')
pdf.bullet('password106() usa inputType=numberPassword e limpa texto apos uso - OK')
pdf.bullet('WebView: setAllowFileAccess(false), setAllowContentAccess(false) - OK')
pdf.bullet('Blob URLs agora permitidas (fix aplicado nesta sessao) - OK')
pdf.ln(4)

# 6. Funcionally pendentes
pdf.section('6. FUNCIONALIDADES PENDENTES / INCOMPLETAS')
pdf.subsection('6.1 Da matriz CONSOLIDACAO_FUNCIONAL.md')
pdf.table(
    ['ID', 'Descricao', 'Estado'],
    [
        ['C-08', 'Calibracao de gamepad', 'IMPLEMENTADO (web-only)'],
        ['C-10', 'Gestos personalizados', 'PENDENTE'],
        ['C-11', 'Sensor/acelerometro', 'PENDENTE'],
        ['C-12', 'Multiplayer local', 'PENDENTE'],
        ['I-11', 'Idioma da interface', 'EM DEVELOPMENT'],
        ['S-04', 'Desempenho (frameskip, CPU)', 'PENDENTE'],
        ['S-05', 'Video (shaders, resolucao)', 'PENDENTE'],
        ['S-06', 'Audio (buffer, latencia)', 'PARCIAL'],
        ['S-07', 'Salvamentos (auto-save)', 'PARCIAL'],
        ['S-08', 'Cheats', 'PENDENTE'],
        ['S-10', 'Rede/multiplayer', 'PENDENTE'],
        ['S-11', 'RetroAchievements', 'PENDENTE'],
        ['T-05', 'Tradutor offline ML Kit', 'BLOQUEADO'],
    ],
    [20, 90, 80]
)
pdf.ln(2)
pdf.subsection('6.2 De PLANEJAMENTO_FUTURO.md')
pdf.bullet('Editor de tela (mover/redimensionar imagem)')
pdf.bullet('Pulsar ao toque (intensidade visual)')
pdf.bullet('Botoes Turbo (frequencia ajustavel)')
pdf.bullet('Multiplayer via porta (frontend.cpp aceita so primeira porta)')
pdf.bullet('Saves importados (terceira aba no painel)')
pdf.bullet('Visibilidade da pasta Forja (.Forja <-> Forja)')
pdf.bullet('Escaneamento nao bloqueante (progresso em segundo plano)')
pdf.bullet('PSP, NDS/3DS, SEGA, Atari, PS2, GameCube, Java ME (fases futuras)')
pdf.ln(4)

# 7. Dependencias
pdf.section('7. DEPENDENCIAS')
pdf.subsection('7.1 Dependencias ativas')
pdf.table(
    ['Dependencia', 'Versao', 'Proposito'],
    [
        ['commons-compress', '1.27.1', 'ZIP/RAR/7z'],
        ['xz', '1.10', 'Compressed XZ'],
        ['junrar', '8.1.2', 'RAR4'],
        ['zip4j', '2.11.5', 'ZIP AES'],
        ['commons-lang3', '3.22.0', 'Utilitarios'],
        ['slf4j-api', '2.0.17', 'Logging'],
        ['libarchive (native)', 'v3.8.12', 'RAR5 reading'],
    ],
    [70, 30, 90]
)
pdf.ln(2)
pdf.subsection('7.2 Status de auditoria (release-review.json)')
pdf.bullet('archiveSecurity: NAO APROVADO (pendente teste fisico)')
pdf.bullet('dependencyLicenses: NAO APROVADO (pendente revisao de licencas)')
pdf.bullet('wordmarkDistribution: APROVADO')
pdf.ln(4)

# 8. Testes
pdf.section('8. TESTES E VALIDACAO')
pdf.subsection('8.1 Testes JS locais (7 suites) - todos PASS')
pdf.bullet('test-stability117.mjs, test-library-refresh109.mjs, test-root-library109.mjs')
pdf.bullet('test-scan-cross-engine.mjs, test-rpgm-bridge.mjs, validate-interface.mjs, continue106.mjs')
pdf.subsection('8.2 Testes de instrumentacao Android')
pdf.body('Block7Instrumentation.java, PanelTest.java, Reinstall112.java')
pdf.body('Status CI: Flaky - OOM intermitente em RetroSaves.restoreState (infrastructure, nao codigo).')
pdf.subsection('8.3 Pendencias')
pdf.body('Validacao fisica pendente em Moto E7 / Redmi 12C para todos os itens da matriz.')
pdf.ln(4)

# 9. Recomendacoes
pdf.section('9. RECOMENDACOES PRIORIZADAS')
pdf.subsection('PRIORIDADE ALTA (seguranca/privacidade)')
pdf.bullet('1. Remover busca online de capas completamente (F-04 incompleto)')
pdf.bullet('   - Deletar ConsoleArt109.java e 8 arquivos covers-*.txt')
pdf.bullet('   - Remover art109.preview() de ForjaFolders.java')
pdf.bullet('   - Remover botoes online de manage116()')
pdf.bullet('2. Remover dependencias mortas (mlkit, okhttp, okio) e permissoes INTERNET')
pdf.bullet('3. Habilitar minifyEnabled true em release')
pdf.ln(2)
pdf.subsection('PRIORIDADE MEDIA (performance/manutencao)')
pdf.bullet('4. Dividir forja-start.js em modulos')
pdf.bullet('5. Consolidar CSS (17 arquivos -> 1-2 arquivos)')
pdf.bullet('6. Renomear classes Java removendo sufixos numericos')
pdf.ln(2)
pdf.subsection('PRIORIDADE BAIXA (funcionalidades)')
pdf.bullet('7. Completar itens da matriz (C-08, I-11, S-04~S-08, T-05)')
pdf.bullet('8. Implementar funcionalidades de PLANEJAMENTO_FUTURO.md')
pdf.bullet('9. Validacao fisica em dispositivos reais')
pdf.ln(4)

# 10. Conclusao
pdf.section('10. CONCLUSAO')
pdf.body('O Forja Emulador possui uma base solida com boa cobertura de testes e arquitetura modular no Java. '
         'Os principais problemas identificadao:')
pdf.bullet('Remocao incompleta de feature online (F-04) - risco de privacidade')
pdf.bullet('Dependencias nao utilizadas - bloat e attack surface')
pdf.bullet('Build de release sem minify - APK maior')
pdf.bullet('JS monolítico - dificuldade de maintencao')
pdf.ln(2)
pdf.body('Todas as recomendacoes sao(actions) e de baixo risco, exceto a remocao da busca online '
         'que requer testes de regressao para garantir que a functionality local de capas continue funcionando.')
pdf.ln(6)
pdf.set_font('Helvetica', 'I', 8)
pdf.cell(0, 5, 'Relatorio gerado por analise estatica em 24/12/2026.', 0, 1, 'C')

pdf.output('/workspace/github__MxlFall__Forja_Emulador/docs/AUDITORIA_GERAL_2026-12-24.pdf')
print('PDF gerado com sucesso!')
