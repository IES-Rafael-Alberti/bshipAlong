# bshipAlong

API REST de Battleship desarrollada en clase con Java 25 y Spring Boot.
Este corte usa un tablero por jugador: el creador recibe el suyo al crear la
partida y el rival entra con `POST /api/games/{id}/join`. Sirve para practicar
login con JWT, autorización por roles y privacidad por propietario.

## Arrancar en local

Necesitas un **JDK 25** y `openssl` para generar la clave local. El proyecto
incluye el *wrapper* de Maven: no necesitas instalar Maven aparte.

```sh
export APP_SECURITY_JWT_SECRET="$(openssl rand -base64 32)"
./mvnw spring-boot:run
```

La API escucha en `http://localhost:8080`. Por defecto usa H2 en memoria:
no necesitas Docker y los datos se pierden al detener la aplicación.
No subas la clave al repositorio ni reutilices esta configuración en producción.

## Probar la API

1. `GET /api/games` permite consultar el listado sin token.
2. `POST /auth/register` recibe `username` y `password` y crea una cuenta
   `PLAYER`. La contraseña debe tener al menos 12 caracteres, incluir
   mayúscula, minúscula, dígito y símbolo o signo de puntuación, y no
   superar 72 bytes en UTF-8.
3. Envía los mismos campos a `POST /auth/login`. Usa el token de la respuesta
   en la cabecera `Authorization: Bearer <token>` al llamar a `GET /auth/me`.
4. `DELETE /api/games/{id}` requiere `ADMIN`: devuelve `401` sin token,
   `403` con un token de `PLAYER` y `204` si un `ADMIN` cancela una partida
   que se puede cancelar.
5. Los dos participantes colocan sus barcos y confirman con
   `POST /api/games/{id}/ready`. Cada flota debe tener al menos un barco válido.
   Al confirmar queda congelada; cuando ambos confirman, empieza el creador.
   Un ataque válido pasa el turno al rival, salvo si hunde su último barco.
   La respuesta informa de `ownBoardId`, `creatorBoardId`, `turnBoardId` y
   `winnerBoardId`; los ataques incluyen `targetBoardId`.

### Privacidad de la flota

`GET /api/games` y `GET /api/games/{id}` son públicos, pero una partida con
jugadores no revela la flota a quien no participa:

- sin token, o con una cuenta que no se ha unido: `ships` y `attacks` vacíos;
- participante: únicamente su flota completa y los resultados de los ataques;
- en `WON` tampoco se incluyen objetos de barcos rivales.
- `PUT/PATCH` de barcos solo los puede realizar el dueño; otros usuarios reciben
  `403`. No se puede entrar en partidas heredadas con tableros sin dueño (`409`).

Las partidas heredadas sin dueño (anteriores a V10) conservan la respuesta
completa anónima; no se crean nuevas por HTTP ni se admite unirse a ellas.
Las partidas con dueño anteriores a V11 no tienen creador ni turno fiables:
pueden consultarse con su privacidad, pero no continuarse ni recibir nuevos
participantes. No se asigna un creador retrospectivamente.

Consulta la [guía de tableros y privacidad](docs/guia-tableros-y-privacidad.md)
para recorrer el modelo, las operaciones y las comprobaciones.

Para probar `ADMIN` en local, activa `SPRING_PROFILES_ACTIVE=dev` y define
`APP_DEV_ADMIN_USERNAME` y `APP_DEV_ADMIN_PASSWORD` antes del arranque.
No hay credenciales por defecto y no se eleva una cuenta ya existente.

```sh
./mvnw test
```

La suite habitual usa H2. Si pruebas la API desde un cliente web local,
el origen CORS permitido es `http://localhost:5173`; puedes cambiarlo con
`APP_CORS_ALLOWEDORIGIN`.

## Avatar de la cuenta

El alta sigue siendo JSON. Después de iniciar sesión, `GET /api/users/me/avatar`
devuelve el avatar propio o uno genérico en PNG; `PUT /api/users/me/avatar`
recibe `multipart/form-data` con la parte `avatar`. Ambos requieren Bearer.
Se admiten imágenes PNG o JPEG reales de hasta 1.000.000 bytes y 4.000.000
píxeles. La petición multipart está limitada a 1100 KB. Se comprueba el
contenido, no el nombre ni el tipo declarado; se reencodea a PNG sin metadatos.
Una parte vacía o una imagen reconocida pero dañada produce 400; datos no
reconocibles o un formato no admitido producen 415. Superar un límite produce
413 con código `PAYLOAD_TOO_LARGE`. El archivo previo se conserva ante rechazos.

Con H2 en memoria, cada arranque usa un directorio temporal privado nuevo,
independientemente de `app.storage.avatars-path`, y lo elimina al apagarse
normalmente. Un cierre forzado puede dejar archivos temporales. Con una base
persistente, incluidos PostgreSQL y H2 en disco, los PNG se guardan bajo
`app.storage.avatars-path`. V12 añade a la cuenta una clave relativa aleatoria
distinta por subida; no se utiliza el nombre del cliente ni el ID de la cuenta.
El fichero se escribe antes de guardar la clave y la imagen anterior no se borra:
un fallo o reemplazo puede dejar ficheros huérfanos. Su limpieza se aplaza y no
debe borrar ficheros referenciados por cuentas activas. Los antiguos ficheros
por ID no se migran automáticamente: se muestra el avatar genérico hasta una
nueva subida. Mantén juntos los respaldos de la base y del directorio, que debe
estar fuera de rutas públicas; `data/` está ignorado por Git. Si se configura
otra ruta dentro del repositorio, debe ignorarse también.

[Evolución del diseño](docs/evolucion-diseno.md): por qué la subida de avatar
y la baja actualizan campos distintos. Antes de exponer la API fuera del
entorno de aula, configura una cuota de almacenamiento o un mecanismo seguro
de limpieza de ficheros sin referencia.
