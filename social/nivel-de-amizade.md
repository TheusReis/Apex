# Nível de amizade no Nuvio

## Progressão

Cada dupla de amigos mútuos do Trakt tem um nível compartilhado. A dupla começa no nível 0 e sobe um nível a cada 5 horas acumuladas assistindo juntas em uma sala do Nuvio. O nível 20 chega com 100 horas. Um amigo pode estar no nível 8 com uma pessoa e no nível 0 com outra.

| Tempo juntos | Nível | Progresso exibido |
| --- | --- | --- |
| 0 h | 0 | 5 h para o nível 1 |
| 4 h 30 min | 0 | 30 min para o nível 1 |
| 5 h | 1 | 5 h para o nível 2 |
| 37 h 20 min | 7 | 2 h 40 min para o nível 8 |
| 95 h | 19 | 5 h para o nível 20 |
| 100 h | 20 | Nível máximo |

O servidor guarda o tempo em milissegundos e calcula o nível pelo total dividido por 5 horas, arredondado para baixo. O tempo continua somando após 100 horas, com nível limitado a 20. Cada dupla recebe o primeiro troféu genérico com 1 minuto confirmado e mais um a cada novo nível.

## Quando o relógio conta

- Contar apenas o tempo de relógio em que os dois amigos estão na mesma sala, com o mesmo filme ou episódio em reprodução e os players sincronizados. Dez minutos juntos a 2× valem dez minutos.
- Interromper a contagem da dupla quando um deles pausa, carrega, entra em buffering, fica fora de sincronia, fecha o player, perde a conexão ou troca de título. Avançar na barra do player vale zero. A entrada ou retomada de um participante abre um novo intervalo.
- Em uma sala com três pessoas, cada dupla de amigos mútuos acumula independentemente. Se Ana, Beto e Caio assistem juntos por uma hora e os três são amigos mútuos entre si, cada uma das três duplas recebe uma hora. Se Caio sair, Ana e Beto continuam somando.
- Exigir o Social ativo e uma conta Trakt validada para os dois. Uma pessoa pode participar da sala sem cumprir esses requisitos. Para a mesma conta Trakt, manter apenas uma participação elegível por vez, inclusive quando há dois dispositivos.
- Se a amizade deixar de ser mútua, esconder o nível e suspender a contagem. Se a amizade voltar, a proposta é recuperar o saldo anterior. Horas do período sem vínculo mútuo ficam fora do saldo.

## Social e perfil

**Social → Amigos → Amigos mútuos.** Mostrar um indicador compacto como `Nível 7` no card existente de cada amigo. O card inteiro continua abrindo o perfil por mouse, teclado ou controle. Buscar os níveis em lote para os amigos da página. Exibir `Nível 0` quando a consulta confirmar saldo inicial e omitir o indicador se a consulta estiver indisponível.

**Perfil → Visão geral.** O card **Mais assistiram juntos** fecha a lista de cards. O pódio mostra até três companheiros em ordem de tempo total. Passar o mouse ou navegar com o controle muda a dupla exibida, com nível, tempo, progresso e troféus. Em telas estreitas, os dados aparecem acima dos avatares. O dono do perfil vê seu ranking. Para visitantes, valem as preferências de compartilhamento de progresso.

Novas sessões guardam, por filme ou episódio, o tempo assistido junto e a união das posições vistas pelos dois players. A conclusão exige pelo menos 95% de cobertura e reprodução perto do início e do fim. O tempo total anterior continua valendo para níveis e troféus. O registro por título começa na migração de histórico.

## Implementação no código atual

1. **Vincular as duas reproduções.** O [Social](README.md) valida o usuário e seus amigos no Trakt e consulta o lançamento e a duração do título pelo mesmo fluxo das conquistas. Emite um token de sessão privado vinculado à sala, ao participante, ao título e ao ID do Trakt. Emite também um código distinto para troca no [canal privado da sala já usado pelo aplicativo](../composeApp/src/commonMain/kotlin/com/nuvio/app/features/party/PartyChannel.kt). O Social exige que os dois lados apresentem o código do outro antes de creditar um intervalo. Sair da sala, trocar de mídia ou mudar de conta encerra os intervalos locais. A publicação do recurso ocorre no projeto Social.
2. **Medir reprodução conjunta.** O [coletor no player](../composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/PlayerFriendshipPlayback.kt) acompanha mídia, posição, estado e sequência, enviando amostras a cada 15 segundos durante a reprodução sincronizada. Cada mudança de estado interrompe o intervalo. O servidor credita apenas a interseção dos intervalos confirmados pelo relógio do servidor. Em homologação, conferir a tolerância de sincronia e o volume de chamadas.
3. **Persistir e consultar o progresso.** No projeto Social, usar um registro por par ordenado de IDs estáveis do Trakt. Deduplicar sequências e intervalos e atualizar o total da dupla e a cobertura por título na mesma transação. Verificar o vínculo mútuo com validade curta. Se o vínculo vencer e o Trakt estiver indisponível, suspender novos créditos até revalidá-lo. A lista de amigos consulta os níveis em lote. O perfil consulta os três maiores saldos visíveis.
4. **Integrar as duas exibições.** Reusar o carregamento de amigos de [SocialScreen.kt](../composeApp/src/commonMain/kotlin/com/nuvio/app/SocialScreen.kt), o card de [SocialBoard.kt](../composeApp/src/commonMain/kotlin/com/nuvio/app/SocialBoard.kt) e os painéis de [SocialProfilePage.kt](../composeApp/src/commonMain/kotlin/com/nuvio/app/SocialProfilePage.kt). Atualizar a leitura quando a pessoa voltar ao Social ou reabrir o perfil do amigo. Começar pelo Windows, onde já existe a configuração do Social. Clientes antigos e salas sem Social continuam funcionando porque a coleta é opcional para a sessão.
5. **Validar e liberar.** Habilitar a coleta em homologação depois de subir as migrações compatíveis e a API. Conferir os dois lados com contas distintas antes de habilitar para usuários. A coleta deve poder ser desligada sem afetar o funcionamento das salas.

## Critérios de aceite

- Com `4:59:59` a dupla está no nível 0, com `5:00:00` sobe para 1 e com `100:00:00` chega a 20. O nível segue em 20 acima desse total.
- Os dois perfis recebem o mesmo total da dupla, mesmo em instalações diferentes. A lista exibe o nível entre amigos mútuos e o pódio aplica o compartilhamento de progresso do Social.
- Pausa, buffering, avanço manual, troca de episódio, desconexão e troca de perfil interrompem o crédito no trecho correspondente. Reconectar retoma a partir de novas amostras válidas.
- Três participantes acumulam por dupla elegível. Amostras duplicadas, fora de ordem ou de dispositivos simultâneos da mesma conta não duplicam tempo.
- O card funciona com navegação por controle e em telas estreitas. Saldo zero, serviço indisponível e nível máximo têm exibições distintas.
