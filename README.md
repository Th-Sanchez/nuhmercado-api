# nuhmercado-api

Backend do **NuhMercado** estruturado como monólito modular em **Java 21 + Spring Boot 3.4 + PostgreSQL 16 + Flyway + OpenAPI**.

## Módulos de Domínio

- `user` — Contas de usuários e preferências padrão de cálculo.
- `store` — Mercados físicos e dados geográficos (foco inicial em São Caetano do Sul).
- `catalog` — Catálogo em 2 níveis (`CanonicalProduct` e `ProductVariant`) com busca fuzzy (`pg_trgm`).
- `shoppinglist` — Listas de compras com preferência por menor preço ou marca(s).
- `receipt` — Pipeline híbrido de leitura de notinhas fiscais e aliases por mercado.
- `pricing` — Observações de preço, adaptadores de fonte (`PriceSourceAdapter`) e motor de otimização.
- `shared` — Configurações globais (OpenAPI, CORS), tratamento de erros e healthcheck.

## Como rodar localmente

1. Copie `.env.example` para `.env` (opcional — os valores padrão já funcionam localmente).
2. Suba o PostgreSQL 16:
   ```powershell
   docker compose up -d
   ```
3. Execute a API:
   ```powershell
   mvn spring-boot:run
   ```

## Endpoints úteis

- Healthcheck da API: `http://localhost:8080/api/v1/health`
- Actuator Health: `http://localhost:8080/actuator/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

### Autenticação e Perfil (JWT)

- `POST /api/v1/auth/register` — Cadastra usuário e retorna `accessToken` e `refreshToken`.
- `POST /api/v1/auth/login` — Autentica usuário com e-mail e senha.
- `POST /api/v1/auth/refresh` — Renova os tokens usando um `refreshToken` válido.
- `GET /api/v1/users/me` — Consulta perfil e preferências *(requer Bearer access token)*.
- `PATCH /api/v1/users/me` — Atualiza nome e preferências padrão *(requer Bearer access token)*.

## Testes

```powershell
mvn test
```
