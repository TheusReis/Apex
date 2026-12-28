# Nuvio Social para Windows

Esta implementação usa o Trakt conectado no perfil e um projeto Supabase separado. A versão sem configuração permite consultar o Trakt. Ativação, personalização, publicação e verificação remota requerem o novo projeto. Não aplicar a migração no banco original do Nuvio.

## Projeto vinculado

O projeto Nuvio Social em São Paulo usa a referência nihqzetdwhygkggitivy. As migrações 20261221144312, 20261221144502 e 20261221150229 já foram aplicadas. A função social v4 consulta o TMDB com a chave v3 armazenada no Vault. A leitura via social_tmdb_key exige service_role. Uma troca de chave pode levar até 60 segundos para chegar às instâncias ativas. A função social foi publicada com autenticação pelo Trakt. O cliente Windows inclui a referência e a chave pública desse projeto. Para desativar a integração, iniciar com NUVIO_SOCIAL_DISABLED=1. Os dados do Nuvio original continuam separados.

A aplicação [Nuvio Social](https://developer.trakt.tv/apps/294199) está em desenvolvimento e aceita o titular e até 16 convidados. A versão Windows usa o fluxo de dispositivo em auth.trakt.tv. O build lê TRAKT_CLIENT_ID de local.properties na raiz, sem exigir TRAKT_CLIENT_SECRET no desktop. Não versionar esse arquivo. O redirecionamento registrado é nuvio://auth/trakt. Ao solicitar produção, atualizar o ID público no cliente e na função para o novo aplicativo.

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
