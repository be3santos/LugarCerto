# Plataforma de ingressos: guia de construção

Dec 24, 2026 · @Bernardo

Construa primeiro o fluxo de compra e publique a versão 1.0.0 na semana 7. E-mail, tempo real e painel entram depois, sobre um sistema que já funciona.

## Regras de negócio

- Cada assento de uma sessão está em um de três estados: `DISPONIVEL`, `RESERVADO` ou `VENDIDO`.
- A reserva dura 10 minutos. Vencido o prazo, o assento pode ser reservado por outra pessoa.
- Um assento nunca pode ser vendido duas vezes.
- Só quem reservou pode pagar, e só dentro do prazo.
- O organizador só gerencia e valida os próprios eventos.
- Cada ingresso é aceito na entrada uma única vez.

## Como usar o Git

Faça um commit a cada passo concluído das tabelas abaixo e um `push` ao fim de cada dia. Cada fase tem sua branch, que só vai para a `main` quando o checkpoint passar.

```bash
# no começo da fase
git switch main
git pull
git switch -c feature/nome-da-fase

# a cada passo
git status
git add <arquivos>
git commit -m "feat: descrição curta"
git push -u origin feature/nome-da-fase
```

No fim da fase, abra um Pull Request no GitHub, confira se o CI passou, revise as mudanças e faça o merge.

- Prefixos: `feat` (funcionalidade), `fix` (correção), `test`, `docs`, `refactor`, `chore` (configuração) e `ci`.
- Não faça commit de código que não compila.
- Nunca suba senhas, chaves ou o arquivo `.env`.
- Não edite uma migração do Flyway já aplicada. Crie outra (`V2__...`, `V3__...`).

## Fase 0: base do projeto

Branch: `chore/setup`. Instale JDK 21 ou mais recente, Docker, Node.js LTS, Git e sua IDE.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 0.1 | Criar o repositório no GitHub com `.gitignore` e README inicial (direto na `main`) | `chore: cria repositório` |
| 0.2 | Gerar o projeto em start.spring.io (versão estável, Maven) na pasta `backend/`: Web, Security, Data JPA, Validation, PostgreSQL, Flyway, Actuator, Testcontainers | `chore: cria projeto Spring Boot` |
| 0.3 | Criar `docker-compose.yml` com PostgreSQL e um `.env.example` | `chore: adiciona PostgreSQL com Docker Compose` |
| 0.4 | Configurar a conexão por variáveis de ambiente, Flyway e `ddl-auto=validate` | `chore: configura banco e Flyway` |
| 0.5 | Criar o workflow do GitHub Actions que roda `./mvnw verify` | `ci: executa testes a cada push` |

Organize os pacotes por funcionalidade: `auth`, `evento`, `reserva`, `pagamento`, `ingresso` e `comum`.

- [ ] **Checkpoint:** o banco sobe com `docker compose up -d`, a aplicação inicia e o CI está verde.

## Fase 1: autenticação

Branch: `feature/autenticacao`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 1.1 | Migração e entidade `Usuario` (e-mail único, perfil `CLIENTE` ou `ORGANIZADOR`) | `feat: cria tabela e entidade de usuário` |
| 1.2 | Endpoint de cadastro com validação e senha em BCrypt | `feat: adiciona cadastro de usuário` |
| 1.3 | Login que devolve JWT, usando o suporte do Spring Security (resource server) | `feat: adiciona login com JWT` |
| 1.4 | Restringir rotas por perfil | `feat: protege rotas por perfil` |
| 1.5 | Tratar erros em um `@RestControllerAdvice` | `feat: padroniza respostas de erro` |
| 1.6 | Adicionar Swagger (springdoc, versão compatível com seu Spring Boot) | `docs: adiciona Swagger` |
| 1.7 | Testar cadastro, login e acesso negado | `test: cobre autenticação` |

- [ ] **Checkpoint:** sem token a resposta é 401, e um cliente recebe 403 em rota de organizador.

## Fase 2: eventos, sessões e assentos

Branch: `feature/eventos`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 2.1 | Migrações de `evento`, `sala`, `assento`, `sessao` e `assento_sessao`, com restrição única em (`sessao_id`, `assento_id`) | `feat: modela eventos, sessões e assentos` |
| 2.2 | CRUD de eventos, limitado ao organizador dono | `feat: adiciona gestão de eventos` |
| 2.3 | Criar sala e gerar os assentos por fileiras e colunas | `feat: gera mapa de assentos` |
| 2.4 | Criar sessão (data, preço, sala), gerando os `assento_sessao` | `feat: adiciona sessões` |
| 2.5 | Listagem pública paginada e consulta do mapa | `feat: lista sessões e assentos` |
| 2.6 | Testar regras e permissões | `test: cobre eventos e sessões` |

- [ ] **Checkpoint:** pelo Swagger, um organizador cria uma sessão e um visitante vê os assentos. Outro organizador não consegue editá-la.

## Fase 3: reserva temporária

Branch: `feature/reserva`. Esta é a parte mais importante do projeto.

Reserve com uma única atualização condicional. O banco deixa apenas uma requisição alterar a linha:

```sql
UPDATE assento_sessao
SET status = 'RESERVADO', usuario_id = :usuario,
    expira_em = now() + interval '10 minutes'
WHERE id = :id
  AND (status = 'DISPONIVEL'
       OR (status = 'RESERVADO' AND expira_em < now()));
```

Se nenhuma linha for alterada, responda 409 (conflito).

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 3.1 | Endpoint de reserva com a atualização acima, em `@Transactional` | `feat: reserva assento por 10 minutos` |
| 3.2 | Reserva de vários assentos: ou todos, ou nenhum | `feat: reserva múltiplos assentos` |
| 3.3 | Job com `@Scheduled` que libera reservas vencidas | `feat: libera reservas expiradas` |
| 3.4 | Teste com Testcontainers e 100 threads no mesmo assento (sem `@Transactional` no teste) | `test: garante reserva única sob concorrência` |
| 3.5 | Testar expiração usando um prazo configurável | `test: cobre expiração de reserva` |

- [ ] **Checkpoint:** das 100 tentativas, exatamente 1 tem sucesso, e o teste passa várias vezes seguidas.

## Fase 4: pagamento e ingresso

Branch: `feature/pagamento`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 4.1 | Migrações de `pedido` e `ingresso` | `feat: modela pedidos e ingressos` |
| 4.2 | Pagamento simulado, com opção de aprovar ou recusar | `feat: adiciona pagamento simulado` |
| 4.3 | Na aprovação, mudar para `VENDIDO` só se a reserva for do usuário e não tiver vencido, na mesma transação do ingresso | `feat: confirma venda e emite ingresso` |
| 4.4 | Impedir que repetir a requisição gere outro pedido (chave de idempotência) | `fix: evita pagamento duplicado` |
| 4.5 | QR code com ZXing contendo um código aleatório (UUID) | `feat: gera QR code do ingresso` |
| 4.6 | Endpoint de validação que marca o ingresso como usado de forma atômica | `feat: valida ingresso na entrada` |
| 4.7 | Testar prazo vencido, pagamento recusado e ingresso reutilizado | `test: cobre pagamento e validação` |

- [ ] **Checkpoint:** a compra funciona pelo Swagger, e validar o mesmo ingresso pela segunda vez falha.

## Fase 5: frontend

Branch: `feature/frontend`. Use Vite com React e TypeScript na pasta `frontend/`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 5.1 | Criar o projeto, as rotas e o cliente HTTP | `chore: cria frontend React` |
| 5.2 | Liberar no backend o CORS para o endereço do frontend | `feat: configura CORS` |
| 5.3 | Telas de cadastro e login | `feat: adiciona telas de autenticação` |
| 5.4 | Lista de eventos e mapa de assentos | `feat: adiciona mapa de assentos` |
| 5.5 | Reserva com contagem regressiva e pagamento | `feat: adiciona fluxo de compra` |
| 5.6 | Meus ingressos com QR code | `feat: exibe ingressos do cliente` |
| 5.7 | Área do organizador e tela de validação (leitura por câmera ou código digitado) | `feat: adiciona área do organizador` |

- [ ] **Checkpoint:** uma pessoa compra um ingresso do começo ao fim sem usar o Swagger, inclusive no celular.

## Fase 6: deploy da primeira versão

Branch: `chore/deploy`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 6.1 | `Dockerfile` do backend em múltiplos estágios | `chore: adiciona Dockerfile` |
| 6.2 | Perfil de produção, com segredos em variáveis de ambiente | `chore: configura perfil de produção` |
| 6.3 | Incluir build e lint do frontend no CI | `ci: valida o frontend` |
| 6.4 | Publicar banco, backend e frontend (compare os planos gratuitos disponíveis) | `ci: configura deploy` |
| 6.5 | Criar dados de demonstração e documentar no README | `docs: adiciona link e instruções` |

Depois do merge, marque a versão:

```bash
git switch main
git pull
git tag v1.0.0
git push origin v1.0.0
```

- [ ] **Checkpoint:** o link público funciona em uma janela anônima, e nenhuma senha está no repositório.

## Fase 7: e-mail assíncrono

Branch: `feature/email`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 7.1 | Adicionar RabbitMQ e Mailpit (e-mails de teste) ao Docker Compose | `chore: adiciona RabbitMQ e Mailpit` |
| 7.2 | Publicar a mensagem só após o commit da venda (`@TransactionalEventListener`) | `feat: publica evento de compra` |
| 7.3 | Consumidor que envia o ingresso com o QR code | `feat: envia ingresso por e-mail` |
| 7.4 | Limitar tentativas e enviar falhas para uma fila de erros (DLQ) | `feat: trata falhas de envio` |
| 7.5 | Testar com RabbitMQ no Testcontainers | `test: cobre envio assíncrono` |

Em produção, confira se a hospedagem permite SMTP. Se não permitir, use uma API de e-mail.

- [ ] **Checkpoint:** a compra termina mesmo com o e-mail fora do ar, e a falha aparece na DLQ. Marque `v1.1.0`.

## Fase 8: assentos em tempo real

Branch: `feature/tempo-real`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 8.1 | Configurar WebSocket com STOMP | `feat: configura WebSocket` |
| 8.2 | Após o commit, avisar reserva, venda e liberação em um tópico por sessão | `feat: publica mudanças de assentos` |
| 8.3 | Atualizar o mapa no React e recarregá-lo ao reconectar | `feat: atualiza mapa em tempo real` |

- [ ] **Checkpoint:** com duas abas abertas, a reserva feita em uma aparece na outra sem recarregar. Marque `v1.2.0`.

## Fase 9: painel de vendas

Branch: `feature/painel`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 9.1 | Consultas de ingressos vendidos, receita e ocupação por sessão | `feat: adiciona métricas de vendas` |
| 9.2 | Tela do painel, restrita ao dono do evento | `feat: adiciona painel do organizador` |
| 9.3 | Testar os totais e as permissões | `test: cobre painel de vendas` |

- [ ] **Checkpoint:** os números batem com as compras de teste. Marque `v1.3.0`.

## Fase 10: entrega para o portfólio

Branch: `docs/entrega`.

| Passo | O que fazer | Commit |
| --- | --- | --- |
| 10.1 | README com objetivo, tecnologias, como rodar e link | `docs: completa README` |
| 10.2 | Diagrama da arquitetura e do banco | `docs: adiciona diagramas` |
| 10.3 | GIF da compra e explicação da solução de concorrência | `docs: adiciona demonstração` |

- [ ] **Checkpoint final:** alguém clona o repositório e roda o projeto seguindo só o README.
- [ ] Você explica em 2 minutos como evita a venda duplicada.
