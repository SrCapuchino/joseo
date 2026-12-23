# Joseo

Reproductor de música para Android y Windows. Es un fork personal de [SimpMusic](https://github.com/maxrave-dev/SimpMusic), de maxrave-dev, con interfaz propia.

## Instalar en el móvil

1. Descarga el `.apk` de la [última versión](https://github.com/SrCapuchino/joseo/releases/latest) desde el móvil. Hace falta Android 8 o superior y un procesador de 64 bits.
2. Ábrelo y permite instalar aplicaciones de ese origen cuando Android lo pida.
3. En Joseo, inicia sesión en *Ajustes* con tu cuenta de Google. Sin sesión, YouTube rechaza algunas canciones.

A partir de ahí se actualiza sola: al abrirla mira si hay versión nueva, y basta con pulsar *Actualizar*. También puedes mirarlo en *Ajustes → Buscar actualizaciones*.

## Instalar en Windows

1. Descarga el `.msi` de la [última versión](https://github.com/SrCapuchino/joseo/releases/latest) y ábrelo. No pide permisos de administrador.
2. Windows avisará de un editor desconocido, porque el instalador no lleva una firma de pago: *Más información → Ejecutar de todas formas*.
3. En Joseo, pulsa *Mi móvil* y escanea el código desde el móvil (*Ajustes → Sincronización de biblioteca*). Los dos tienen que estar en la misma red, y en Windows esa red tiene que ser *privada*.
4. Para traer tu sesión de Google, en el móvil: *Ajustes → Enviar inicio de sesión al escritorio*.

## Qué cambia respecto a SimpMusic

- Inicio, Buscar, Biblioteca y reproductor propios, con cristal y fondo aurora.
- Carátulas de disco en lugar de miniaturas de vídeo.
- Traer los me gusta de YouTube Music, directos a favoritos.
- Importar playlists de Spotify, Deezer, Apple Music, CSV o texto.
- Salas para escuchar a la vez con un código, con cola entre todos. Usan el servidor público de Metrolist.
- Enviar playlists de un Joseo a otro con un archivo.
- Me gusta, artistas seguidos y playlists no van a YouTube: se quedan en el móvil y en la copia de seguridad de Android, si la tienes activada.

El detalle está en [CHANGELOG.md](../CHANGELOG.md).

## Compilar

```bash
git clone --recurse-submodules https://github.com/SrCapuchino/joseo.git
cd joseo
bash scripts/build-apk.sh
bash scripts/build-pc.sh   # instalador de Windows
```

El submódulo `core` es la rama `core` de este mismo repositorio, y parte de [maxrave-dev/core](https://github.com/maxrave-dev/core).

## Licencia y créditos

Based on SimpMusic by maxrave-dev. Licencia GPLv3 con los términos adicionales de [LICENSE](../LICENSE). Joseo no está afiliado a SimpMusic, YouTube ni Google.
