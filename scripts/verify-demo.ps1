$ErrorActionPreference = 'Stop'

function Assert-Status($response, [int]$expected) {
    if ([int]$response.StatusCode -ne $expected) {
        throw "Se esperaba HTTP $expected, se recibió $($response.StatusCode)."
    }
}

function Get-DemoBearer([string]$username, [string]$password) {
    if ([string]::IsNullOrWhiteSpace($password)) { throw "Falta la contraseña de demo para $username." }
    $login = @{ username = $username; password = $password } | ConvertTo-Json
    $session = Invoke-RestMethod 'http://127.0.0.1:8081/auth/login' -Method Post -ContentType 'application/json' -Body $login
    return @{ Authorization = "Bearer $($session.accessToken)" }
}

$config = @{
    'customer-service' = 8081
    'product-service' = 8082
}
foreach ($service in $config.Keys) {
    $environment = Invoke-RestMethod "http://127.0.0.1:8888/$service/default"
    $source = @($environment.propertySources | Where-Object name -Like "*/$service.yml")
    if ($source.Count -ne 1 -or $source[0].source.'server.port' -ne $config[$service]) {
        throw "Config Server no devolvió el puerto desde $service.yml."
    }
}

$registry = Invoke-RestMethod 'http://127.0.0.1:8761/eureka/apps' -Headers @{ Accept = 'application/json' }
$registered = @($registry.applications.application | ForEach-Object name)
foreach ($name in @('PRODUCT-SERVICE', 'CUSTOMER-SERVICE')) {
    if ($name -notin $registered) { throw "$name todavía no está registrado en Eureka." }
}

$admin = Get-DemoBearer 'admin' $env:DEMO_ADMIN_PASSWORD
$user = Get-DemoBearer 'user' $env:DEMO_USER_PASSWORD
$customersUrl = 'http://127.0.0.1:8081/customers'
$customerBody = @'
{"name":"Cliente de prueba","document":"DEMO-001","email":"cliente@example.test","balance":0.10}
'@
Assert-Status (Invoke-WebRequest $customersUrl -SkipHttpErrorCheck) 401
Assert-Status (Invoke-WebRequest $customersUrl -Method Post -Headers $user -ContentType 'application/json' -Body $customerBody -SkipHttpErrorCheck) 403
Assert-Status (Invoke-WebRequest $customersUrl -Method Post -Headers $admin -ContentType 'application/json' -Body '{}' -SkipHttpErrorCheck) 400
$customerResponse = Invoke-WebRequest $customersUrl -Method Post -Headers $admin -ContentType 'application/json' -Body $customerBody
Assert-Status $customerResponse 201
$customer = $customerResponse.Content | ConvertFrom-Json
$customerUrl = "$customersUrl/$($customer.id)"
$customerProductsUrl = "$customerUrl/products"
Assert-Status (Invoke-WebRequest $customerUrl -Method Put -Headers $user -ContentType 'application/json' -Body $customerBody -SkipHttpErrorCheck) 403
$updatedBody = $customerBody.Replace('Cliente de prueba', 'Cliente actualizado')
Assert-Status (Invoke-WebRequest $customerUrl -Method Put -Headers $admin -ContentType 'application/json' -Body $updatedBody) 200
$updated = Invoke-RestMethod $customerUrl -Headers $user
if ($updated.name -ne 'Cliente actualizado' -or [decimal]$updated.balance -ne 0.10d) {
    throw 'La consulta del cliente no refleja la actualización y el importe.'
}
Assert-Status (Invoke-WebRequest "$customersUrl/9223372036854775807/products" -Headers $user -SkipHttpErrorCheck) 404
$empty = Invoke-WebRequest $customerProductsUrl -Headers $user
Assert-Status $empty 200
if ($empty.Content.Trim() -ne '[]') { throw 'El cliente nuevo debería tener una lista vacía.' }

$body = @{ name = 'Producto de prueba'; customerId = $customer.id } | ConvertTo-Json
$productResponse = Invoke-WebRequest 'http://127.0.0.1:8082/products' -Method Post -ContentType 'application/json' -Body $body
Assert-Status $productResponse 201
$product = $productResponse.Content | ConvertFrom-Json
$direct = Invoke-WebRequest "http://127.0.0.1:8082/products/customer/$($customer.id)"
$viaFeign = Invoke-WebRequest $customerProductsUrl -Headers $user
Assert-Status $direct 200
Assert-Status $viaFeign 200
foreach ($response in @($direct, $viaFeign)) {
    $items = @($response.Content | ConvertFrom-Json)
    if ($items.Count -ne 1 -or $items[0].id -ne $product.id -or $items[0].customerId -ne $customer.id) {
        throw 'La consulta no devolvió el producto asociado al cliente.'
    }
}

Write-Output "Flujo verificado. Cliente $($customer.id), producto $($product.id)."
