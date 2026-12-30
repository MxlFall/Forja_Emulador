# Forja 1.1.17

Ao abrir um jogo pela primeira vez, o Forja grava `identidade.json` na pasta do jogo. As pastas visíveis `Saves` e `Slots` recebem os arquivos diretamente, sem subpastas por motor. Os arquivos publicados contêm os bytes originais do jogo ou do estado, com um identificador curto para separar gravações de mesmo nome. O nome da posição é definido no menu do Forja.

Os motores ainda precisam de uma área de trabalho. A pasta oculta `.forja-meta` guarda essa área, incluindo os arquivos nativos de cada versão do Ren’Py, o Memory Stick do PSP, os índices e as miniaturas. Os arquivos visíveis são atualizados após gravações estáveis e ao sair. Esse mecanismo mantém uma cópia recuperável e não garante redução de espaço.

Para transferir o jogo, preserve a pasta inteira, inclusive os arquivos ocultos. Não remova os índices. Jogos cadastrados em versões anteriores mantêm a estrutura que já usavam. O escaneamento não converte nem apaga dados antigos.
