# Customer Service · TP final de Java

API de clientes con autenticación JWT y consulta de productos por Feign.

| Repositorio | Rol | Puerto |
| --- | --- | --- |
| [tp-config-repo](../tp-config-repo/README.md) | Configuración Git | — |
| [config-server](../config-server/README.md) | Entrega los YAML centralizados | 8888 |
| [eureka-server](../eureka-server/README.md) | Registro de servicios | 8761 |
| [product-service](../product-service/README.md) | Alta y consulta de productos | 8082 |
| Customer Service | Clientes, login y consulta de productos | 8081 |

```mermaid
flowchart LR
  Git[Configuración Git] --> Config[Config Server]
  Config --> Customer[Customer Service]
  Config --> Product[Product Service]
  Customer --> Eureka[Eureka]
  Product --> Eureka
  Customer -->|Feign: product-service| Product
```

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

## API de clientes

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

Con la configuración y los cuatro procesos activos, ejecutá `./scripts/verify-demo.ps1` desde este repositorio. Cargá previamente `DEMO_ADMIN_PASSWORD` y `DEMO_USER_PASSWORD` en esa terminal. El script comprueba los YAML, el registro, permisos y el recorrido REST directo y por Feign. Para comprobar la caída, conservá un ID registrado, detené productos y repetí el GET por Feign. Debe devolver `503`. Después de reiniciar productos, esperá a Eureka y repetí el GET. En H2, la lista vuelve a estar vacía porque la base se recrea.

`./mvnw.cmd clean verify` ejecuta los tests de repositorio en H2, de servicio con Mockito, de validación HTTP y de autenticación con tokens reales. Los tests funcionan con la infraestructura apagada.

## MySQL

Creá dos bases locales, `tp_customers` y `tp_products`, con cuentas distintas que tengan acceso a su esquema. Para clientes, configurá `CUSTOMER_DB_URL` (por ejemplo, `jdbc:mysql://127.0.0.1:3306/tp_customers`), `CUSTOMER_DB_USERNAME` y `CUSTOMER_DB_PASSWORD`. Para productos, usá `PRODUCT_DB_URL`, `PRODUCT_DB_USERNAME` y `PRODUCT_DB_PASSWORD`.

Iniciá ambos servicios con `./mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql'`. Creá un cliente y un producto, reiniciá ambas aplicaciones con el mismo perfil y consultá los IDs guardados. La demo usa la generación de tablas de Hibernate en esas bases locales.

Para la entrega, compartí este README y los enlaces a los otros cuatro repositorios.
