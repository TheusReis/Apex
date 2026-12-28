# Nuvio Social para Windows

Esta implementação usa o Trakt conectado no perfil e um projeto Supabase separado. A versão sem configuração permite consultar o Trakt. Ativação, personalização, publicação e verificação remota requerem o novo projeto. Não aplicar a migração no banco original do Nuvio.

## Projeto vinculado

O projeto Nuvio Social em São Paulo usa a referência nihqzetdwhygkggitivy. As migrações 20261221144312, 20261221144502 e 20261221150229 já foram aplicadas. A função social v4 consulta o TMDB com a chave v3 armazenada no Vault. A leitura via social_tmdb_key exige service_role. Uma troca de chave pode levar até 60 segundos para chegar às instâncias ativas. A função social foi publicada com autenticação pelo Trakt. O cliente Windows inclui a referência e a chave pública desse projeto. Para desativar a integração, iniciar com NUVIO_SOCIAL_DISABLED=1. Os dados do Nuvio original continuam separados.

A aplicação [Nuvio Social](https://developer.trakt.tv/apps/294199) está em desenvolvimento e aceita o titular e até 16 convidados. A versão Windows usa o fluxo de dispositivo em auth.trakt.tv. O build lê TRAKT_CLIENT_ID de local.properties na raiz, sem exigir TRAKT_CLIENT_SECRET no desktop. Não versionar esse arquivo. O redirecionamento registrado é nuvio://auth/trakt. Ao solicitar produção, atualizar o ID público no cliente e na função para o novo aplicativo.

## Grupos permanentes

Aplique [a migração de grupos](supabase/migrations/20261228120000_social_groups.sql) depois de `20261228090000` no projeto Social. O cliente usa o mesmo ticket de sala e a RPC `social_group`. Não é preciso republicar a Edge Function. A sessão rápida continua usando `social_room`.

Todo integrante confirmado pode convidar seus amigos mútuos do Trakt, editar a lista, iniciar uma sala ou entrar na sala ativa. Só o criador pode cancelar convites, remover integrantes ou excluir o grupo. Um convite pendente só mostra o nome do grupo e do criador ao destinatário. Há até 12 vagas por grupo contando convites pendentes, 20 grupos criados por conta e 100 títulos por lista. A sala mantém os limites do serviço de reprodução.

Com a [migração de transmissões](supabase/migrations/20261230030000_social_group_streams.sql), abrir uma sessão de grupo não envia convites automáticos. Cada integrante pode entrar e sair da sessão e transmitir pelo player. A lista do grupo mostra título e arte. O código da reprodução só é enviado aos integrantes dentro da sessão. A capa alterna localmente a cada oito segundos e volta ao fundo padrão quando não há transmissões. O grupo mantém um único ponto de retomada, atualizado pelo último transmissor que enviou progresso. O [teste SQL](group_streams_test.sql) usa dados temporários e reverte a transação. O player não envia URLs de reprodução, cabeçalhos ou dados do provedor ao grupo. Encerrar a sala preserva o grupo. Excluir o grupo remove integrantes, convites de grupo, lista e progresso.

Após as migrações de [remoção](supabase/migrations/20261228150000_social_group_remove_member.sql) e [sessões de grupo](supabase/migrations/20261228170000_social_group_sessions.sql), o criador pode abrir **Integrantes e convites**, selecionar **Remover do grupo** e confirmar. A remoção cancela o convite pendente da sala e mantém a lista e o progresso. Um novo convite aceito cria outro vínculo, protegido de confirmações antigas.

O Social retira a pessoa da sala e bloqueia a reentrada pelo código dessa sala até que ela aceite um novo convite para o grupo. Se o anfitrião sair por remoção, o criador assume a sala se estiver presente. Caso contrário, outro integrante presente assume. Sem integrantes disponíveis, a sala fecha. O cliente atualizado sai da reprodução sincronizada vinculada ao receber a remoção na próxima consulta, normalmente em até três segundos. A reprodução usa um serviço separado e o desligamento depende da conexão do cliente. Sessões rápidas independentes ficam intactas.

A [migração de readmissão](supabase/migrations/20261228190000_social_group_reinvites.sql) registra as remoções por grupo e conta. Somente o criador pode convidar a pessoa removida de volta, mantendo o requisito de amizade mútua no Trakt. A restrição sobrevive ao encerramento da sala, a cancelamentos e a recusas. Ela termina quando a pessoa aceita o convite ou o grupo é excluído. Sair voluntariamente não cria restrição. A migração recupera as remoções ainda registradas nas salas existentes.

A [migração de aparência](supabase/migrations/20261228200000_social_group_appearance.sql) permite ao criador escolher a capa e a foto do grupo em **Personalizar**. O servidor aceita referências do catálogo e rejeita URLs arbitrárias. A lista de integrantes usa as fotos e os avatares do Social. Quando o player informa a duração, o ponto salvo inclui esse valor em milissegundos para a barra de progresso. Registros antigos continuam mostrando o tempo decorrido.

A [migração de foto de grupo](supabase/migrations/20261228230000_social_group_photo.sql) e a função Social atualizada permitem ao criador enviar fotos e GIFs pelo mesmo seletor do perfil no Windows. A ação `save_group_photo` verifica o ticket da sala e a propriedade do grupo na reserva e na confirmação. A foto tem um identificador exclusivo por envio. A substituição ou exclusão coloca a imagem anterior na fila de limpeza do ImageKit.

A [migração de presença](supabase/migrations/20261230010000_social_playback_presence.sql) acrescenta a atividade à presença temporária de cada usuário. A [migração de privacidade](supabase/migrations/20261230020000_social_presence_privacy.sql) aplica as preferências do perfil ao diretório e aos grupos. O [teste de privacidade](presence_privacy_test.sql) cobre amigos mútuos, outros integrantes e os estados ocultos. A ativação e a seção Apex Social → Privacidade usam os mesmos controles. Os campos `showOnline`, `showPlayback` e `showPause` assumem verdadeiro quando ausentes. Uma preferência local explícita da versão anterior serve de valor inicial para `showPlayback` até o primeiro salvamento no perfil. A informação do player tem prioridade sobre o Trakt no Feed. Clientes antigos que enviam apenas `watching` aparecem online sem inventar um título. O [teste SQL](playback_presence_test.sql) cria sessões sintéticas e faz rollback.

O aviso de entrada no player usa a presença da própria sessão compartilhada. Ele independe da opção de mostrar a atividade a amigos fora dela.

A [caixa de entrada](supabase/migrations/20261228210000_social_inbox.sql) guarda as 50 notificações mais recentes por conta. A consulta da sala inclui `unread`. Envie `inbox: true` para receber também o histórico. A ação `inbox_read` recebe em `ids` os UUIDs exibidos separados por vírgula. Marcar como lido preserva o convite. O histórico permanece quando a sessão ou o grupo é excluído. Teste com `deno run -A --config social/deno.json social/inbox_test.mjs`.

Aplique a [migração de seguidores](supabase/migrations/20261228220000_social_followers.sql) antes de atualizar a função `social`. A ação `sync_followers` lê a lista paginada do Trakt autenticado. A primeira lista completa serve como referência. O app consulta a cada três minutos em primeiro plano e a cada minuto com o painel aberto, respeitando um intervalo mínimo de 15 segundos. O horário do aviso corresponde à detecção. Clientes que enviam `followers: true` recebem avisos e estado de leitura de seguidores. Versões anteriores continuam vendo somente convites. Use `deno run -A --config social/deno.json social/followers_test.mjs` para testar com Trakt simulado.

Para testar localmente, execute `deno run -A --config social/deno.json social/groups_test.mjs` na raiz e `./scripts/test-social-rooms.ps1` no Windows. Com `NUVIO_GROUP_PREVIEW=1`, o teste desktop também renderiza as capas e os pôsteres do catálogo na demonstração. Os retratos locais opcionais ficam em `build/demo-avatars/avatar-0.png` até `avatar-2.png`.

## Reprodução em ambiente novo

1. Verificar a franquia disponível em uma organização Free. Criar um projeto vazio para o Social. Confirmar a referência do projeto antes de executar qualquer migração.
2. Na pasta social, usar a CLI autenticada do Supabase. Executar `supabase link --project-ref <referência>` e revisar `supabase db push --dry-run` antes de aplicar `supabase db push`.
3. Criar no Vault do projeto o segredo nuvio_social_tmdb_v3 com a chave de API v3 do TMDB. Como alternativa, configurar TMDB_READ_TOKEN nos segredos da função com um token Bearer de leitura, que tem prioridade. Não incluir os valores no SQL versionado ou nos logs. A função já usa o ID público do Nuvio Social, substituível por TRAKT_CLIENT_ID. Nunca incluir service_role ou tokens pessoais no instalador. O Supabase fornece SUPABASE_URL e SUPABASE_SERVICE_ROLE_KEY à função.
4. Publicar com `supabase functions deploy social`. A função não usa o JWT do Supabase. Ela valida a identidade em /users/settings no Trakt a cada operação. O cliente envia o token de acesso do perfil por HTTPS para essa função. Não registrar cabeçalhos. A identidade precisa ter UUID ou ID Trakt. Se não houver, bloquear e revisar o contrato com contas reais.
5. Para outra instalação, atualizar em Main.kt a referência e a chave pública do projeto confiável antes de compilar.

## Validação

Na raiz do repositório, executar `deno test --allow-env --no-lock social/edge_test.ts` para a simulação das APIs. Para a migração, executar `deno run --allow-read --allow-env --allow-sys --allow-write --no-lock --config social/deno.json social/test.mjs` com o mapeamento npm do deno.json. O teste SQL cria um banco PostgreSQL temporário em memória.

## Nível de amizade

Aplicar as migrações de amizade até `20261226040000_friendship_title_history.sql` e publicar a função `social` no projeto Social. As salas usam o canal privado de sincronização já disponível no aplicativo. A criação de tokens, as consultas e o crédito de tempo rodam no Social. O Social registra a correspondência entre o ID numérico da lista de amigos do Trakt e o UUID da conta ao validar uma sessão autenticada. Perfis existentes registram essa correspondência ao reabrir o Social.

O ranking mostra até três duplas do perfil, ordenadas pelo tempo validado. O próprio dono do perfil pode ver suas duplas. A exibição para visitantes respeita as opções de compartilhamento de progresso. Cada dupla recebe um troféu genérico ao completar um minuto e mais um a cada cinco horas, até o nível 20. Para sessões novas, o Social também guarda o filme ou episódio, o tempo acumulado e os trechos de reprodução em comum. A conclusão usa 95% de cobertura e confirmação perto do começo e do fim. O histórico anterior à migração fornece níveis e troféus pelo total da dupla.

O Social valida o perfil e a amizade no Trakt e usa a mesma consulta de lançamento e duração do TMDB das conquistas. Cada sessão recebe um token privado e um código aleatório distinto para troca pelo canal da sala. O token fica entre o cliente e o Social. Cada lado deve apresentar o código do outro, associado ao mesmo filme ou episódio, em intervalos de reprodução contínua que coincidam pelo relógio do Social. O servidor limita o avanço e rejeita amostras duplicadas, perfis simultâneos e divergências de duração. As sessões expiram após cinco minutos e a renovação revalida o vínculo. `FRIENDSHIP_PAUSED=true` impede emissão de novas sessões e mantém as existentes apenas até expirarem.

Validar em homologação com duas contas Trakt e perfis Social ativos. Confirmar que os dois clientes recebem o código pelo canal privado, assistir juntos em uma sala e abrir o perfil de cada lado. A validação tem o mesmo limite das conquistas verificadas diante de clientes modificados. Dois clientes em conluio podem trocar códigos fora do aplicativo e simular amostras em tempo real. Para o teste local, executar `deno run --allow-read --allow-env --allow-sys --allow-write --no-lock --config social/deno.json social/friendship_test.mjs` e `deno test --allow-env --no-lock social/friendship_edge_test.ts` na raiz. O [plano de progressão](nivel-de-amizade.md) descreve os estados dos cards e os critérios de aceite.

Em homologação, testar duas contas em computadores separados, permissão revogada, perda da conexão e retomada, instalação nova e atualização. Verificar que a primeira importação não gera eventos e que a medalha atual substitui a anterior sem apagar a data original. Conferir se a API retorna as mesmas chaves de usuário ao consultar a própria conta e uma conta seguida. Medir os limites reais antes de distribuir.

## Atividades agrupadas no Windows

O feed e o perfil agrupam atividades por pessoa, dia da data recebida e tipo de atividade. Episódios ficam juntos por série. Entradas na lista e conquistas formam grupos separados, mesmo quando envolvem títulos diferentes. A nota do dia acompanha a reprodução mais recente do mesmo filme ou episódio. A atividade mais recente determina a posição do grupo.

Para conferir na interface, abrir **Social → Meu perfil**, localizar um grupo com dois episódios e selecionar **Ver 2 episódios**. Conferir os identificadores de temporada e episódio, abrir um título, voltar e testar **Recolher**. No feed, conferir que atividades de usuários diferentes continuam em cartões separados. A expansão usa os itens já recebidos e não faz uma nova consulta.

## Limites conhecidos

- Os dados de reprodução fornecidos pelo aplicativo podem ser simulados. A função valida a duração pelo TMDB. O banco compara os intervalos com o relógio do servidor, permite até 2x e aceita apenas a sessão mais recente da conta. Reproduções externas sem amostras ficam sem validação.
- As medalhas sem selo dependem dos dados declarados pelo cliente. A emissão do selo depende da cobertura confirmada e da composição disponível no TMDB. A sincronização das alterações locais acontece ao abrir Meu perfil. Em outro computador, o primeiro acesso inicia uma referência local para evitar importar novamente.
- A consulta inicial é paginada por dez pessoas. A comparação usa até 20 registros recentes por categoria. O volume de leituras cresce com o número de perfis, coleções e temporadas. A API do Trakt pode limitar a frequência.
- Monitorar saídas, tamanho do banco e execuções de função no painel. Não há corte automático por consumo. Para interromper as operações da função, definir SOCIAL_PAUSED=true nos segredos. Sessões de reprodução já emitidas ainda podem enviar confirmações. Para desligar a integração local, iniciar o aplicativo com NUVIO_SOCIAL_DISABLED=1. Isso não apaga dados nem bloqueia outros clientes.
- Antes da distribuição, validar políticas em produção controlada, proteção contra abuso e retenção de dados de reprodução. Os testes locais não demonstram capacidade gratuita para uma população específica.

## Salas de espera e convites

A migração `20261227030000_social_rooms.sql` e a ação `room_session` da função `social` pertencem ao projeto Social. A função valida a conta no Trakt e usa os amigos mútuos para emitir uma credencial temporária de dez minutos. O cliente renova essa lista a cada oito minutos. A presença é compartilhada com amigos enquanto o aplicativo está aberto e o Trakt está conectado. A sala é vinculada à conta, inclusive quando ela está aberta em dois dispositivos.

Em Social → Sessão em grupo, escolha Criar sala ou Entrar na sala. A segunda opção abre um campo único para o código de espera hexadecimal de dez caracteres ou o código tradicional de seis caracteres do servidor de reprodução. Quem recebe um convite só precisa aceitar. Após Escolher título, o próximo vídeo carregado inicia a sessão. É possível cancelar pelo menu de participantes. O chat de espera fica separado do chat da reprodução.

A consulta de convites ocorre a cada 15 segundos com o aplicativo aberto, a cada seis segundos na lista de amigos e a cada três segundos na sala. Um convite expira em cinco minutos. Há um intervalo mínimo de 30 segundos por par de contas para novo envio. A sala fecha após dois minutos sem atividade do anfitrião. A limpeza de registros antigos roda na emissão de credenciais. O encerramento da sala remove convites e mensagens associados.

### Teste local com dois clientes no Windows

Na raiz, execute `./scripts/test-social-rooms.ps1` no PowerShell. O script usa o JDK do desktop e Deno. Se necessário, indique o executável com `-DenoPath`. Na primeira instalação, prepare o cache com `deno cache --no-lock --config social/deno.json social/friendship_local_test.mjs social/supabase/functions/social/index.ts`.

O teste inicia duas instâncias do controlador de sala na mesma JVM. A interface Compose alterna entre Ana e Bia e interage com a função Social e as migrações locais em PostgreSQL na memória. O servidor temporário só escuta em 127.0.0.1 e encerra junto com o teste. As capturas ficam em `composeApp/build/social-*.png`. Para testar também recusa, cancelamento e expiração, execute `deno run --cached-only --allow-env --allow-sys --allow-read --allow-write --allow-net=127.0.0.1 --no-lock --config social/deno.json social/friendship_local_test.mjs`.

O Trakt e o serviço externo de reprodução são simulados. O teste verifica o pedido de abertura do título no convidado e os cálculos de sincronização. O transporte em tempo real, a escolha de fonte e o áudio e vídeo simultâneos em máquinas diferentes dependem de um teste com clientes reais.
