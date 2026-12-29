# Apex para Windows

Cliente de mídia para Windows x64 baseado no [Nuvio Desktop](https://github.com/NuvioMedia/NuvioDesktop). Esta versão alfa está em testes.

[Baixar o Apex nas versões publicadas](https://github.com/TheusReis/Apex/releases) · [Relatar problema](https://github.com/TheusReis/Apex/issues)

## Trakt e privacidade

Apex uses Trakt but is not endorsed or certified by Trakt.

O Apex usa o Trakt e não tem endosso ou certificação do Trakt. Consulte a [política de privacidade do Apex](PRIVACIDADE.md).

## Primeiro acesso

1. Baixe e instale **somente o arquivo que termina em `.msi`**. Nas atualizações, o próprio Apex baixa a assinatura `.msi.sig` e verifica o instalador.
2. Entre com uma conta Nuvio para sincronizar a biblioteca e o progresso ou use o modo convidado. Crie seu perfil.
3. Conecte o Trakt para receber recomendações personalizadas e usar os recursos sociais. Você pode fazer isso depois.
4. Escolha o padrão do TMDB ou use uma chave pessoal. O Apex não inclui fontes de reprodução. Configure suas próprias fontes autorizadas.

## Home

Perfis novos recebem recomendações de filmes e séries, títulos populares, filmes em cartaz e coleções de Streaming, Gêneros, Estúdios e Anime. O Apex consulta o Trakt diretamente e usa títulos em alta enquanto não houver recomendações pessoais. A fileira “Assistindo” aparece quando há algo para continuar.

As coleções de Streaming agrupam séries por emissora ou plataforma de origem. A presença de uma série na coleção não garante disponibilidade no catálogo brasileiro. Quem já configurou o Xperience mantém sua organização.

Nos títulos com progresso registrado pelo Social, o relógio laranja mostra quanto falta para atingir 90% de cobertura. Clique nele para conferir os horários sem registro. O final usa a duração do catálogo, que pode variar entre edições. Uma lacuna pode indicar uma falha de sincronização.

## Tela inicial personalizada

Em **Configurações → Interface → Tela inicial**, use as setas para mover fileiras e o ícone de olho para mostrar ou ocultar cada uma. **Restaurar fileiras** desfaz essas mudanças sem mexer nos outros controles. As preferências ficam no perfil deste computador. O bloco de reprodução em andamento permanece no topo.

A fileira **Porque você assistiu** usa o último filme ou episódio concluído com identificador IMDb disponível. Séries abandonadas e títulos ocultos ficam de fora. Os gêneros mais frequentes entre os títulos relacionados também ajudam a ordenar as recomendações. Sem histórico compatível ou sem resposta do Trakt, a tela abre com as demais fileiras. Desligue **Usar histórico** para receber sugestões gerais do Apex. Os complementos continuam seguindo suas próprias regras. A opção de ocultar assistidos preserva séries em andamento e não remove títulos da busca. O Apex mantém os catálogos próprios de perfis com Xperience.

O cabeçalho de reprodução em andamento indica quantas séries têm episódios novos disponíveis. Selecione o cabeçalho para navegar pelas novidades. O aviso pode ser desligado no mesmo menu.

## Aparência e movimento

No Apex para Windows, cada perfil pode ajustar **Configurações → Interface → Aparência neste perfil**.

- **Reduzir movimento** substitui o deslocamento entre abas por uma transição breve de opacidade e reduz o zoom dos cartões.
- **Barra de navegação opaca** mantém o fundo da barra sólido sobre as imagens.
- **Prévias ao passar o mouse** controla a abertura de prévias flutuantes nos cartões compatíveis.

Ao ocultar um título das recomendações ou de **Em andamento** pelo menu do cartão, use **Desfazer** no aviso durante cinco segundos. O progresso continua salvo.

## Biblioteca e listas inteligentes

Em **Biblioteca → Minha lista**, veja os títulos salvos na fonte ativa, sem repetir o mesmo identificador e tipo entre listas. **Quero assistir**, **Assistindo** e **Concluídos** usam o progresso e as marcações de assistido. Concluir um episódio por si só não conclui a série. **Novos episódios** aparece quando a tela inicial identifica lançamentos disponíveis e os avisos estão ativos.

Em **Filtros**, combine tipo, gênero e ano. Ordene pela data de adição, atividade, ano de lançamento, nota ou título. A disponibilidade desses dados varia conforme a fonte. Os cartões mostram o tempo restante quando há duração e posição, ou a porcentagem disponível.

Use **Nova lista local** para agrupar títulos salvos. O mesmo título pode entrar em várias listas. Em **Editar lista**, use as setas para ordenar e coloque o título que dará a capa em primeiro lugar. A lista guarda referências aos salvos. Se um título sair da biblioteca, ele fica fora da lista até voltar a ser salvo. Excluir uma lista local mantém os títulos originais e as listas do Trakt.

O menu do pôster permite retomar um vídeo disponível e ocultar uma recomendação. Em **Em andamento**, use **Ocultar sem apagar progresso** para tirar um título da fileira neste perfil. Para desfazer, abra o menu do pôster ou vá a **Configurações → Interface → Tela inicial → Títulos ocultos**. Essa restauração vale para títulos ocultados por esse comando e não recupera um progresso já excluído.

## Pesquisa e descoberta

Digite na lupa para ver sugestões das buscas recentes e dos títulos disponíveis. A pesquisa aceita nomes sem acentos e reconhece erros simples de digitação nos títulos carregados. O Apex compara nomes originais fornecidos pelo catálogo e traduções em português que já conhece. As fontes configuradas continuam recebendo a consulta digitada.

Ao confirmar uma busca ou abrir um resultado, a barra pode guardar até dez termos neste perfil. Use o **×** ao lado de uma busca recente para removê-la. Desative **Buscas recentes** em **Conteúdo e descoberta** para ocultar a lista e interromper o registro.

Com a pesquisa vazia, abra **Mais filtros**. Combine tipo e gênero com ano de estreia e nota mínima. A ordenação por popularidade usa a informação da fonte ou a quantidade de votos disponível. Filtros extras e ordenação se aplicam aos títulos carregados. Use **Carregar mais** para ampliar a seleção em catálogos com mais páginas. Sem catálogo de descoberta compatível, o Apex pode mostrar os títulos da tela inicial.

**Surpreenda-me** abre os detalhes de um título da seleção. Dá preferência aos que não estão marcados como assistidos e só inicia a reprodução se você pedir.

## Reprodução inteligente

Em **Configurações → Reprodução → Reprodução inteligente**, você pode desligar a retomada inteligente e a busca antecipada de fontes do próximo episódio. A busca não inicia o vídeo.

Ao reabrir um título com pelo menos 30 segundos de progresso salvo em tempo, o Apex volta 5 segundos depois de meia hora e 10 segundos depois de um dia. Sessões em grupo e trocas de fonte mantêm a posição exata.

O perfil lembra as escolhas de áudio e legenda por série. Ao mudar de episódio, o Apex procura uma legenda externa correspondente entre as opções do novo episódio.

Nos modos inteligentes, se a recuperação automática estiver ligada, o Apex tenta outra fonte compatível em caso de erro. No Windows, também tenta recuperar uma reprodução individual após 30 segundos de carregamento sem avanço do vídeo nem do buffer. A escolha manual da fonte é preservada.

## Assistir juntos e favoritos

Na sala de espera, use o ícone de link ao lado do código para convidar alguém. O convite `apex-watch://room/…` abre a entrada da sala no Apex para Windows instalado a partir da 0.1.72. Também dá para colar o link em **Entrar na sala**. Confirme em **Entrar**. Compartilhe o convite só com quem deve participar.

Em salas rápidas com suporte à votação, cada pessoa pode sugerir um título e votar em uma opção. Substituir uma sugestão zera os votos dela. O anfitrião abre o título pelo catálogo e pode transferir o controle antes de iniciar a reprodução. A transferência cancela convites pendentes.

Durante o vídeo, abra o chat do player para reagir. As reações são temporárias. Se a conexão cair, o Apex tenta retomar a sessão enquanto ela estiver disponível.

Quando alguém estiver reproduzindo o título da sessão, abra a pílula com as fotos dos participantes e escolha **Entrar na reprodução**. Selecione sua fonte para acompanhar o grupo no ponto atual. No Windows, o carregamento local não pausa automaticamente o grupo. Os comandos manuais continuam seguindo as permissões da sala.

Em **Editar perfil → Editar favoritos**, arraste um cartão até a posição desejada. Os três primeiros aparecem em destaque. Clique em **Aplicar** e depois em **Salvar** no perfil.

## Atualização

A partir da versão 0.1.69-alpha, o Apex é instalado no perfil do Windows. Na primeira migração, a versão anterior ainda abre o assistente. Abra o novo Apex pelo atalho do seu perfil. Se ele detectar a instalação compartilhada anterior, escolha **Remover versão antiga** para evitar atalhos duplicados ou **Manter as duas** para preservar o acesso das outras contas. A remoção da cópia compartilhada pode exigir autorização de administrador. Os perfis e o histórico continuam em `%APPDATA%\Nuvio`.

Nas próximas atualizações, escolha **Baixar e instalar**. Depois de verificar o pacote, o Apex aguarda você selecionar **Reiniciar para concluir**. O aplicativo fecha, aplica a atualização no seu perfil e abre novamente. Não é preciso entrar no GitHub.

O instalador desta fase de testes não tem certificado Authenticode. A assinatura separada é verificada pelo atualizador do Apex. Para a primeira instalação, use o link oficial e confira o SHA-256 publicado.

## Desenvolvimento

O projeto usa Kotlin Multiplatform, Compose e Gradle. O alvo mantido aqui é o Windows x64. A base inicial corresponde a [Nuvio Desktop 61ffbf9](https://github.com/NuvioMedia/NuvioDesktop/commit/61ffbf9fe212bd64c37b58e6b60d891076bd3d21). Consulte as [instruções originais](README-Nuvio.md) para outras plataformas e os créditos.

Para compilar, use Git LFS, JDK 25, o SDK WebView2 do NuGet, Visual Studio com ferramentas C++ e WiX 3 no PATH. Configure apenas localmente as integrações necessárias em `local.properties`. Consulte `composeApp/build.gradle.kts` e a [documentação do Social](social/README.md). O modo de convidado permite testar a interface sem conta.

```powershell
git lfs pull
.\gradlew.bat :composeApp:desktopTest
.\gradlew.bat :composeApp:packageReleaseMsi
```

Se o SDK não estiver em `~/.nuget/packages/microsoft.web.webview2`, informe `-Pnuvio.webview2.dir=<pasta-do-SDK>`. Para uma toolchain personalizada, use `-Pnuvio.windows.vcvars.path=<caminho-do-vcvars64.bat>`.

## Publicação pelo mantenedor

1. Incremente os dois campos de `composeApp/Configuration/DesktopVersion.properties` e mantenha um número de versão MSI superior ao anterior.
2. Execute os testes, compile o MSI, confira o conteúdo e registre as alterações na branch `main`. Envie os commits antes de publicar.
3. Em PowerShell 7.2 ou posterior, com o GitHub CLI autorizado e a chave de lançamento na conta Windows do mantenedor, execute o script abaixo. Sem `-Publish`, ele apenas gera e verifica a assinatura local.

```powershell
.\scripts\apex-release.ps1 -Installer $msi -NotesFile $notas -Publish
```

O script usa a chave local protegida pelo Windows em `%LOCALAPPDATA%\ApexRelease\update-key.dpapi`. A chave privada nunca deve ser enviada ao repositório. A perda da chave exige distribuir um novo instalador de confiança manualmente. O script cria um rascunho, confere os arquivos remotos e publica a tag correspondente ao commit. Um push isolado não dispara atualizações.

## Licença

[GNU GPL v3](LICENSE). Mantidos os avisos e créditos do projeto original. As alterações desta distribuição incluem a identidade Apex, o primeiro acesso, a interface para TV no Windows, recursos sociais e o atualizador de versões.
