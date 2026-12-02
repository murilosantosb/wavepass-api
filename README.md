# WavePass API

API REST do WavePass para gerenciamento de usuários e eventos, com autenticação JWT e um assistente de IA para consultar eventos cadastrados.

## Tecnologias

- Java 21 e Spring Boot
- Spring Security e JWT
- Spring Data JPA
- MySQL ou PostgreSQL
- Spring AI com Groq
- Swagger / OpenAPI

## Funcionalidades

- Cadastro e login de usuários, com controle de acesso por perfil.
- Cadastro, edição, exclusão e consulta de eventos.
- Busca de eventos com filtros e paginação.
- Chat com o assistente Wave para encontrar eventos e consultar detalhes.

## Como executar

É necessário ter o JDK 21, um banco MySQL em execução e uma chave de API da Groq.

Na raiz do projeto, configure as variáveis de ambiente. Exemplo no PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE = "local"
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/wavepass_db?createDatabaseIfNotExist=true"
$env:SPRING_DATASOURCE_USERNAME = "root"
$env:SPRING_DATASOURCE_PASSWORD = "sua-senha-do-banco"
$env:GROQ_API_KEY = "sua-chave-groq"
$env:JWT_SECRET = "seu-segredo-jwt"
$env:WAVEPASS_MASTER_EMAIL = "email@wavepass.com"
$env:WAVEPASS_MASTER_PASSWORD = "sua-senha-de-administrador"
```

As variáveis `WAVEPASS_MASTER_EMAIL` e `WAVEPASS_MASTER_PASSWORD` configuram a conta inicial da equipe WavePass.

Inicie a aplicação no mesmo terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

No Linux ou macOS, configure as mesmas variáveis com `export` e execute `./mvnw spring-boot:run`.

A API ficará disponível em `http://localhost:8080`. Para usar a configuração padrão, sem o perfil `local`, defina `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` no lugar das variáveis `SPRING_DATASOURCE_*`.

## Documentação da API

Com a aplicação em execução, acesse o [Swagger UI](http://localhost:8080/swagger-ui/index.html) para consultar os endpoints e os formatos das requisições.

Para acessar rotas protegidas, faça login em `POST /api/wavepass/usuario/login` e envie o token retornado no cabeçalho `Authorization: Bearer <token>`.

## Testes

```powershell
.\mvnw.cmd test
```

## Licença

Este projeto está sob a [licença MIT](LICENSE).
