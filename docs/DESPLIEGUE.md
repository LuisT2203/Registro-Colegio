# Despliegue de Registro Colegio (Contabo + Easypanel + Cloudflare)

Guía del despliegue de la demo del registro de personal e ingresos del colegio.
Comparte el VPS con la tienda, el depósito y n8n.

- VPS Contabo, 4 vCPU, 8 GB, IP `62.169.31.12`.
- Proyecto de Easypanel: `demos`.
- Dominios: `registro.terandigital.com` (front) y `api-registro.terandigital.com` (API).

## 1. Orden

```
MySQL  →  API  →  seed  →  Front  →  Cloudflare  →  verificación
```

El seed necesita las tablas, así que se importa **después** del primer arranque de la API.

## 2. Base de datos

En el proyecto `demos`: **Create Service → MySQL**, nombre `demo-mysql`.

| Campo | Valor |
|---|---|
| Base | `registro_demo` |
| Usuario | `registro` |
| Clave | generada, 20+ caracteres |
| Memoria | 1 GB |
| Respaldos | diarios |

Este MySQL se reutiliza después para las demos de la tienda y el depósito, cada
una con su propio esquema. Nunca se apunta a las bases reales.

## 3. API

**Create Service → App**, nombre `registro-api`.

| Campo | Valor |
|---|---|
| Source | GitHub → `Registro-Colegio`, rama `main` |
| Build | Dockerfile de la raíz |
| Puerto | **8080** |
| Dominio | `api-registro.terandigital.com`, puerto 8080 |
| Memoria | 1 GB |

Variables:

```
DB_URL=jdbc:mysql://demo-mysql:3306/registro_demo?serverTimezone=UTC
DB_USER=registro
DB_PASSWORD=<la del servicio>
JWT_SECRET=<openssl rand -base64 48>
CORS_ALLOWED_ORIGINS=https://registro.terandigital.com
TZ=America/Lima
```

El `ENTRYPOINT` del Dockerfile ya activa el perfil `prod`. En el log tiene que
aparecer `Started RegistroColegioApplication`.

## 4. Datos de demostración

El primer arranque crea las tablas con `ddl-auto=update`. Después se importa el
seed sintético (nunca el dump de la base local):

```bash
mysql -h demo-mysql -u registro -p registro_demo < seed_data.sql
```

Quedan ~506 alumnas, ~60 trabajadores, ~280 padres, ~11.700 ingresos y los
usuarios de prueba:

| Usuario | Clave | Rol |
|---|---|---|
| `admin` | `admin123` | ADMIN |
| `jperez` | `trabajador123` | USER |
| `mgarcia` | `trabajador123` | USER |
| `rlopez` | `trabajador123` | USER |

## 5. Front

**Create Service → App**, nombre `registro-web`.

| Campo | Valor |
|---|---|
| Source | GitHub → `Registro-Colegio-Angular-Azure`, rama `main` |
| Build | Dockerfile de la raíz |
| Build argument | `API_URL=https://api-registro.terandigital.com` |
| Puerto | **80** |
| Dominio | `registro.terandigital.com`, puerto 80 |
| Memoria | 128 MB |

El build es **estático**: se quitó el SSR porque no aporta a una demo y suma un
contenedor Node. El `API_URL` se compila dentro del bundle con `sed`; si falta,
la app queda llamando a `__API_URL__`.

## 6. Cloudflare

| Nombre | Tipo | Contenido | Proxy |
|---|---|---|---|
| `registro` | A | `62.169.31.12` | Naranja |
| `api-registro` | A | `62.169.31.12` | Naranja |

SSL Full (Strict), Always Use HTTPS, TLS 1.2. Los subdominios van en primer
nivel para que los cubra el certificado universal.

## 7. Verificación

| Prueba | Esperado |
|---|---|
| Login `admin` / `admin123` | Entra y muestra el panel |
| Login `jperez` / `trabajador123` | Entra con rol USER |
| Alta de una persona | Se guarda y aparece en el listado |
| Registro de un ingreso | Aparece en el dashboard y en el historial |
| Reporte PDF | Se descarga (JasperReports) |
| Exportación Excel | Se descarga |
| `https://api-registro.terandigital.com/login` sin token | 401 o página de login |
| `acceso.php` | 404 |

## 8. Problemas conocidos

| Síntoma | Causa | Solución |
|---|---|---|
| 502 de Cloudflare | El dominio apunta a otro puerto | Poner 8080 en la API |
| Error de CORS | Falta el origen en la variable | `CORS_ALLOWED_ORIGINS=https://registro...` |
| `InvalidKeyException` al firmar | `JWT_SECRET` no es Base64 de 32+ bytes | Generar con `openssl rand -base64 48` |
| Tablas vacías | Se importó el seed antes de crear el esquema | Arrancar la API primero y volver a importar |
| PDF sin acentos | Faltan fuentes en la imagen | La imagen instala `libfreetype6` y `fontconfig` |

## 9. Notas

- `ddl-auto=update` es aceptable para una demo. Para un sistema real habría que
  pasar a Flyway.
- La base local `registroC` **no se publica**: tiene datos que parecen reales.
  El seed genera nombres y documentos sintéticos.
- El front ya no usa SSR: `server.ts` y `main.server.ts` quedaron sin uso.
