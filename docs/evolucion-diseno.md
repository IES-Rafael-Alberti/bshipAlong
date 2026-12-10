# Evolución del diseño de bshipAlong

Este documento recoge decisiones que cambiaron durante el desarrollo: qué
suposición falló, qué riesgo introducía y qué aprendimos al corregirla.

## 2026-12-11 · El avatar y la baja de cuenta no deben guardarse juntos

**Contexto.** El avatar se guarda como un fichero en disco. La migración V12
añade `avatar_path` a la cuenta: contiene una ruta relativa generada por el
servidor, no la imagen ni una ruta absoluta. Una cuenta sin avatar recibe la
imagen genérica.

**Error de diseño.** Para cambiar esa referencia, el primer diseño leía y
volvía a guardar la cuenta entera. La baja lógica hacía lo mismo para cambiar
`active`. Cada operación partía de una copia de la cuenta que podía quedar
desactualizada mientras la otra escribía. Si coincidían, un guardado podía
deshacer la baja de la cuenta o perder la nueva referencia al avatar. El
problema no era dónde se guardaba la imagen, sino que ambas operaciones
escribían más datos de los que necesitaban.

**Decisión.** La subida actualiza solo `avatar_path` y lo hace únicamente si
la cuenta sigue activa en el momento de escribir. Si no se actualiza ninguna
fila, no se comunica la subida como exitosa. La baja lógica cambia solo
`active` y conserva la referencia al avatar. Se escribe primero el fichero
nuevo para no registrar una ruta a una imagen que aún no existe. Si la BD
rechaza el cambio o se sustituye una imagen, pueden quedar ficheros sin
referencia; su limpieza es un problema distinto.

**Lección.** Una operación que cambia un dato no debería volver a escribir
otros datos a partir de una copia antigua de la cuenta. Las condiciones que
puedan cambiar mientras se atiende la petición, como que la cuenta siga
activa, deben comprobarse en la propia escritura.

**Verificación.** Detectado por revisión antes de publicar. La regresión
comprueba que la baja conserva la referencia y que una cuenta inactiva no
admite una nueva. Comprueba las escrituras en secuencia, no dos transacciones
simultáneas. En PostgreSQL 16 aislado, tras un reinicio de la aplicación se
conservaron la ruta y los bytes; una base nueva con el mismo directorio
devolvió el avatar genérico.
