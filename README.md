<<<<<<< HEAD
# Plataforma de ingressos

Plataforma de venda de ingressos com assentos marcados. Esta primeira etapa prepara a base do backend; as funcionalidades de negócio serão implementadas nas próximas fases.

## Tecnologias

- Java 21 e Spring Boot
- Maven
- PostgreSQL e Flyway
- Testcontainers

## Requisitos

- JDK 21
- Docker com Docker Compose

## Executar localmente

Na raiz do projeto, copie `.env.example` para `.env` (opcional; os valores padrão são para desenvolvimento local) e inicie o banco:

```powershell
Copy-Item .env.example .env
docker compose up -d
```

Em outro terminal, execute a aplicação:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

A aplicação inicia em `http://localhost:8080`. Para executar os testes, com Docker disponível:

```powershell
.\mvnw.cmd verify
```

O projeto usa Testcontainers nos testes e, por isso, o Docker precisa estar em execução. Não versione `.env` nem credenciais reais.
=======
# LugarCerto
Venda de ingressos com assentos marcados, reserva temporária e proteção contra venda duplicada. Java, Spring Boot e React.
>>>>>>> origin/main
