# Avatares do Apex no ImageKit

O perfil usa a foto do Trakt por padrão. No desktop, selecione Editar perfil → Trocar foto → Escolher foto ou GIF do computador. Ajuste o enquadramento, escolha Usar no Apex e salve o perfil. Para remover, escolha Usar foto do Trakt e salve.

## Configuração

O projeto Nuvio Social usa a função social para verificar o usuário no Trakt e enviar o WebP ao ImageKit. Mantenha IMAGEKIT_URL_ENDPOINT e IMAGEKIT_PRIVATE_KEY nos segredos da função. A chave Apex Avatares precisa de leitura e escrita de mídia. Administração de conta deve permanecer desativada. Não armazene a chave no cliente ou em arquivos versionados.

A pasta /avatars contém arquivos públicos com nomes aleatórios. Quem tem o link pode abrir a imagem. O parâmetro tr=orig-true mantém a animação original e evita uma segunda conversão. O prefixo interno r2: foi preservado para compatibilidade com a validação existente no banco. Não há dependência do Cloudflare.

## Operação

- JPG e PNG viram WebP de 256 × 256 com até 30.000 bytes. GIFs animados viram WebP de até 500.000 bytes, 50 quadros e cinco segundos. O limite de entrada é 25 MB, 100 MP para fotos e 4 MP para GIF. O editor usa o primeiro quadro para o recorte.
- O banco guarda o dono, os identificadores e datas de controle. A gravação da nova referência precede a remoção da anterior pelo fileId do ImageKit. Reservas interrompidas expiram após 15 minutos. A limpeza é executada em gravações de perfil. Se falhar, a exclusão é tentada novamente na próxima gravação.
- Uma URL nova evita reutilizar a imagem antiga após a troca. Cópias em cache podem persistir até expirar.
- O plano Forever Free tem limites fixos de armazenamento e tráfego. Acompanhe o painel Usage analytics do ImageKit. Se o limite for atingido, a funcionalidade correspondente pode ficar indisponível.
