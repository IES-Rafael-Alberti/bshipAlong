# bshipAlong

API REST de Battleship desarrollada en clase con Java 25 y Spring Boot.
Este corte usa un tablero por partida y sirve para practicar login con JWT
y autorización por roles. Todavía no incluye multijugador.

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

Para probar `ADMIN` en local, activa `SPRING_PROFILES_ACTIVE=dev` y define
`APP_DEV_ADMIN_USERNAME` y `APP_DEV_ADMIN_PASSWORD` antes del arranque.
No hay credenciales por defecto y no se eleva una cuenta ya existente.

```sh
./mvnw test
```

La suite habitual usa H2. Si pruebas la API desde un cliente web local,
el origen CORS permitido es `http://localhost:5173`; puedes cambiarlo con
`APP_CORS_ALLOWEDORIGIN`.
