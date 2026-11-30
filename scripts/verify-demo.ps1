#Requires -Version 7.0
[CmdletBinding()]
param(
    [ValidateNotNullOrEmpty()]
    [string]$ProductJar
)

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

function Assert-ProductRunning([Diagnostics.Process]$process) {
    if ($process -and $process.HasExited) {
        throw "Product Service terminó con código $($process.ExitCode)."
    }
}

function Wait-ForDemoRegistration([Diagnostics.Process]$productProcess) {
    $deadline = [DateTime]::UtcNow.AddSeconds(60)
    do {
        Assert-ProductRunning $productProcess
        $registry = Invoke-RestMethod 'http://127.0.0.1:8761/eureka/apps' -Headers @{ Accept = 'application/json' } -TimeoutSec 5
        $registered = @($registry.applications.application | Where-Object { $_.instance.status -contains 'UP' } | ForEach-Object name)
        $missing = @('PRODUCT-SERVICE', 'CUSTOMER-SERVICE' | Where-Object { $_ -notin $registered })
        if ($missing.Count -eq 0) { return }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Eureka no marcó como UP a $($missing -join ', ') dentro de 60 segundos."
}

function Wait-ForFeign([string]$uri, [hashtable]$headers, [Diagnostics.Process]$productProcess) {
    $deadline = [DateTime]::UtcNow.AddSeconds(60)
    do {
        Assert-ProductRunning $productProcess
        $response = Invoke-WebRequest $uri -Headers $headers -SkipHttpErrorCheck -TimeoutSec 5
        if ([int]$response.StatusCode -ne 503) {
            Assert-Status $response 200
            return $response
        }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw 'Feign siguió devolviendo HTTP 503 durante 60 segundos.'
}

function Start-DemoProduct([IO.FileInfo]$jar, [string]$logPath) {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 8082)
    try {
        $listener.Start()
    } catch [Net.Sockets.SocketException] {
        throw 'El puerto 8082 debe estar libre para que el script pueda iniciar su instancia de productos.'
    } finally {
        $listener.Stop()
    }

    $java = (Get-Command java.exe -CommandType Application -TotalCount 1).Source
    $productArguments = @(
        '-jar'
        ('"{0}"' -f $jar.FullName)
        '--server.address=127.0.0.1'
        '--spring.profiles.active=default'
        '--spring.datasource.url=jdbc:h2:mem:verify-demo-products'
    )
    return Start-Process -FilePath $java -ArgumentList $productArguments -WorkingDirectory $jar.DirectoryName -WindowStyle Hidden -RedirectStandardOutput "$logPath.out" -RedirectStandardError "$logPath.err" -PassThru
}

function Stop-DemoProduct([Diagnostics.Process]$process) {
    if (!$process -or $process.HasExited) { return }
    $process.Kill()
    if (!$process.WaitForExit(10000)) { throw 'Product Service no se detuvo dentro de 10 segundos.' }
}

function Invoke-Demo([Diagnostics.Process]$productProcess) {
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

    Wait-ForDemoRegistration $productProcess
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
    $empty = Wait-ForFeign $customerProductsUrl $user $productProcess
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
    return @{ CustomerId = $customer.id; ProductId = $product.id; ProductsUrl = $customerProductsUrl; UserHeaders = $user }
}

$productProcess = $null
if ($ProductJar) {
    $jar = Get-Item -LiteralPath $ProductJar
    if ($jar -isnot [IO.FileInfo] -or $jar.Extension -ne '.jar') { throw 'ProductJar debe apuntar a un archivo .jar de Product Service.' }
    $logPath = Join-Path ([IO.Path]::GetTempPath()) "tp-demo-products-$([guid]::NewGuid())"
}

try {
    if ($ProductJar) { $productProcess = Start-DemoProduct $jar $logPath }
    $demo = Invoke-Demo $productProcess
    Write-Output "Flujo verificado. Cliente $($demo.CustomerId), producto $($demo.ProductId)."

    if ($ProductJar) {
        Stop-DemoProduct $productProcess
        $unavailable = Invoke-WebRequest $demo.ProductsUrl -Headers $demo.UserHeaders -SkipHttpErrorCheck -TimeoutSec 5
        Assert-Status $unavailable 503
        Write-Output 'Caída verificada. La consulta por Feign devolvió HTTP 503.'

        $productProcess = Start-DemoProduct $jar $logPath
        $recovered = Wait-ForFeign $demo.ProductsUrl $demo.UserHeaders $productProcess
        if ($recovered.Content.Trim() -ne '[]') { throw 'Se esperaba una lista vacía tras reiniciar productos con H2.' }
        Write-Output 'Recuperación verificada. La consulta por Feign devolvió HTTP 200 con [].'
    }
} catch {
    if ($productProcess) { Write-Warning "Logs de Product Service en $logPath.out y $logPath.err." }
    throw
} finally {
    Stop-DemoProduct $productProcess
}
