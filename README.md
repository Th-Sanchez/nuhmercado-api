# nuhmercado-api

Backend do **NuhMercado** estruturado como monólito modular em **Java 21 + Spring Boot 3.4 + PostgreSQL 16 + Flyway + OpenAPI**.

## Módulos de Domínio

- `user` — Contas de usuários e preferências padrão de cálculo.
- `store` — Mercados físicos e dados geográficos (foco inicial em São Caetano do Sul).
- `catalog` — Catálogo em 2 níveis (`CanonicalProduct` e `ProductVariant`) com busca fuzzy (`pg_trgm`).
- `shoppinglist` — Listas de compras com preferência por menor preço ou marca(s).
- `receipt` — Pipeline híbrido de leitura de notinhas fiscais e aliases por mercado.
- `flyer` — Leitura de encartes/folhetos promocionais (Vision + Stub) e publicação em lote na base comunitária.
- `pricing` — Observações de preço, adaptadores plugáveis (`PriceSourceAdapter`, `ExternalPriceFeedAdapter`) e motor de otimização (1 mercado e divisão em até 2 mercados).
- `insights` — Sugestões de reposição por cadência de compras e alertas pessoais de preço-alvo.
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

### Mercados (`stores`)

- `GET /api/v1/stores?q=&city=&activeOnly=true&lat=&lng=&radiusKm=` — Lista ou busca mercados (seed inicial com 8 mercados de São Caetano do Sul), com ordenação opcional por proximidade (Haversine + fator urbano 1.25x) e tempo estimado.
- `GET /api/v1/stores/{id}` — Detalhes de um mercado.
- `POST /api/v1/stores` — Cadastra um novo mercado (CNPJ normalizado e único quando informado).
- `PATCH /api/v1/stores/{id}` — Atualiza dados de um mercado.
- `GET /api/v1/stores/{storeId}/reviews` — Resumo das médias (limpeza, infraestrutura, qualidade dos produtos, atendimento/caixa) e comentários recentes.
- `PUT /api/v1/stores/{storeId}/reviews/me` — Cria ou atualiza a avaliação do usuário autenticado (1 a 5 em cada critério + comentário opcional).
- `DELETE /api/v1/stores/{storeId}/reviews/me` — Remove a avaliação do usuário autenticado para o mercado.

### Catálogo em 2 Níveis (`catalog`)

- `GET /api/v1/catalog/products?q=&category=&limit=20` — Busca fuzzy (`pg_trgm`) de produtos canônicos.
- `GET /api/v1/catalog/products/{id}` — Detalhes do produto canônico com variantes e marcas disponíveis.
- `POST /api/v1/catalog/products` — Cria produto canônico.
- `GET /api/v1/catalog/products/{id}/variants` — Lista variantes de um produto canônico.
- `POST /api/v1/catalog/products/{id}/variants` — Cria variante com conversão automática para `base_quantity` e validação de EAN.
- `GET /api/v1/catalog/variants?q=&canonicalProductId=&ean=&limit=20` — Busca fuzzy de variantes.
- `GET /api/v1/catalog/variants/by-ean/{ean}` — Consulta variante por código EAN com fallback opcional para **Open Food Facts** (`OPEN_FOOD_FACTS_ENABLED=true`).
- `POST /api/v1/catalog/variants` — Cadastra variante vinculada a `canonicalProductId` (suporta EAN único).

### Listas de Compras (`shopping-lists`)

- `GET /api/v1/shopping-lists?status=ACTIVE|ARCHIVED` — Lista as listas do usuário autenticado.
- `POST /api/v1/shopping-lists` — Cria uma nova lista de compras.
- `GET /api/v1/shopping-lists/{listId}` — Detalhes e itens da lista.
- `PATCH /api/v1/shopping-lists/{listId}` — Atualiza nome ou status da lista.
- `DELETE /api/v1/shopping-lists/{listId}` — Exclui a lista.
- `POST /api/v1/shopping-lists/{listId}/items` — Adiciona item com preferência (`CHEAPEST`, `SPECIFIC_BRANDS`, `SPECIFIC_VARIANT`).
- `PATCH /api/v1/shopping-lists/{listId}/items/{itemId}` — Atualiza quantidade, preferência ou status (`PENDING`/`BOUGHT`).
- `DELETE /api/v1/shopping-lists/{listId}/items/{itemId}` — Remove item da lista.

### Notinhas Fiscais e Baixa Automática (`receipts`)

- `POST /api/v1/receipts/scan` (`multipart/form-data`) — Envia foto da notinha (+ `qrCodeRaw`/`accessKey`/`storeId` opcionais), deduplica por chave fiscal, extrai itens via IA Vision e pré-associa via `store_item_aliases`.
- `GET /api/v1/receipts?year=&month=&storeId=&page=0&size=20` — Lista histórico paginado de notinhas confirmadas do usuário autenticado (com filtros opcionais de mês/mercado).
- `GET /api/v1/receipts/summary/monthly?year=&month=` — Resumo mensal de gastos (total, quantidade de compras, ticket médio e distribuição por mercado).
- `GET /api/v1/receipts/price-variations?limit=20` — Variação percentual de preço normalizado dos produtos comprados pelo usuário em relação à compra anterior.
- `GET /api/v1/receipts/price-variations/{canonicalProductId}` — Histórico cronológico de preços observados de um produto canônico para o usuário autenticado.
- `GET /api/v1/receipts/{receiptId}` — Detalhes da notinha do usuário autenticado.
- `POST /api/v1/receipts/{receiptId}/confirm` — Confirma itens revisados, grava `price_observations`, aprende aliases verificados e dá baixa automática na lista ativa.
- `POST /api/v1/receipts/{receiptId}/undo-list-check` — Desfaz a baixa automática de itens específicos.

> **Configuração de IA Vision:** por padrão `VISION_PROVIDER=stub` (modo local determinístico sem chave externa). Para leitura real de fotos, defina `VISION_PROVIDER=gemini` e `GEMINI_API_KEY=<sua-chave>`.

### Preços Comunitários (`pricing`)

- `GET /api/v1/pricing/products/{canonicalProductId}/offers?includeExpired=false` — Lista ofertas vigentes anônimas (0-7d `HIGH`, 8-21d `MEDIUM`, 22-45d `LOW`; >45d `EXPIRED` ignorado por padrão) ordenadas pelo menor preço normalizado.
- `POST /api/v1/pricing/observations/manual` — Registra manualmente um preço observado na prateleira/encarte (`PriceSource.MANUAL`) com normalização automática pela unidade base.
- `POST /api/v1/pricing/feeds/import` — Importa em lote preços estruturados de um feed JSON externo (`PriceSource.EXTERNAL_API`).
- `GET /api/v1/shopping-lists/{listId}/optimize?lat=&lng=&maxRadiusKm=&costPerKm=&timePenaltyPerMin=&minSplitSavings=&secondStopPenalty=&minRating=` — Rankeia os mercados elegíveis (cobertura >= 50%) pelo menor **Custo Efetivo**, filtra opcionalmente por `minRating` (1.0 a 5.0) e avalia o bloco `bestSplitOption` (divisão em até 2 mercados com rota otimizada e limiar `minSplitSavings`).

### Encartes de Ofertas (`flyers`)

- `POST /api/v1/flyers/scan` (`multipart/form-data`) — Extrai ofertas promocionais de foto de encarte/folheto (Vision/Stub) com sugestão de variante por alias/fuzzy.
- `POST /api/v1/flyers/{id}/confirm` — Publica promoções revisadas em lote (`PriceSource.FLYER_OCR`, `promo = true`) sem alterar o histórico pessoal de gastos.

### Insights e Alertas (`insights` / `price-alerts`)

- `GET /api/v1/insights/replenishment?limit=10` — Sugere reposição por produto com base na cadência média de compras confirmadas do usuário.
- `GET /api/v1/price-alerts?onlyTriggered=false` — Lista alertas pessoais de preço-alvo avaliados contra ofertas comunitárias vigentes.
- `POST /api/v1/price-alerts` / `PATCH /api/v1/price-alerts/{id}` / `DELETE /api/v1/price-alerts/{id}` — CRUD de alertas de preço-alvo.

## Staging, Docker e Deploy (Render)

### Simular staging localmente com Docker

```powershell
docker compose -f docker-compose.staging.yml up -d --build
powershell -ExecutionPolicy Bypass -File .\scripts\e2e-mvp-smoke.ps1 -BaseUrl http://localhost:8080
docker compose -f docker-compose.staging.yml down -v
```

### Deploy no Render (Blueprint)

O arquivo `render.yaml` provisiona um **PostgreSQL 16** gerenciado e o **Web Service Docker** (`SPRING_PROFILES_ACTIVE=prod`) com healthcheck em `/actuator/health` e `JWT_SECRET` gerado automaticamente.

Variáveis obrigatórias no perfil `prod` (`application-prod.yml`):
- `DB_URL` ou (`DB_HOST`, `DB_PORT`, `DB_NAME`), `DB_USER`, `DB_PASSWORD`
- `JWT_SECRET` (mínimo 32 bytes aleatórios — sem fallback inseguro)
- `VISION_PROVIDER=gemini` e `GEMINI_API_KEY` (para leitura real de notinhas)
- `CORS_ALLOWED_ORIGINS` (padrão `*`), `SPRINGDOC_ENABLED` (padrão `false`)

## Testes

```powershell
mvn test
```
