# Customer Service · TP final de Java

API de clientes con autenticación JWT y consulta de productos por Feign.

| Repositorio | Rol | Puerto |
| --- | --- | --- |
| [tp-config-repo](https://github.com/Supertraining/tp-config-repo) | Configuración Git | — |
| [config-server](https://github.com/Supertraining/config-server) | Entrega los YAML centralizados | 8888 |
| [eureka-server](https://github.com/Supertraining/eureka-server) | Registro de servicios | 8761 |
| [product-service](https://github.com/Supertraining/product-service) | Alta y consulta de productos | 8082 |
| [customer-service](https://github.com/Supertraining/customer-service) | Clientes, login y consulta de productos | 8081 |

```mermaid
flowchart LR
  Git[Configuración Git] --> Config[Config Server]
  Config --> Customer[Customer Service]
  Config --> Product[Product Service]
  Customer --> Eureka[Eureka]
  Product --> Eureka
  Customer -->|Feign: product-service| Product
```

## Clonar y verificar la entrega

Ejecutá este bloque desde una carpeta vacía para clonar los cinco repositorios como carpetas hermanas y ver el commit de cada uno.

```powershell
$github = 'https://github.com/Supertraining'
$repositories = 'tp-config-repo', 'config-server', 'eureka-server', 'product-service', 'customer-service'
foreach ($repository in $repositories) {
    git clone --branch main "$github/$repository.git"
    if ($LASTEXITCODE -ne 0) { throw "No se pudo clonar $repository." }
    git -C $repository rev-parse HEAD
}
```

Usá `https://github.com/Supertraining/tp-config-repo.git` para `CONFIG_REPO_URI` en la terminal de Config Server. Las consultas a `/customer-service/default` y `/product-service/default` del paso de arranque permiten confirmar qué archivos y qué commit está sirviendo (`propertySources` y `version`).

## Arranque local

Usá Java 21 y PowerShell 7. Cloná los repositorios como carpetas hermanas e iniciá cada aplicación desde su propia carpeta y terminal con `./mvnw.cmd spring-boot:run`. El Wrapper descarga Maven y las dependencias en el primer uso.

1. **Config Server.** Configurá `CONFIG_REPO_URI` con la URL Git HTTPS pública de `tp-config-repo`. Para ensayar con las carpetas locales, usá el comando del README de Config Server. Comprobá en `http://127.0.0.1:8888/customer-service/default` y en `/product-service/default` que `propertySources` incluya el archivo específico de cada servicio y su puerto.
2. **Eureka Server.** Verificá el [panel de Eureka](http://127.0.0.1:8761/).
3. **Product Service.** Iniciá con H2 en memoria para la primera demo. Verificá el puerto `8082` y el registro en Eureka.
4. **Customer Service.** Antes de iniciarlo, configurá dos contraseñas de demo distintas y una clave aleatoria. Usá contraseñas de hasta 72 bytes para BCrypt.

```powershell
$env:DEMO_ADMIN_PASSWORD = Read-Host 'Contraseña demo de admin' -MaskInput
$env:DEMO_USER_PASSWORD = Read-Host 'Contraseña demo de user' -MaskInput
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
./mvnw.cmd spring-boot:run
```

### Arranque de Customer Service con Windows PowerShell 5.1

Si PowerShell indica que `RandomNumberGenerator` no contiene un método llamado `GetBytes`, generá la clave con una instancia del generador. En Windows PowerShell 5.1, usá también `Read-Host -AsSecureString` para ingresar las contraseñas sin mostrarlas. Ejecutá este bloque en la misma terminal desde la que vas a iniciar el servicio.

```powershell
$adminPassword = Read-Host 'Contraseña demo de admin' -AsSecureString
$userPassword = Read-Host 'Contraseña demo de user' -AsSecureString
$env:DEMO_ADMIN_PASSWORD = [pscredential]::new('admin', $adminPassword).GetNetworkCredential().Password
$env:DEMO_USER_PASSWORD = [pscredential]::new('user', $userPassword).GetNetworkCredential().Password

$jwtBytes = New-Object byte[] 32
$jwtRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $jwtRng.GetBytes($jwtBytes)
    $env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtBytes)
} finally {
    $jwtRng.Dispose()
}

[Convert]::FromBase64String($env:JWT_SECRET_BASE64).Length # Debe mostrar 32
./mvnw.cmd spring-boot:run
```

## API de clientes

Abrí [Swagger UI](http://127.0.0.1:8081/swagger-ui/index.html) con el servicio en marcha. La [especificación OpenAPI en JSON](http://127.0.0.1:8081/v3/api-docs) también está disponible.

Para probar rutas protegidas desde Swagger, ejecutá `POST /auth/login` con el usuario y la contraseña de demo. Copiá el valor de `accessToken`, pulsá **Authorize** y pegalo sin el prefijo `Bearer`. Usá `admin` para altas y modificaciones y `user` para consultas.

| Endpoint | Rol | Respuestas principales |
| --- | --- | --- |
| `POST /auth/login` | Público local | `200` con token, `400` o `401` |
| `POST /customers` | `ADMIN` | `201`, `400` |
| `GET /customers` | `ADMIN`, `USER` | `200`, lista ordenada por ID |
| `GET /customers/{id}` | `ADMIN`, `USER` | `200`, `400`, `404` |
| `PUT /customers/{id}` | `ADMIN` | `200`, `400`, `404` |
| `GET /customers/{id}/products` | `ADMIN`, `USER` | `200`, `400`, `404`, `503` |

Las rutas protegidas devuelven `401` si el bearer está ausente o es inválido, y `403` si el rol no puede realizar la operación. El login devuelve `accessToken`, `tokenType` (`Bearer`) y `expiresIn` (`1800` segundos).

```powershell
$base = 'http://127.0.0.1:8081'
$login = @{ username = 'admin'; password = (Read-Host 'Contraseña demo de admin' -MaskInput) } | ConvertTo-Json
$session = Invoke-RestMethod "$base/auth/login" -Method Post -ContentType application/json -Body $login
$headers = @{ Authorization = "Bearer $($session.accessToken)" }
$customer = Invoke-RestMethod "$base/customers" -Method Post -Headers $headers -ContentType application/json -Body @'
{"name":"Ana","document":"DEMO-001","email":"ana@example.test","balance":0.10}
'@
$body = @{ name = 'Caja de ahorro'; customerId = $customer.id } | ConvertTo-Json
Invoke-RestMethod 'http://127.0.0.1:8082/products' -Method Post -ContentType application/json -Body $body
Invoke-RestMethod "$base/customers/$($customer.id)/products" -Headers $headers
```

El alta de cliente devuelve un objeto como `{"id":1,"name":"Ana","document":"DEMO-001","email":"ana@example.test","balance":0.10}`. La consulta por Feign devuelve una lista como `[{"id":1,"name":"Caja de ahorro","customerId":1}]`, o `[]` si el cliente no tiene productos.

## Demo y pruebas

### Colección de Postman

Importá la [colección del TP final](postman/tp-final-java.postman_collection.json) desde **Import** en Postman Desktop. Incluye las solicitudes de Config Server, Eureka, clientes y productos.

Para ejecutar el flujo completo con **Collection Runner**, seleccioná un entorno con los valores locales `demo_admin_password` y `demo_user_password` que elegiste al iniciar clientes. La colección encadena los JWT y los IDs durante la corrida.

### Verificación desde PowerShell

Con los cuatro procesos activos, ejecutá `./scripts/verify-demo.ps1` desde este repositorio con PowerShell 7. Cargá `DEMO_ADMIN_PASSWORD` y `DEMO_USER_PASSWORD` en esa terminal. El script comprueba los YAML, el registro en Eureka, los permisos y el recorrido REST directo y por Feign.

### Caída y recuperación de productos

Para esta prueba, prepará el JAR desde `product-service` con `./mvnw.cmd '-DskipTests' package`. Iniciá Config Server, Eureka y Customer Service con H2. Dejá libre el puerto `8082`. Desde la carpeta `customer-service`, con las dos contraseñas de demo cargadas, ejecutá:

```powershell
./scripts/verify-demo.ps1 -ProductJar ../product-service/target/product-service-0.0.1-SNAPSHOT.jar
```

El script inicia su propia instancia de productos con H2 en memoria, comprueba el flujo normal, la detiene y verifica que la consulta por Feign devuelva `503`. Después la reinicia y verifica `200` con `[]`, porque se recrea la base de productos. Al terminar, cierra la instancia que inició.

### Reiniciar la demo con H2

Para empezar de cero, detené **Customer Service y Product Service** y volvé a iniciar ambos. Cada aplicación tiene su propia base en memoria. Si reiniciás solo clientes, H2 puede reutilizar un ID mientras productos conserva asociaciones de la ejecución anterior. Usá el perfil MySQL en los dos servicios si necesitás conservar los datos entre reinicios independientes.

`./mvnw.cmd clean verify` ejecuta los tests de repositorio en H2, de servicio con Mockito, de validación HTTP y de autenticación con tokens reales. Los tests funcionan con la infraestructura apagada.

## MySQL

Creá dos bases locales, `tp_customers` y `tp_products`, con cuentas distintas que tengan acceso a su esquema. Para clientes, configurá `CUSTOMER_DB_URL` (por ejemplo, `jdbc:mysql://127.0.0.1:3306/tp_customers`), `CUSTOMER_DB_USERNAME` y `CUSTOMER_DB_PASSWORD`. Para productos, usá `PRODUCT_DB_URL`, `PRODUCT_DB_USERNAME` y `PRODUCT_DB_PASSWORD`.

Iniciá ambos servicios con `./mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql'`. Creá un cliente y un producto, reiniciá ambas aplicaciones con el mismo perfil y consultá los IDs guardados. La demo usa la generación de tablas de Hibernate en esas bases locales.
