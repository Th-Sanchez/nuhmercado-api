param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
$BaseUrl = $BaseUrl.TrimEnd('/')

function Assert-Condition {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) {
        throw "FALHA E2E: $Message"
    }
}

Write-Host "==> NuhMercado E2E MVP Smoke Test ($BaseUrl)" -ForegroundColor Cyan

# 1. Healthchecks
$apiHealth = Invoke-RestMethod -Uri "$BaseUrl/api/v1/health" -Method Get
Assert-Condition ($apiHealth.status -eq "UP") "GET /api/v1/health não retornou UP"
$actuatorHealth = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -Method Get
Assert-Condition ($actuatorHealth.status -eq "UP") "GET /actuator/health não retornou UP"
Write-Host "[OK] Healthchecks (API + Actuator) UP" -ForegroundColor Green

# 2. Registro de usuário efêmero
$unique = [Guid]::NewGuid().ToString("N").Substring(0, 10)
$email = "smoke.$unique@nuhmercado.local"
$registerBody = @{
    name     = "Smoke Test Fam"
    email    = $email
    password = "SmokePassword123!"
} | ConvertTo-Json
$auth = Invoke-RestMethod -Uri "$BaseUrl/api/v1/auth/register" -Method Post -ContentType "application/json; charset=utf-8" -Body $registerBody
$token = $auth.accessToken
Assert-Condition (-not [string]::IsNullOrWhiteSpace($token)) "accessToken vazio no registro"
$headers = @{ Authorization = "Bearer $token" }
Write-Host "[OK] Usuário cadastrado ($email)" -ForegroundColor Green

# 3. Mercados de São Caetano do Sul (seed)
$stores = Invoke-RestMethod -Uri "$BaseUrl/api/v1/stores" -Method Get -Headers $headers
Assert-Condition ($stores.Count -ge 1) "Nenhum mercado encontrado no seed"
$store = $stores[0]
Write-Host "[OK] Mercados carregados ($($stores.Count)). Selecionado: $($store.name)" -ForegroundColor Green

# 4. Catálogo (arroz e café)
$riceVariants = Invoke-RestMethod -Uri "$BaseUrl/api/v1/catalog/variants?q=Camil" -Method Get -Headers $headers
$coffeeVariants = Invoke-RestMethod -Uri "$BaseUrl/api/v1/catalog/variants?q=Pilao" -Method Get -Headers $headers
Assert-Condition ($riceVariants.Count -ge 1) "Variante Camil não encontrada"
Assert-Condition ($coffeeVariants.Count -ge 1) "Variante Pilão não encontrada"
$rice = $riceVariants[0]
$coffee = $coffeeVariants[0]
Write-Host "[OK] Catálogo verificado ($($rice.variantName), $($coffee.variantName))" -ForegroundColor Green

# 5. Criação da lista e inclusão de itens
$listBody = @{ name = "Lista Smoke $unique" } | ConvertTo-Json
$list = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $listBody

$item1Body = @{
    canonicalProductId = $rice.canonicalProductId
    desiredQuantity    = 5
    desiredUnit        = "kg"
    preferenceMode     = "SPECIFIC_VARIANT"
    preferredVariantId = $rice.id
} | ConvertTo-Json
$null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($list.id)/items" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $item1Body

$item2Body = @{
    canonicalProductId = $coffee.canonicalProductId
    desiredQuantity    = 500
    desiredUnit        = "g"
    preferenceMode     = "CHEAPEST"
} | ConvertTo-Json
$null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($list.id)/items" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $item2Body
Write-Host "[OK] Lista criada com 2 itens ($($list.id))" -ForegroundColor Green

# 6. Upload de notinha via curl.exe com PNG 1x1 temporário (modo stub)
$tmpPng = [System.IO.Path]::Combine([System.IO.Path]::GetTempPath(), "nuhmercado-smoke-$unique.png")
$pngBytes = [Convert]::FromBase64String("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==")
[System.IO.File]::WriteAllBytes($tmpPng, $pngBytes)

try {
    $accessKey = "352612" + (Get-Random -Minimum 10000000 -Maximum 99999999).ToString() + "65001000000001100000000" + (Get-Random -Minimum 1000000 -Maximum 9999999).ToString()
    if ($accessKey.Length -gt 44) { $accessKey = $accessKey.Substring(0, 44) }
    $scanRaw = & curl.exe -sS -w "`n%{http_code}" `
        -X POST "$BaseUrl/api/v1/receipts/scan" `
        -H "Authorization: Bearer $token" `
        -F "image=@$tmpPng;type=image/png" `
        -F "accessKey=$accessKey" `
        -F "storeId=$($store.id)"
    $lines = $scanRaw -split "`n"
    $httpCode = $lines[-1].Trim()
    $scanJson = ($lines[0..($lines.Length - 2)] -join "`n")
    Assert-Condition ($httpCode -eq "201") "POST /api/v1/receipts/scan retornou HTTP $httpCode : $scanJson"
    $scanned = $scanJson | ConvertFrom-Json
    Write-Host "[OK] Notinha escaneada ($($scanned.id), $($scanned.items.Count) itens)" -ForegroundColor Green

    # 7. Confirmação com baixa automática
    $confirmBody = @{
        storeId        = $store.id
        purchasedAt    = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
        totalAmount    = 54.90
        shoppingListId = $list.id
        autoCheckList  = $true
        items          = @(
            @{
                rawCode          = "001"
                rawDescription   = "ARR BCO CAMIL T1 5KG"
                quantity         = 1
                unit             = "UN"
                unitPrice        = 29.90
                discount         = 0
                totalPrice       = 29.90
                productVariantId = $rice.id
            },
            @{
                rawCode          = "002"
                rawDescription   = "CAFE PILAO TRAD 500G"
                quantity         = 1
                unit             = "UN"
                unitPrice        = 25.00
                discount         = 0
                totalPrice       = 25.00
                productVariantId = $coffee.id
            }
        )
    } | ConvertTo-Json -Depth 5

    $confirmed = Invoke-RestMethod -Uri "$BaseUrl/api/v1/receipts/$($scanned.id)/confirm" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $confirmBody
    Assert-Condition ($confirmed.receipt.status -eq "CONFIRMED") "Status da notinha não ficou CONFIRMED"
    Assert-Condition ($confirmed.autoCheckedItems.Count -eq 2) "Esperados 2 itens baixados automaticamente, obtido $($confirmed.autoCheckedItems.Count)"
    Write-Host "[OK] Notinha confirmada com baixa automática ($($confirmed.autoCheckedItems.Count) itens, $($confirmed.priceObservationsCreated) preços)" -ForegroundColor Green

    # 8. Conferir lista com itens BOUGHT
    $listDetail = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($list.id)" -Method Get -Headers $headers
    $boughtCount = ($listDetail.items | Where-Object { $_.status -eq "BOUGHT" }).Count
    Assert-Condition ($boughtCount -eq 2) "Esperados 2 itens BOUGHT na lista, obtido $boughtCount"
    Write-Host "[OK] Lista atualizada ($boughtCount/2 itens marcados como BOUGHT)" -ForegroundColor Green

    # 9. Resumo mensal e variações
    $now = Get-Date
    $summary = Invoke-RestMethod -Uri "$BaseUrl/api/v1/receipts/summary/monthly?year=$($now.Year)&month=$($now.Month)" -Method Get -Headers $headers
    Assert-Condition ($summary.receiptCount -ge 1) "Resumo mensal não retornou a compra confirmada"
    $variations = Invoke-RestMethod -Uri "$BaseUrl/api/v1/receipts/price-variations?limit=10" -Method Get -Headers $headers
    Assert-Condition ($variations.Count -ge 2) "Variações de preço não retornaram os 2 produtos"
    Write-Host "[OK] Histórico validado (total R$ $($summary.totalSpent), $($summary.receiptCount) compra(s), $($variations.Count) variações)" -ForegroundColor Green

    # 10. Fase 2 — Usuário A registra preço manual em um segundo mercado
    $store2 = if ($stores.Count -ge 2) { $stores[1] } else { $stores[0] }
    $manualRiceBody = @{
        storeId          = $store2.id
        productVariantId = $rice.id
        price            = 26.50
        promo            = $true
    } | ConvertTo-Json
    $manualRice = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $manualRiceBody
    Assert-Condition ($manualRice.freshness -eq "HIGH") "Oferta manual de arroz deveria ter freshness HIGH, obtido $($manualRice.freshness)"

    $manualCoffeeBody = @{
        storeId          = $store2.id
        productVariantId = $coffee.id
        price            = 23.90
        promo            = $false
    } | ConvertTo-Json
    $manualCoffee = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $manualCoffeeBody
    Assert-Condition ($manualCoffee.freshness -eq "HIGH") "Oferta manual de café deveria ter freshness HIGH, obtido $($manualCoffee.freshness)"
    Write-Host "[OK] Fase 2: Preços manuais registrados em $($store2.name) (freshness HIGH)" -ForegroundColor Green

    # 11. Fase 2 — Usuário B configura SCS e consulta ofertas anônimas + distância
    $emailB = "smoke.b.$unique@nuhmercado.local"
    $registerBBody = @{
        name     = "Smoke Test Vizinho"
        email    = $emailB
        password = "SmokePassword123!"
    } | ConvertTo-Json
    $authB = Invoke-RestMethod -Uri "$BaseUrl/api/v1/auth/register" -Method Post -ContentType "application/json; charset=utf-8" -Body $registerBBody
    $headersB = @{ Authorization = "Bearer $($authB.accessToken)" }

    $profileBBody = @{
        defaultLatitude  = -23.6229
        defaultLongitude = -46.5548
        maxRadiusKm      = 10.0
        costPerKm        = 1.50
    } | ConvertTo-Json
    $profileB = Invoke-RestMethod -Uri "$BaseUrl/api/v1/users/me" -Method Patch -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $profileBBody
    Assert-Condition ($null -ne $profileB.defaultLatitude -and $null -ne $profileB.defaultLongitude) "Perfil do Usuário B não salvou coordenadas padrão"

    $nearbyStores = Invoke-RestMethod -Uri "$BaseUrl/api/v1/stores?lat=-23.6229&lng=-46.5548&radiusKm=10" -Method Get -Headers $headersB
    Assert-Condition ($nearbyStores.Count -ge 1) "GET /api/v1/stores com lat/lng não retornou mercados"
    Assert-Condition ($null -ne $nearbyStores[0].distanceKm) "distanceKm veio nulo em GET /api/v1/stores com lat/lng"

    $offers = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/products/$($rice.canonicalProductId)/offers" -Method Get -Headers $headersB
    Assert-Condition ($offers.offersCount -ge 1) "Usuário B não recebeu ofertas comunitárias de arroz"
    $firstOfferProps = $offers.offers[0].PSObject.Properties.Name
    Assert-Condition (-not ($firstOfferProps -contains "userId") -and -not ($firstOfferProps -contains "receiptId")) "Oferta comunitária expôs dados privados (userId/receiptId)"
    Write-Host "[OK] Fase 2: Usuário B consultou $($offers.offersCount) oferta(s) anônima(s) e distância ($($nearbyStores[0].distanceKm) km)" -ForegroundColor Green

    # 12. Fase 2 — Usuário B cria lista e executa otimização /optimize
    $listBBody = @{ name = "Lista Otimizar $unique" } | ConvertTo-Json
    $listB = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists" -Method Post -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $listBBody

    $itemB1Body = @{
        canonicalProductId = $rice.canonicalProductId
        desiredQuantity    = 5
        desiredUnit        = "kg"
        preferenceMode     = "SPECIFIC_VARIANT"
        preferredVariantId = $rice.id
    } | ConvertTo-Json
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($listB.id)/items" -Method Post -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $itemB1Body

    $itemB2Body = @{
        canonicalProductId = $coffee.canonicalProductId
        desiredQuantity    = 500
        desiredUnit        = "g"
        preferenceMode     = "CHEAPEST"
    } | ConvertTo-Json
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($listB.id)/items" -Method Post -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $itemB2Body

    $opt = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($listB.id)/optimize" -Method Get -Headers $headersB
    Assert-Condition ($null -ne $opt.bestStore) "Otimizador não retornou bestStore"
    Assert-Condition ($opt.eligibleStores.Count -ge 1) "Otimizador não retornou eligibleStores"
    Assert-Condition ($opt.bestStore.effectiveCost -gt 0) "effectiveCost do bestStore deve ser > 0"
    Assert-Condition ($null -ne $opt.bestStore.distanceKm) "distanceKm do bestStore veio nulo"
    Assert-Condition ($opt.bestStore.coveragePercent -ge 50) "Cobertura do bestStore abaixo de 50%: $($opt.bestStore.coveragePercent)"
    Write-Host "[OK] Fase 2: Otimização concluída — Melhor: $($opt.bestStore.storeName) (R$ $($opt.bestStore.effectiveCost), $($opt.bestStore.distanceKm) km, $($opt.bestStore.coveragePercent)%)" -ForegroundColor Green

    # 13. Fase 3 — Split de até 2 mercados (preços complementares entre $store e $store2)
    $riceHighBody = @{ storeId = $store.id; productVariantId = $rice.id; price = 55.00; promo = $false } | ConvertTo-Json
    $coffeeLowBody = @{ storeId = $store.id; productVariantId = $coffee.id; price = 14.00; promo = $true } | ConvertTo-Json
    $riceLowBody = @{ storeId = $store2.id; productVariantId = $rice.id; price = 20.00; promo = $true } | ConvertTo-Json
    $coffeeHighBody = @{ storeId = $store2.id; productVariantId = $coffee.id; price = 52.00; promo = $false } | ConvertTo-Json
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $riceHighBody
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $coffeeLowBody
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $riceLowBody
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/observations/manual" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $coffeeHighBody

    $optSplit = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($listB.id)/optimize?costPerKm=1.50&minSplitSavings=5.00" -Method Get -Headers $headersB
    Assert-Condition ($null -ne $optSplit.bestSplitOption) "Otimizador não retornou bestSplitOption"
    Assert-Condition ($optSplit.bestSplitOption.stops.Count -eq 2) "bestSplitOption deveria ter 2 paradas"
    Write-Host "[OK] Fase 3: Split 2 mercados validado (economia R$ $($optSplit.bestSplitOption.savingsVsBestSingleStore), recomendada=$($optSplit.bestSplitOption.recommended))" -ForegroundColor Green

    # 14. Fase 3 — Cadastro e lookup por EAN
    $smokeEan = "7898888" + (Get-Random -Minimum 100000 -Maximum 999999).ToString()
    $createVarBody = @{
        canonicalProductId = $rice.canonicalProductId
        brand              = "Marca Smoke"
        variantName        = "Arroz Smoke $unique 1kg"
        packageQuantity    = 1
        packageUnit        = "kg"
        ean                = $smokeEan
    } | ConvertTo-Json
    $createdVar = Invoke-RestMethod -Uri "$BaseUrl/api/v1/catalog/variants" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $createVarBody
    $eanLookup = Invoke-RestMethod -Uri "$BaseUrl/api/v1/catalog/variants/by-ean/$smokeEan" -Method Get -Headers $headersB
    Assert-Condition ($eanLookup.foundLocally -eq $true -and $eanLookup.variant.id -eq $createdVar.id) "Lookup por EAN não encontrou a variante criada"
    Write-Host "[OK] Fase 3: EAN cadastrado e localizado ($smokeEan)" -ForegroundColor Green

    # 15. Fase 3 — Importação de encarte (Vision stub) + Feed JSON externo (EXTERNAL_API)
    $flyerScanRaw = & curl.exe -sS -w "`n%{http_code}" `
        -X POST "$BaseUrl/api/v1/flyers/scan" `
        -H "Authorization: Bearer $token" `
        -F "image=@$tmpPng;type=image/png" `
        -F "storeId=$($store2.id)"
    $flyerLines = $flyerScanRaw -split "`n"
    $flyerCode = $flyerLines[-1].Trim()
    $flyerJson = ($flyerLines[0..($flyerLines.Length - 2)] -join "`n")
    Assert-Condition ($flyerCode -eq "201") "POST /api/v1/flyers/scan retornou HTTP $flyerCode : $flyerJson"
    $scannedFlyer = $flyerJson | ConvertFrom-Json

    $confirmFlyerBody = @{
        storeId = $store2.id
        items   = @(
            @{
                rawDescription   = "Arroz Camil 5kg Encarte"
                promoPrice       = 22.90
                productVariantId = $rice.id
            }
        )
    } | ConvertTo-Json -Depth 5
    $confirmedFlyer = Invoke-RestMethod -Uri "$BaseUrl/api/v1/flyers/$($scannedFlyer.id)/confirm" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $confirmFlyerBody
    Assert-Condition ($confirmedFlyer.flyer.status -eq "CONFIRMED" -and $confirmedFlyer.priceObservationsCreated -eq 1) "Confirmação de encarte falhou"

    $feedBody = @{
        feedName = "SMOKE_JSON_FEED"
        storeId  = $store2.id
        items    = @(
            @{
                ean   = $smokeEan
                price = 4.99
                promo = $true
            }
        )
    } | ConvertTo-Json -Depth 5
    $feedRes = Invoke-RestMethod -Uri "$BaseUrl/api/v1/pricing/feeds/import" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $feedBody
    Assert-Condition ($feedRes.importedCount -eq 1 -and $feedRes.offers[0].source -eq "EXTERNAL_API") "Importação de feed externo falhou"
    Write-Host "[OK] Fase 3: Encarte (FLYER_OCR) e Feed Externo (EXTERNAL_API) validados" -ForegroundColor Green

    # 16. Fase 3 — Sugestão de reposição por cadência (2ª notinha 15 dias atrás)
    $accessKey2 = "352612" + (Get-Random -Minimum 10000000 -Maximum 99999999).ToString() + "65001000000002100000000" + (Get-Random -Minimum 1000000 -Maximum 9999999).ToString()
    if ($accessKey2.Length -gt 44) { $accessKey2 = $accessKey2.Substring(0, 44) }
    $scan2Raw = & curl.exe -sS -w "`n%{http_code}" `
        -X POST "$BaseUrl/api/v1/receipts/scan" `
        -H "Authorization: Bearer $token" `
        -F "image=@$tmpPng;type=image/png" `
        -F "accessKey=$accessKey2" `
        -F "storeId=$($store.id)"
    $scan2Lines = $scan2Raw -split "`n"
    $scan2Code = $scan2Lines[-1].Trim()
    $scan2Json = ($scan2Lines[0..($scan2Lines.Length - 2)] -join "`n")
    Assert-Condition ($scan2Code -eq "201") "2º scan de notinha retornou HTTP $scan2Code : $scan2Json"
    $scanned2 = $scan2Json | ConvertFrom-Json

    $confirm2Body = @{
        storeId       = $store.id
        purchasedAt   = (Get-Date).ToUniversalTime().AddDays(-15).ToString("yyyy-MM-ddTHH:mm:ssZ")
        totalAmount   = 29.90
        autoCheckList = $false
        items         = @(
            @{
                rawCode          = "001"
                rawDescription   = "ARR BCO CAMIL T1 5KG"
                quantity         = 1
                unit             = "UN"
                unitPrice        = 29.90
                discount         = 0
                totalPrice       = 29.90
                productVariantId = $rice.id
            }
        )
    } | ConvertTo-Json -Depth 5
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/receipts/$($scanned2.id)/confirm" -Method Post -Headers $headers -ContentType "application/json; charset=utf-8" -Body $confirm2Body

    $replenish = Invoke-RestMethod -Uri "$BaseUrl/api/v1/insights/replenishment?limit=10" -Method Get -Headers $headers
    Assert-Condition ($replenish.Count -ge 1) "Sugestão de reposição não retornou nenhum produto"
    Write-Host "[OK] Fase 3: Sugestão de reposição validada ($($replenish[0].canonicalProductName), intervalo ~$($replenish[0].averageIntervalDays)d)" -ForegroundColor Green

    # 17. Fase 3 — Alerta de preço-alvo disparado
    $alertBody = @{
        canonicalProductId    = $rice.canonicalProductId
        targetNormalizedPrice = 99.00
    } | ConvertTo-Json
    $createdAlert = Invoke-RestMethod -Uri "$BaseUrl/api/v1/price-alerts" -Method Post -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $alertBody
    Assert-Condition ($createdAlert.triggered -eq $true) "Alerta de preço deveria ter disparado imediatamente"
    $triggeredAlerts = Invoke-RestMethod -Uri "$BaseUrl/api/v1/price-alerts?onlyTriggered=true" -Method Get -Headers $headersB
    Assert-Condition ($triggeredAlerts.Count -ge 1) "GET /api/v1/price-alerts?onlyTriggered=true não retornou alerta"
    Write-Host "[OK] Fase 3: Alerta de preço-alvo disparado ($($triggeredAlerts[0].currentBestStoreName) R$ $($triggeredAlerts[0].currentBestNormalizedPrice))" -ForegroundColor Green

    # 18. Fase 4 — Avaliações de mercados (4 critérios) e filtro minRating no otimizador
    $badReviewBody = @{
        cleanlinessRating     = 2
        infrastructureRating  = 2
        productQualityRating  = 2
        serviceCheckoutRating = 2
        comment               = "Fila longa e corredor apertado"
    } | ConvertTo-Json
    $goodReviewBody = @{
        cleanlinessRating     = 5
        infrastructureRating  = 5
        productQualityRating  = 5
        serviceCheckoutRating = 4
        comment               = "Excelente limpeza e hortifruti"
    } | ConvertTo-Json
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/stores/$($store.id)/reviews/me" -Method Put -Headers $headers -ContentType "application/json; charset=utf-8" -Body $badReviewBody
    $null = Invoke-RestMethod -Uri "$BaseUrl/api/v1/stores/$($store2.id)/reviews/me" -Method Put -Headers $headersB -ContentType "application/json; charset=utf-8" -Body $goodReviewBody

    $reviewOverview = Invoke-RestMethod -Uri "$BaseUrl/api/v1/stores/$($store2.id)/reviews" -Method Get -Headers $headers
    Assert-Condition ($reviewOverview.summary.ratingsCount -ge 1 -and $reviewOverview.summary.averageRating -ge 4.0) "Resumo de avaliações de store2 inválido"

    $optFiltered = Invoke-RestMethod -Uri "$BaseUrl/api/v1/shopping-lists/$($listB.id)/optimize?minRating=4.0" -Method Get -Headers $headersB
    Assert-Condition ($null -ne $optFiltered.bestStore) "Otimizador com minRating=4.0 não retornou bestStore"
    Assert-Condition ($optFiltered.bestStore.storeId -eq $store2.id) "Otimizador com minRating=4.0 deveria selecionar store2"
    Assert-Condition ($optFiltered.bestStore.averageRating -ge 4.0) "bestStore retornou nota abaixo do filtro minRating=4.0"
    Write-Host "[OK] Fase 4: Avaliações e filtro minRating=4.0 validados ($($optFiltered.bestStore.storeName) ★ $($optFiltered.bestStore.averageRating))" -ForegroundColor Green

    Write-Host ""
    Write-Host "SUCESSO: Fluxo E2E completo (Fase 1 + Fase 2 + Fase 3 + Avaliações) validado ponta a ponta!" -ForegroundColor Green
}
finally {
    if (Test-Path $tmpPng) {
        Remove-Item $tmpPng -Force -ErrorAction SilentlyContinue
    }
}
