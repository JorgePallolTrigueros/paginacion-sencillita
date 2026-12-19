# Índice · Directorio de estudios creativos

Explora 40 estudios ficticios de identidad, editorial, ilustración, diseño digital y espacios. La aplicación sirve las páginas con Spring Boot 4.2.1 y Thymeleaf. La búsqueda y la paginación funcionan incluso con JavaScript desactivado cuando se usa el servidor.

## Arranque local

Necesitas un JDK 21 con `JAVA_HOME` configurado. El wrapper descarga Maven 3.9.16 y comprueba su SHA-256. La primera compilación requiere conexión a Maven Central.

En PowerShell, desde la raíz del proyecto, ejecuta

```powershell
.\mvnw.cmd clean verify
java -jar target/indice-1.0.0.jar
```

En macOS o Linux, sustituye la primera línea por `sh ./mvnw clean verify`. Abre [el directorio local](http://127.0.0.1:8083/) y detén el proceso con `Ctrl+C`.

La demo arranca sin credenciales. Carga [estudios.json](src/main/resources/data/estudios.json) en una base H2 independiente en memoria que se descarta al cerrar la aplicación. Mantén ese archivo libre de datos privados, porque también alimenta la versión pública.

## Consultas

El directorio responde a `GET /` y conserva los filtros en los enlaces de navegación. Prueba [la segunda página](http://127.0.0.1:8083/?page=2) o [una búsqueda de señalética en Identidad](http://127.0.0.1:8083/?page=1&q=senaletica&disciplina=Identidad).

| Parámetro | Comportamiento |
| --- | --- |
| `page` | Muestra ocho fichas por página, en orden de identificador. Los valores inválidos vuelven a la primera página y los enteros válidos que exceden el total se ajustan a la última. Se ofrecen hasta cinco enlaces numéricos. |
| `q` | Busca un fragmento del nombre o la descripción sin distinguir mayúsculas ni tildes. Admite hasta 100 caracteres y trata `%` y `_` como texto literal. |
| `disciplina` | En la demo admite `Identidad`, `Editorial`, `Ilustración`, `Digital` o `Espacios`. Un valor desconocido deja el filtro desactivado. |

## Copia estática

Con Node.js 22 o superior, ejecuta `node tools/exportar.cjs` y abre `dist/index.html`. La exportación utiliza la plantilla, los recursos locales y las 40 fichas de muestra. Funciona sin servidor, con JavaScript para buscar y cambiar de página. Puedes publicar el contenido de `dist/` sin incluir el resto del repositorio.

## Directorio privado con MySQL

El perfil `mysql` requiere una tabla o vista `customer` con las columnas `id` (entero único), `name` y `description` (texto). Utiliza una cuenta de base de datos con permiso `SELECT` limitado a esas columnas. El programa mantiene las conexiones y consultas en modo de lectura, omite la inicialización de esquemas y oculta el filtro de disciplina.

Configura estas variables en el entorno del proceso o mediante un gestor de secretos. Spring Boot no lee archivos `.env` automáticamente.

| Variable | Uso |
| --- | --- |
| `DB_URL` | URL JDBC sin credenciales. Para una conexión remota con TLS y certificado de confianza, usa un formato como `jdbc:mysql://servidor:3306/directorio?sslMode=VERIFY_IDENTITY`. |
| `DB_USER`, `DB_PASSWORD` | Cuenta de lectura de MySQL y su contraseña. |
| `INDICE_USER`, `INDICE_PASSWORD` | Usuario de la aplicación y contraseña independiente de 16 caracteres como mínimo. |

Activa el perfil solo para el proceso privado.

```sh
java -jar target/indice-1.0.0.jar --spring.profiles.active=mysql
```

Spring Security solicita acceso antes de mostrar registros. La sesión caduca tras 15 minutos de inactividad. Usa **Cerrar sesión** para finalizarla antes. El cierre requiere un formulario POST con protección CSRF.

El servidor escucha en `127.0.0.1:8083`. Si lo publicas en una red, configura HTTPS, cookies seguras y límites de intentos de acceso. Evita introducir información sensible en la búsqueda porque la URL puede persistir en el historial y en registros de acceso. Mantén los volcados y las credenciales fuera del repositorio.

## Pruebas

Ejecuta `.\mvnw.cmd test` en Windows o `sh ./mvnw test` en macOS y Linux. Las pruebas cubren paginación, búsqueda, filtros, escape de HTML, recursos locales, inicio y cierre de sesión, permisos y CSRF. El perfil privado se prueba con registros sintéticos en una segunda H2 aislada. Para validar el controlador de MySQL y su intercalación de texto hace falta una instancia MySQL de prueba.
