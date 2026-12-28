# Carregamento do feed no Apex Desktop

## Medição

Comparação da tela Social em Compose Desktop com a implementação anterior de
`9bd9f7ed3`, usando a mesma conta com uma pessoa seguida e os mesmos serviços
em produção após a migração. Uma rodada de aquecimento foi descartada. As
outras seis alternaram as versões em pares, com uma sessão nova por rodada.
Após cada abertura, a tela foi desmontada e reaberta dentro da mesma sessão.

| Medida | Anterior, três amostras em ms | Atual, três amostras em ms | Medianas em ms |
|---|---|---|---|
| Primeira atividade | 1674, 1731, 2047 | 1168, 1048, 991 | 1731 → 1048 |
| Fim da carga inicial | 2785, 2770, 3082 | 1945, 1757, 1823 | 2785 → 1823 |
| Primeira atividade ao voltar | 1769, 1627, 1752 | 16, 13, 11 | 1752 → 13 |

O cronômetro começou ao montar a tela. A primeira atividade foi identificada
pelo mesmo título na árvore de semântica. O fim foi medido pela saída do
indicador antigo ou pela conclusão das fontes do feed novo, sem falha parcial.
O topo do cartão de atividade se deslocou 14 px na versão anterior e 0 px na
nova. A volta mede a reutilização de dados recentes. Os tempos excluem a
inicialização do aplicativo, a decodificação final das imagens e a atualização
de presença em uma sala real. A amostra não estima a capacidade do servidor.

## Atualização e limites

- O cache em memória pertence ao perfil e à conta. Guarda até oito páginas.
  A lista de pessoas e o estado de reprodução podem ser reutilizados por 30 s.
  O feed pode ser reutilizado por 60 s. Com o feed aberto, o ciclo normal de
  atividades do Trakt é de cinco minutos.
- A ação `feed_events` agrupa até dez pessoas. A função confere a conta, a
  página de seguidos e a permissão de histórico de cada pessoa. A versão evita
  recalcular conquistas inalteradas. A cada 15 minutos de validade, a próxima
  leitura completa também reavalia catálogo e janela de 30 dias.
- A consulta de presença pode carregar versões da última página por até 15
  minutos desde o acesso ou a atualização. Em primeiro plano, fora de salas e
  da reprodução, o servidor sinaliza mudanças de amigos mútuos. O cliente
  revalida o acesso antes de obter as conquistas. Quem oculta o progresso
  não fornece uma versão de atividade. O histórico externo do Trakt continua
  dependendo de consultas periódicas.
- A migração de revisões precede a publicação da função Social. O instalador
  anterior continua usando a leitura individual. O ganho de navegação requer
  o cliente atualizado.
