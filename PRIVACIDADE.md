# Privacidade no Apex para Windows

O Apex é um cliente de mídia de código aberto mantido por TheusReis. Esta política descreve a versão de testes distribuída no [repositório oficial](https://github.com/TheusReis/Apex).

## Dados e finalidades

- **No dispositivo.** O aplicativo mantém configurações, perfis, sessões de acesso, imagens em cache e dados de reprodução. Arquivos baixados permanecem no local escolhido pelo usuário.
- **Catálogo e conta Trakt.** O catálogo pode consultar listas públicas sem login. Se você conectar o Trakt por código de dispositivo, o Apex usa a autorização para consultar dados da conta, recomendações, listas, histórico, notas e vínculos sociais. Conforme suas configurações e ações, pode atualizar listas, avaliações, histórico e progresso. Tokens de acesso e renovação ficam no dispositivo. O Apex não pede sua senha do Trakt.
- **Nuvio.** Ao entrar na conta, o serviço recebe as informações necessárias para autenticação, perfis, biblioteca e sincronização de preferências e progresso. As sessões em grupo usam o serviço de reprodução compartilhada.
- **Social do Apex.** Para validar sua identidade e consultar dados autorizados, o aplicativo envia o token de acesso do Trakt por HTTPS à função Social hospedada no Supabase. O serviço processa identificadores, vínculos com amigos, dados de perfil, preferências de compartilhamento, favoritos, conquistas e intervalos assistidos. A validação de sessões pode registrar títulos, tempo em comum e progresso por dupla. O armazenamento de fotos usa o ImageKit.
- **Salas.** Participantes podem ver nome, foto, título, estado de reprodução e mensagens da sessão. O serviço processa convites e presença. Se habilitado pelo anfitrião, o compartilhamento de fonte pode transmitir aos participantes o endereço do vídeo e cabeçalhos associados. Use essa opção apenas com fontes que você possa compartilhar.
- **Atividade no player.** Na ativação do Social, as opções de presença online, título e pausa começam ligadas para amigos mútuos. Você pode alterá-las nas configurações do Trakt, em **Apex Social → Privacidade**. Ocultar a presença também oculta o título e a pausa. Ocultar apenas a pausa mantém o título visível. As preferências salvas acompanham a conta do Social. Se você já havia desligado o compartilhamento do título neste dispositivo, o Apex respeita essa escolha até que salve suas preferências no perfil. Quando permitido, o Apex envia ao Supabase o título, identificador de catálogo quando disponível, temporada, episódio e estado de reprodução. A atividade deixa de aparecer quando o player informa a saída ou após 45 segundos sem atualização da presença. As configurações do Trakt continuam valendo para os dados publicados naquele serviço.
- **Grupos do Social.** Ao criar um grupo ou aceitar um convite, você compartilha seu nome do Trakt e seu avatar com os integrantes. Apenas amigos mútuos podem ver sua presença online se você permitir. As fotos e os GIFs enviados pelo criador são armazenados no ImageKit e podem ser vistos por quem tiver o link. O Social guarda o nome do grupo, as referências de capa e foto, os vínculos, os convites pendentes, a lista de títulos e o último ponto de reprodução do grupo com a duração do vídeo, quando disponível. Esses dados permanecem após o encerramento da sala. Você pode sair do grupo ou, se for o criador, excluí-lo para todos. Sair não remove os títulos que você adicionou à lista coletiva. Se o criador remover você, o Social guarda o identificador da sua conta nesse grupo até você aceitar um novo convite do criador ou o grupo ser excluído. Seus amigos mútuos no grupo podem ver que só o criador pode convidar você de volta.
- **Caixa de entrada.** O Social guarda as 50 notificações mais recentes por conta, com identificadores, nome de quem convidou ou começou a seguir você, nome do grupo ou título quando disponível, data de registro e leitura. Para detectar novos seguidores, o Social consulta o Trakt e guarda os identificadores dos seguidores atuais e a data da consulta. Seguir de volta exige uma ação sua. O histórico pode permanecer depois que o convite expira, a sessão termina ou o grupo é excluído.
- **Outros serviços.** O Apex consulta serviços de metadados e imagens, como TMDB e MetaHub, e verifica atualizações pelo GitHub. Fontes, complementos e integrações escolhidos por você recebem as consultas necessárias à sua operação. Serviços externos podem receber seu endereço IP e dados técnicos da conexão. Se habilitado na compilação, o Sentry recebe diagnósticos de falhas.

## Visibilidade e controle

Nome, foto, capa e favoritos podem ser exibidos no perfil. Ajuste a visibilidade de atividade e progresso nas preferências do Social. Uma foto acessível por link pode ser vista por quem tiver o endereço. Mensagens e imagens já recebidas por outras pessoas podem permanecer com elas.

Você pode usar o catálogo sem conectar o Trakt, desconectar integrações nas configurações e revogar o acesso no [Trakt](https://app.trakt.tv/settings/apps). Revogar uma autorização interrompe o acesso futuro. Os dados já sincronizados permanecem nos serviços correspondentes até que sejam removidos conforme os controles e as políticas de cada serviço. Remover o programa não apaga automaticamente os dados remotos.

## Retenção

Configurações e arquivos locais permanecem até você removê-los ou limpar os dados do aplicativo. O cache pode ser substituído conforme o uso. O Social guarda as preferências, os favoritos e os registros de progresso e conquistas enquanto o perfil estiver ativo ou até a exclusão desses dados. Desconectar o Trakt não solicita a exclusão do perfil Social.

## Contato

Para solicitar informações, correção ou exclusão dos dados do Social do Apex, [abra um pedido de contato com o mantenedor](https://github.com/TheusReis/Apex/issues/new) sem incluir dados pessoais. O pedido é público. Combine um canal privado antes de fornecer detalhes da conta. Nunca publique senhas, tokens ou códigos de acesso. Para dados mantidos diretamente pelo Trakt, Nuvio ou outros serviços, use também os canais do respectivo provedor.

Apex uses Trakt but is not endorsed or certified by Trakt.
