# Decisões e fluxos do projeto

Este documento registra regras de produto e escolhas técnicas que afetam autenticação, envio de e-mail e fotos de perfil. A referência dos endpoints HTTP continua sendo o Swagger UI, disponível em `/swagger-ui.html` quando a API está em execução.

## Cancelamento de caronas confirmadas

- O passageiro pode cancelar imediatamente a própria participação `CONFIRMADO` por `POST /api/caronas/{idCarona}/cancelar-participacao`, informando um `motivo` obrigatório de até 1000 caracteres. O cancelamento devolve a vaga e reabre uma carona `LOTADA` como `ATIVA`.
- O motorista pode cancelar uma participação específica por `PUT /api/caronas/{idCarona}/participacoes/{idParticipacao}/cancelar`, também informando motivo obrigatório. O passageiro afetado recebe um e-mail com o motivo.
- O motorista pode cancelar a carona inteira por `PUT /api/caronas/{idCarona}/cancelar`. Participações de passageiros pendentes ou confirmadas são canceladas e os passageiros afetados recebem um e-mail.
- Quando o passageiro cancela, o motorista recebe um e-mail com o motivo informado. Os e-mails são preparados após o commit; falhas de envio não desfazem o cancelamento.
- Apenas o dono da participação pode cancelá-la como passageiro, e apenas o motorista da carona pode cancelar participações de terceiros ou a carona inteira. As operações não são permitidas após a partida ou em caronas já encerradas.

## Confirmação de e-mail

- Contas novas começam com `email_verificado = false`; o login só é permitido após a confirmação.
- O cadastro (`POST /api/usuarios/register`) cria um token `CONFIRMACAO_EMAIL` válido por 24 horas e envia o link de confirmação.
- `POST /api/auth/confirmar-email` consome o token uma única vez. Token inválido, expirado ou já usado retorna `400`.
- `POST /api/auth/reenviar-confirmacao` sempre retorna uma mensagem genérica, para não revelar se um e-mail está cadastrado. O limite é um pedido por e-mail a cada dois minutos; esse limite vale mesmo quando a conta não existe.
- Se o envio do e-mail falhar durante o cadastro, a conta permanece criada. O usuário pode pedir o reenvio.
- Um token de confirmação usado invalida os demais tokens pendentes do mesmo tipo para aquela conta.

## Login e redefinição de senha

- Uma senha correta para uma conta ainda não confirmada retorna `403` com o código `EMAIL_NAO_VERIFICADO`. Uma senha incorreta continua retornando `401`.
- A redefinição começa em `POST /api/auth/esqueci-senha`. A resposta é genérica, exista ou não uma conta para o endereço informado.
- São permitidos até três pedidos de redefinição por e-mail a cada 15 minutos. O limite é mantido em memória: reiniciar a API o zera, e ele não é compartilhado entre instâncias.
- O token `RESET_SENHA` expira após 30 minutos, só pode ser usado uma vez e invalida outros tokens de redefinição pendentes da conta.
- A senha nova deve ter de 8 a 72 caracteres, com ao menos uma letra e um número. A aplicação armazena o hash BCrypt, nunca a senha em texto puro.
- Depois da redefinição, todos os refresh tokens da conta são revogados.

## CNH do motorista e moderação

- O cadastro inicial do perfil de motorista e da CNH ocorre em uma requisição: `POST /api/motorista/perfil` recebe `multipart/form-data` com `cnh`, `validadeCnh`, `arquivoFrente` e `arquivoVerso`. Os dois arquivos são obrigatórios, JPEG ou PNG válidos, até 2 MB cada, e não são redimensionados.
- O estado de API só fica `PENDENTE` depois que os dois lados foram validados e armazenados. Um perfil legado sem os dois arquivos é apresentado como `NAO_ENVIADA` e não entra na fila de moderação. Apenas CNHs completas podem ser aprovadas e liberar publicação de caronas.
- Após rejeição, o motorista pode reenviar os dois lados em `POST /api/motoristas/me/cnh` (multipart `arquivoFrente` e `arquivoVerso`). O reenvio devolve o status para `PENDENTE`, limpa motivo/auditoria anteriores e substitui os arquivos antigos após o commit.
- Os arquivos ficam em `arreda.storage.cnh-dir` (padrão `./uploads-cnh`), fora da pasta pública das fotos. **Não existe rota pública**: administradores acessam a frente por `GET /api/admin/cnh/{perfilMotoristaId}/arquivo/frente` e o verso por `.../arquivo/verso`.
- No Compose, o diretório `/app/uploads-cnh` usa o volume nomeado `arreda_cnh`, separado do volume público de fotos.
- Na inicialização do container, o entrypoint ajusta a propriedade dos diretórios montados para o usuário `arreda` antes de iniciar a JVM como não root; isso também corrige volumes nomeados já criados com proprietário root.
- A moderação fica em `/api/admin/cnh/{perfilMotoristaId}/aprovar` (com a data de validade conferida; vencida é recusada) e `.../rejeitar` (motivo obrigatório). Aprovação limpa o motivo; ambos registram `avaliadoPor` e `avaliadoEm` e disparam e-mail ao motorista (aprovação ou rejeição com o motivo). Contas excluídas/anonimizadas não recebem e-mail.
- O status e o motivo da rejeição ficam visíveis ao motorista em `GET /api/motoristas/me/cnh`.
## E-mail institucional no cadastro

- O cadastro (`POST /api/usuarios/register`) aceita apenas e-mails com domínio institucional. A lista de domínios vem da propriedade `arreda.dominios-permitidos` (padrão: `ifmg.edu.br,academico.ifmg.edu.br`) e pode ser alterada sem recompilar.
- O e-mail do aluno é `RA@academico.ifmg.edu.br` (RA numérico) e o de servidor, `@ifmg.edu.br`. A validação verifica somente o domínio, não o formato do RA.
- A comparação ignora maiúsculas e minúsculas: `Joao@ACADEMICO.IFMG.EDU.BR` é aceito e gravado em minúsculas.
- O domínio completo precisa constar da lista; um subdomínio parecido (`fulano@ifmg.edu.br.invasor.com`) é rejeitado.
- A regra vale somente no cadastro. Login, recuperação de senha e reenvio de confirmação aceitam qualquer e-mail, para não bloquear contas já existentes. Não há fluxo de convites no projeto.
- A mensagem de erro lista os domínios configurados, por exemplo: "Use seu e-mail institucional do IFMG (@ifmg.edu.br ou @academico.ifmg.edu.br)".

## E-mail em desenvolvimento

O envio usa SMTP. Para desenvolvimento, o projeto recomenda uma caixa de teste (por exemplo, Email Sandbox no Mailtrap), para que mensagens não sejam enviadas a destinatários reais.

1. Copie `.env.example` para `.env` e configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` e `MAIL_FROM` com os dados da caixa de teste.
2. `MAIL_SMTP_AUTH` e `MAIL_SMTP_STARTTLS` são opcionais; ambos ficam habilitados por padrão.
3. Para executar pela IDE, use a raiz do repositório como diretório de trabalho. O Spring importa o `.env` local. No Compose, as variáveis são passadas para o container pela configuração do serviço `api`.
4. `FRONTEND_URL` define a base dos links de confirmação e redefinição; o padrão local é `http://localhost:5173`.

Os arquivos `.env` são locais e ignorados pelo Git. Compartilhe apenas os nomes das variáveis, nunca os valores. Os templates de e-mail ficam em `src/main/resources/templates/`; os valores interpolados são escapados para HTML.

### Contas antigas em desenvolvimento

Contas criadas antes da exigência de confirmação podem continuar com `email_verificado = false`. Para liberar essas contas em um banco **local de desenvolvimento**, é possível executar:

```sql
UPDATE tb_usuarios SET email_verificado = true WHERE email_verificado = false;
```

Esse comando libera todas as contas afetadas; não o execute em um ambiente compartilhado ou de produção sem decidir como verificar cada conta.

## Fotos de perfil

- O cadastro continua aceitando JSON em `POST /api/usuarios/register`; também aceita `multipart/form-data` com a parte JSON `usuario` e uma parte opcional `foto`. A foto é validada e armazenada dentro da transação do cadastro, antes do envio da confirmação de e-mail.
- Upload e remoção usam o usuário autenticado: `POST /api/usuarios/me/foto` e `DELETE /api/usuarios/me/foto`. Um usuário não escolhe o ID de outra conta no corpo da requisição.
- `GET /api/usuarios/{id}/foto` é público para que as fotos possam aparecer em perfis e cards.
- O upload recebe a parte multipart `foto`, aceita imagens JPEG ou PNG de até 2 MB e verifica o conteúdo real do arquivo. A aplicação converte o resultado para JPEG com dimensão máxima de 512×512.
- Cada arquivo recebe uma chave aleatória em `foto/{uuid}.jpg`. O PostgreSQL guarda a chave em `foto_key`; o conteúdo da imagem fica no sistema de arquivos.
- No Compose, o diretório `/app/uploads` é montado no volume nomeado `arreda_uploads`. Na execução pela IDE, o padrão é `./uploads` na raiz do repositório. O caminho pode ser configurado com `ARREDA_UPLOAD_DIR`.
- Trocar a foto atualiza a chave do usuário e tenta remover o arquivo anterior após o commit do banco; falhas na remoção são registradas no log da API. Remover a foto apaga a chave e o arquivo associado.
- A rota pública de leitura envia `Cache-Control: no-store` para reduzir a retenção de fotos removidas no cache HTTP do navegador. Ela retorna `404` quando o usuário não tem foto; a limpeza imediata de caches antigos em outros navegadores não pode ser garantida pelo frontend.

## Documentação dos endpoints

O Swagger UI apresenta os contratos HTTP e pode ser aberto em <http://localhost:8080/swagger-ui.html> depois de iniciar a API. As regras de fluxo e as escolhas resumidas neste documento complementam essa referência.
