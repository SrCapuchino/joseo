# Hoja de ruta de Joseo

Joseo parte de SimpMusic. Aquí va solo lo que queremos añadir o cambiar nosotros. Los valores exactos de diseño están en `docs/diseno.md`.

## Ya viene de SimpMusic
Offline, ecualizador, letras sincronizadas, cuenta de YouTube Music, Android Auto, widgets, estadísticas, crossfade, radio a medida, copia de seguridad e importación desde Spotify y Apple Music con su conversor web.

## Interfaz
- ✅ Cristal activado de serie, 18 paletas y fondo aurora fijo.
- ✅ Reproductor propio en una sola pantalla.
- ✅ Inicio propio y personalizable, carátulas de disco, nombre y logo de Joseo.
- ✅ Inicio al estilo de Deezer: Flow, ambientes, estilos, mixes de canciones y mixes del día.
- Cambiar de golpe las versiones de karaoke y tributo de favoritos por las originales, enseñando antes la lista.
- Página de cada mix del día, para ver sus canciones y guardarlo como playlist.
- ✅ Buscar y Biblioteca propios, y repaso ligero de álbum, playlist y artista.
- ✅ Cristal con borde de luz y reflejo en toda la interfaz.
- Aurora animada (medir antes el rendimiento con el cristal) y nivel de animaciones.
- ✅ Primera canción más rápida: el descifrado se prepara al abrir la app.
- ✅ Canciones que tardaban 10-15 s o no cargaban: la app elegía mal entre los enlaces que da YouTube. Falta confirmarlo en los móviles y en el PC con la sesión iniciada.
- ✅ Deslizar una canción: a la derecha suena después, a la izquierda me gusta.
- Gota líquida en la barra inferior, estilos de barra de progreso y diseño Vinilo del reproductor.
- Temas exportables con código `MSQ1.` o QR, y tema al azar.

## Playlists
- Inteligentes, con reglas («más escuchadas este mes», «me gusta de 2024»…). SimpMusic trae listas automáticas fijas, sin reglas propias.
- Carpetas, color, emoji y portada en collage.
- ✅ Importar de Spotify, Deezer, Apple Music, CSV y texto. Reimportar completa la lista. Falta sustituir una dudosa desde la propia lista (reglas en `docs/diseno.md`).

- ✅ Enviar una playlist a otro Joseo con un archivo `.joseo`. Falta llevar la portada elegida de la galería.

## Copias
- ✅ Automática en *Descargas/Joseo* y, sin la sesión, en la cuenta de Google. Falta incluir el historial, del que sale Inicio.

## Salas
- ✅ Escuchar a la vez con un código: cola entre todos, relleno con los gustos de cada uno, ambientes y estilos.
- ✅ Sin tirones para los invitados, y playlists entrelazadas por turnos.
- Votar canciones, y elegir qué aparatos suenan (el PC de altavoz y los móviles solo para pedir).
- Servidor propio, si el de Metrolist falla o se queda corto.

## Sincronización
- ✅ Portadas de las playlists, y cambios en segundos en vez de minutos.
- ✅ Fuera de casa y con un aparato apagado, con un buzón cifrado en Firebase.
- ✅ Pasar la música del móvil al PC y al revés, y manejar uno desde el otro.
- ✅ Emparejar sin estar en la misma red.
- Pasarla también entre dos móviles, y sincronizar el iPhone fuera de casa (hoy la biblioteca solo en la red de casa).
- Al abrir el PC, comprobar si la cola guardada sigue en su segundo o empieza de cero (el reproductor de SimpMusic pide el salto antes de que la canción se abra).

## Modo DJ
- Bloques de favoritas, descubrimientos y «hace tiempo que no la escuchas», sobre la radio y el crossfade que ya existen.
- Locuciones entre bloques con la voz del sistema.

## Escritorio
- Plan por fases en [docs/escritorio.md](docs/escritorio.md): que arranque, salas entre móvil y PC, interfaz de escritorio, e instalador con actualización.

## Lo siguiente: repaso a TODA la interfaz

Pedido el 2026-12-29: que sea útil, correcta y preciosa, y que el cristal deje de verse cutre.

1. **Fotos de todas las pantallas** (móvil, PC, claro y oscuro) y una lista de lo que falla en cada una, antes de tocar nada.
2. **Reglas comunes**: tamaños de texto, espacios, esquinas, colores y animaciones iguales en toda la app. Hoy conviven las nuestras y las de SimpMusic.
3. **Cristal de verdad**: solo en lo que flota (barras, mini reproductor, botones, menús), con desenfoque, curvatura en el borde, brillo y sombra; lo que se desliza, en color liso. Ahora las tarjetas solo llevan un velo con un brillo pintado (`JoseoGlass.kt`), y por eso canta.
4. Pantalla a pantalla: Inicio, reproductor, Buscar, Biblioteca, playlist, álbum, artista, salas y Ajustes. En cada una: qué se viene a hacer y en cuántos toques.
5. Letra legible sobre cualquier portada, botones fáciles de acertar y TalkBack.
6. Medir la fluidez antes y después: más bonito no puede ser más lento.

Skills para hacerlo: `frontend-design` (criterio visual), `mobile-android-design`, `compose-ui`, `compose-performance-audit` y `android-accessibility`, ya instaladas. Las que salen al buscar «liquid glass» o «ui polish» en skills.sh tienen muy pocos usuarios y no aportan más. Para el cristal, la referencia es la guía de Apple (Human Interface Guidelines, Liquid Glass).

## En estudio (2026-12-29)

### Rust y fluidez
- Reescribirla entera, no: SimpMusic ha necesitado unas 145.000 líneas de Rust solo para la interfaz del PC, y su lógica sigue en Kotlin. En el móvil la lentitud viene sobre todo de la red y del dibujado, y Rust no lo arregla.
- Primero, medir y arreglar lo nuestro: cristal, desenfoques, listas largas y memoria en el PC (1,1 GB el 2026-12-29).
- Si el PC sigue pesado: probar en una rama su app en Rust (GPUI + servidor Kotlin) y llevar allí nuestra interfaz pantalla a pantalla. La de ahora se queda hasta que la nueva lo haga todo.

### Funciones, por orden
1. Karaoke de favoritos por las originales, enseñando antes la lista.
2. Playlists inteligentes con reglas.
3. Página de cada mix del día, para guardarlo.
4. Salas: votar canciones y elegir qué aparato suena.
5. Emparejar móvil y PC sin estar en la misma red.
6. Modo DJ.

### Apple
- iPhone: la base ya existe (`iosApp/`). Se compila gratis en los Mac de GitHub, porque el repo es público, y sale un `.ipa` sin firmar. Hay que activar GitHub Actions solo para eso.
- Instalarla: con AltStore, SideStore o similar. Con un Apple ID gratis hay que renovarla cada 7 días; con la cuenta de desarrollador (99 $ al año), una vez al año.
- App Store: descartada, no aceptarían una app que saca la música de YouTube así.
- Hecho (2026-12-29): compila entera, con nombre e icono de Joseo. `scripts/build-iphone.sh` lanza la compilación en GitHub y baja el `.ipa`.
- Falta: encender GitHub Actions (solo ese flujo), el aviso de actualización y probarla en un iPhone de verdad.
- Mac: la versión de escritorio valdría casi entera. Falta empaquetarla y probarla.
