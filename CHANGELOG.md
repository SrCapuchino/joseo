# Registro de cambios

Formato: [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/). Fechas en AAAA-MM-DD.

## [Sin publicar]

La app pasa a llamarse **Joseo**. Antes se llamaba Musiquita, y parte de [SimpMusic](https://github.com/maxrave-dev/SimpMusic) 2.9.0 (GPLv3).

### Añadido
- **Repaso a toda la interfaz**, en el móvil y en el PC:
  - **Cristal nuevo**: solo en lo que flota (barras, mini reproductor, botones y menús), más esmerilado y con los colores de la página. Antes se teñía de rosa o azul eléctrico y el texto de detrás se mezclaba con el de delante. Lo que se desliza va en color liso.
  - **Portadas propias** para las playlists sin foto, los mixes y los géneros: un color vivo con el nombre. La misma playlist lleva siempre el mismo color.
  - **Letra** con grosores de verdad (la negrita era simulada) y los mismos tamaños en todas las pantallas.
  - **Favoritos, Descargas y Más escuchadas** tienen *Reproducir* y *Aleatorio* arriba, y el fondo de color del resto de la app.
  - **PC**: la barra lateral enseña las portadas y nombres de siempre, los géneros y Ajustes ya no se estiran de lado a lado, y los accesos de Inicio caben en una fila.
  - **Textos**: unos 200 que salían en inglés, ahora en español. «1 canciones» y «NA:NA» fuera, y se dice *playlist* en todas partes.
- **Escuchar en el aparato que quieras**: lo que suena en el móvil sigue en el PC, o al revés, por el segundo exacto y con su cola. En *Salida* salen tus aparatos con «Escuchar aquí» y «Poner ahí», y anterior, pausa y siguiente para manejarlos a distancia. Funciona fuera de casa.
- **Seguir donde lo dejaste**: Inicio enseña lo que suena, o lo último que sonó, en tu otro aparato. Se puede traer aunque el móvil ya esté cerrado.
- **Emparejar sin estar en la misma red**: el mismo código QR funciona por internet si el móvil no llega al PC.
- **Canciones que no sonaban nunca**: si YouTube no ofrece una canción aquí, Joseo busca la misma grabación en otra subida (mismo título, misma duración, nada de versiones) y pone esa, sin cambiar el nombre ni la portada. Pasaba con *Alice's Theme*, de Danny Elfman.
- **Menos espera y menos fallos al poner una canción**: YouTube rechaza al azar uno de cada cuatro enlaces de la vía que mejor funciona. Ahora se vuelve a pedir en el momento, y esa vía va la primera cuando es la única que va.
- **Móvil: canciones que se quedaban rotas en la caché**. Si una quedaba a medio guardar y luego YouTube la daba en otro archivo, se juntaban trozos de los dos y no volvía a sonar. Ahora la copia rota se tira y se empieza de nuevo.
- **Pantalla más ligera, sobre todo en el móvil**: con música puesta, el reproductor se rehacía entero 20 veces por segundo y ahora 4. El mini reproductor y las barritas de «sonando» se dibujan mucho menos, y los títulos largos dan tres vueltas y paran en vez de moverse siempre.
- **El botón de siguiente dejaba de funcionar** tras un par de canciones. Al poner un mix de Inicio, la cola se quedaba con solo dos canciones mientras se cambiaba el resto; ahora entran las nuevas antes de quitar las viejas. Y si fallaba una sola petición de la radio, la cola se daba por terminada; ahora se vuelve a pedir hasta tres veces, y una radio o un mix nunca se acaba. En las listas de la biblioteca, al llegar al final ya no se queda parada: sigue con canciones parecidas (*Cola infinita*, que ahora viene encendida; quien la haya apagado la conserva apagada). También con el aleatorio puesto y al tocar la última canción.
- De SimpMusic: vuelven a sonar en el PC las canciones que solo vienen en HLS, y los vídeos sin sonido de 256 kbps ya no se quedan cargando.
- **iPhone**: la app vuelve a compilar, con nombre e icono de Joseo y los mismos arreglos de canciones. Falta hacer el instalador en un Mac y probarla.
- **Salas sin tirones**: quien entraba en una sala oía saltos en cada cambio de canción y cada vez que alguien añadía algo. Ahora un desfase pequeño se corrige acelerando o frenando un 2-4 %, que no se nota, y solo se salta cuando la distancia es grande o quien abrió la sala mueve la canción.
- **Playlists enteras en una sala, por turnos**: *Reproducir* o *Aleatorio* en una lista o un álbum la pone entera, alternando una canción de cada persona. Una canción suelta pasa por delante de la lista de quien la pide. *Quitar las mías* las retira de golpe.
- **Las portadas de tus playlists pasan entre el móvil y el PC**. Antes llegaba la ruta del archivo del otro aparato y la portada salía vacía; las que ya estaban así se arreglan solas al sincronizar.
- **La sincronización es casi al momento**: el móvil envía cada cambio a los pocos segundos y mira si hay novedades del PC cada 2 minutos con la app abierta (antes, cada 5-15).
- **El móvil y el PC se sincronizan estés donde estés**, y sin tener que estar encendidos a la vez: cada uno deja sus cambios en un buzón cifrado en internet (Firebase) y el otro los recoge al abrir Joseo. No hay que volver a emparejar.
- **Inicio nuevo**, pensado para poner música con un toque:
  - **Flow**: mezcla sin fin de lo tuyo con canciones nuevas del mismo rollo. Al lado, *Por descubrir*, *Novedades* y ambientes (alegre, fiesta, deporte, chill, melancólico, concentración), que salen de tus canciones. Con *Estilos* se elige género.
  - **Mixes inspirados en…**: canciones tuyas, cada una lanza su mix. En todo Inicio, tocar una canción pone esa y sigue con parecidas; la estantería entera solo suena con su botón ▶.
  - **Hecho para ti, cada día**: hasta 8 mixes por estilos y artistas tuyos, que cambian a diario.
  - *Abierto hace poco* lleva a los últimos álbumes, playlists y artistas. *Novedades de tus artistas* pasa al final.
  - En el PC: buscador arriba, flechas en cada fila, y botones de reproducir y menú al pasar el ratón.
  - Las versiones de karaoke y tributo no salen en las propuestas.
- **El PC no apuntaba lo que se escuchaba**: el historial, *Lo que más escuchas* y las estadísticas se quedaban vacíos. Ahora se guarda, contando el tiempo que ha sonado de verdad y no hasta dónde se ha saltado.
- **Las canciones cargan antes y dejan de fallar porque sí**: la app probaba un enlace al azar de los que da YouTube, así que uno malo tiraba la canción entera y uno bueno dejaba pasar los malos. Ahora prueba uno de cada tipo, pidiendo la canción entera como hace el reproductor, y descarta solo los que no van. La primera versión de esto (b29972924) pedía solo un trocito y daba por buenos enlaces que YouTube corta: con la sesión iniciada no sonaba nada en el PC. Corregido el mismo día.
- La app recuerda qué forma de pedir canciones le está funcionando y empieza por esa, y saltar a una canción que ya se estaba preparando aprovecha ese trabajo en vez de empezar de cero.
- **Calidad de serie: media (unos 130 kbps) en vez de baja (66 kbps)**, también en descargas. Quien ya hubiera elegido una la conserva.
- **Una canción guardada en caché en calidad baja ya no se queda así**: con wifi se cambia sola por la calidad elegida, sin hacerla esperar. Las descargas no se tocan.
- La calidad alta sin YouTube Premium ya no deja canciones sin sonido: suena la mejor que haya.
- De SimpMusic: tocar una canción nada más abrir la app ya no se mezcla con la cola anterior, y no vuelven a sonar mudas las canciones con varios idiomas.
- **Normalizar volumen en el PC** (*Ajustes → Audio*), que solo estaba en el móvil: baja las canciones grabadas más altas para que todas suenen parecido. Apagado de serie.
- **El PC se entera de las versiones nuevas sin cerrarlo**: Joseo sigue abierto junto al reloj al cerrar la ventana, y solo miraba al arrancar. Ahora mira cada 3 horas, y si se instala una versión a mano con Joseo abierto, al volver a abrirlo entra la nueva en vez de la vieja.
- **Entrar con Google en el PC**: se abre una ventana de Chrome o Edge para iniciar sesión en la página de Google, y al terminar se cierra sola y Joseo queda con la sesión. Antes salía un cartel de que no se podía.
- **Importar a favoritos**: al importar una lista se elige si va a una playlist o a *Mis favoritos*, en el mismo orden y sin repetir los que ya estén. El enlace de las canciones favoritas de Deezer se reconoce solo.
- **Joseo para Windows**, primera versión. Barra del reproductor fija abajo, con volumen, letra y cola a mano; al tocar la carátula se abre a pantalla completa, con la portada a un lado y la letra o la cola al otro (Esc la cierra). Listas en tabla, con álbum y duración. Lateral con *Sala* y *Mi móvil*, salas a dos columnas, clic derecho para el menú de una canción, espacio para pausar, Ctrl+flechas para cambiar de canción y Ctrl+F para buscar. Se instala sin permisos de administrador, abre los archivos `.joseo` con doble clic y se actualiza sola, como en el móvil.
- **Móvil y PC con la misma biblioteca**: en el PC, *Mi móvil* enseña un código; en el móvil, *Ajustes → Sincronización de biblioteca* lo escanea. Pasan me gusta, artistas, álbumes, playlists e historial por la red de casa, al abrir Joseo y cada 15 minutos. Las descargas no pasan.
- **Traer los me gusta de YouTube Music** (+ → *Importar música*): con la sesión iniciada, pasan directos a favoritos, sin crear una playlist y en el mismo orden. Se puede repetir cuando se quiera: añade los que falten y no quita ninguno.
- **Salas** (+ → *Sala*): uno la abre, los demás entran con el código, un enlace o un QR, y suena lo mismo a la vez en todos los móviles. Cualquiera pone canciones desde cualquier pantalla, y se ve quién ha pedido cada una. Cuando nadie pide nada, se rellena con los gustos de todos, y se puede elegir ambiente (alegre, tranquilo…) y estilos (house, reguetón…). Usa el servidor público de Metrolist, por el que pasan el nombre de cada uno y las canciones de la sala, incluidas las que se mandan de los gustos.
- **Deslizar una canción**: a la derecha suena después de la actual, a la izquierda me gusta. Se ve el color y el icono de lo que va a pasar, y el móvil vibra al llegar al punto.
- Plan de la versión de PC, en `docs/escritorio.md`.
- **Enviar una playlist a otro Joseo**: menú **⋮** de la playlist → *Enviar a otro Joseo*. Es un archivo `.joseo` que se manda por WhatsApp o por donde sea. Al abrirlo se ven las canciones y se guarda sin buscar nada, porque lleva las canciones exactas. Si ya la tenías, añade las que falten. No lleva nada de quien la envía.
- **Copia en tu cuenta de Google**: playlists, me gusta, artistas seguidos y álbumes guardados, sin la sesión ni los ajustes. La sube Android con su copia de seguridad, y al instalar Joseo en otro móvil ofrece recuperarla. En *Ajustes → Respaldo* se ve cuándo se hizo y se puede hacer al momento.
- **Se actualiza sola**: al abrirse mira si hay versión nueva en GitHub, la descarga con wifi y solo queda pulsar *Actualizar*. También en *Ajustes → Buscar actualizaciones*.
- **Buscar propio**: géneros y tus artistas al entrar, tu biblioteca y sugerencias mientras escribes, y un mejor resultado seguido de canciones, artistas, álbumes y playlists. Cada canción lleva su menú **⋮** (me gusta, añadir a playlist, mix…). Los vídeos solo salen en su propio filtro.
- **Biblioteca propia**: favoritos, descargas y más escuchadas arriba, y debajo una sola lista con tus playlists, álbumes, artistas y podcasts, con filtros, orden y buscador.
- Botón de reproducir en la barra superior de álbumes y playlists, a mano cuando la lista ya se ha desplazado.
- **Volver a importar una playlist la completa**: añade al final las canciones que falten, sin repetir las que ya están ni crear otra lista.
- **Importar playlists** de Spotify, Deezer y Apple Music con su enlace (+ → *Importar playlist*, o compartiéndola con Joseo desde la otra app), de un CSV de Exportify, TuneMyMusic o Soundiiz, o pegando una canción por línea. Dice qué canciones no ha encontrado. Busca unas 100 por minuto y espera si YouTube pide una pausa.
- **Reproductor propio**, en una sola pantalla y sin deslizar hacia abajo. Al tocar la carátula o *Letras*, la carátula se encoge a la esquina y aparece la letra; con *Cola* pasa lo mismo. Los controles no se mueven, y la salida de audio queda a un toque. Compartir la letra como foto, ajustarla y verla a pantalla completa están encima de la letra. Los demás estilos siguen en *Ajustes → Estilo de Sonando Ahora*.
- **Inicio propio**, hecho con lo que escuchas en la app y no con lo que manda YouTube: accesos a favoritos, descargas y playlists, *Volver a escuchar*, tus más escuchadas, favoritos olvidados, novedades de los artistas que sigues, álbumes para ti, playlists y artistas.
- *Personalizar Inicio*: elegir qué secciones se ven y en qué orden.
- **Carátulas de disco** en lugar de las miniaturas de los vídeos, buscadas en Deezer por título y artista, y portadas de álbum más nítidas. Se quita en *Ajustes → Carátulas de disco*.
- *Copiar a mis playlists* en las listas de YouTube Music: la copia es solo de la app.
- Logo propio: la J del rayo, con otros cuatro iconos para elegir en Ajustes.
- 18 paletas en *Ajustes → Color de tema → Paleta de Joseo*, con vista previa al tocarlas.
- Fondo aurora en Inicio, Buscar y Biblioteca, con interruptor. No se usa en modo AMOLED.
- `scripts/actualizar-simpmusic.sh`, para traer las novedades de SimpMusic en una rama aparte, y `scripts/marca.py`, que les pone nuestra marca a sus textos.

### Cambiado
- **Volumen propio en Windows**: la barra de Joseo ya no mueve su volumen en el mezclador de Windows, que queda para ti, y sube de forma natural en todo el recorrido en lugar de sonar altísima desde el principio. El volumen que tenías se conserva, en otro punto de la barra.
- **Si una canción falla porque no hay sesión iniciada, se avisa de eso** y de cómo iniciarla (en el PC, con el móvil), en lugar de «tiempo agotado, comprueba la conexión».
- **Las 8 siguientes de la cola quedan preparadas**: además de las 2 que ya preparaba el reproductor, se buscan los enlaces de las 6 de después, de una en una y cuando la canción lleva unos segundos sonando. Al pasar de canción no hay que esperar a YouTube. Si YouTube deja de responder, para un cuarto de hora. Cómo se carga la canción que se toca no cambia.
- **El mix de la canción que suena está en la pestaña *Cola***. Deja sonando la canción y llena la cola con parecidas.
- **La primera canción arranca antes**: el descifrado de YouTube se prepara al abrir la app, en segundo plano. No cambia cómo se reproducen las canciones.
- La copia de seguridad automática en *Descargas/Joseo* viene activada, ya no necesita conexión, y Ajustes avisa de que lleva la sesión dentro.
- **El cristal se nota**: borde de luz en todo el contorno y reflejo en barra, botones, filtros, hojas, tarjetas y reproductor. Se tiñe menos de negro, y el fondo aurora tiene más color, también detrás de la barra inferior.
- Al importar, la búsqueda es más permisiva: no se atasca con tildes, «Remastered», «feat.», unos segundos de diferencia o artistas escritos de otra forma. Las que podrían ser otra versión se importan y se señalan, y tocar una canción dudosa o no encontrada la busca.
- El mix de una canción se lanza desde el menú de la propia canción.
- Tres pestañas: Inicio, Biblioteca y Buscar. Las estadísticas están en Biblioteca.
- Cuando una canción no se puede reproducir, el aviso lo dice así en vez de culpar a la conexión.
- El historial de escucha viene activado, porque Inicio sale de él. No sale del dispositivo.
- Me gusta, seguimientos y playlists se quedan en la app: no se envía nada a la cuenta de YouTube.
- Cristal líquido activado de serie.
- Se compila la variante FOSS, sin Sentry ni estadísticas de uso. Identificador propio (`com.musiquita.player`).
- SimpMusic solo aparece en los créditos, como pide su licencia, y donde se nombra un servicio suyo.

### Corregido
- **Las playlists importadas de más de 50 canciones solo enseñaban las 50 primeras.** Estaban todas guardadas: se arregla solo al abrir la playlist, sin volver a importarla.
- Reproducir una playlist larga ponía en cola solo las canciones que se habían cargado en pantalla. Ahora la pone entera.
- *Buscar* podía abrirse ya desplazado hasta el final.
- 87 textos de SimpMusic que salían en inglés, ahora en español.
- Se deshace el cambio de carga de la versión del 23/12 a las 13:18 (pedir la canción de varias formas a la vez y prepararla antes de tocarla): dejó canciones sin sonar.
- El botón *Mix* del reproductor no hacía nada.
- Escuchar juntos: los invitados nunca recibían la cola del anfitrión, y podían volver atrás en la canción cuando esta cambiaba.
- Cargar una canción ya no puede estropear la petición de la siguiente mientras se prepara.
- Si YouTube rechaza una canción pedida con la sesión, se vuelve a pedir como lo hace SimpMusic, sin ella.
- Con la sesión de Google iniciada, las canciones se piden con esa sesión. SimpMusic las pide sin ella y YouTube puede rechazarlas por creer que eres un bot (sus avisos #2861 y #2946).

### Eliminado
- El Inicio de YouTube Music, los vídeos musicales, la pestaña de mixes, los comentarios, Escuchar juntos, Wrapped y sus resúmenes, el Replay Mix, la tarjeta de gustos con IA y las listas de éxitos de SimpMusic.
- Avisos, blog, donaciones, promociones y actualizaciones de SimpMusic.
- La app en React Native y sus APK. Sus ideas de diseño y funciones están en `docs/diseno.md`.

## [Sin publicar en la app React Native]

### Corregido
- Compilación de Android: `react-native-image-colors` compila su Kotlin para JVM 17, como el resto, y Gradle dispone de 1 GB de metaspace (con 512 MB se agotaba en un build completo).

### Cambiado
- Los `build.gradle` propios usan la sintaxis que exigirá Gradle 10, y el JDK 17 se resuelve con el plugin foojay. Se aplica desde `plugins/withGradleFixes.js`, así que sobrevive a `expo prebuild`.

## [0.4.2] — 2026-12-22

### Añadido
- *Fuente de audio → Probar NewPipe*: comprueba seis canciones con la conexión actual.
- Logs de depuración: `adb logcat -s MusiquitaNP`.

## [0.4.1] — 2026-12-22

### Eliminado
- Reproductor de vídeo de YouTube: la app vuelve a ser solo audio, con segundo plano.

### Conocido
- Con las pistas de audio de YouTube Music, NewPipeExtractor obtuvo 0 de 12 desde el PC por la verificación anti-bots. Falta comprobarlo en el móvil.

## [0.4.0] — 2026-12-22

Versión de prueba centrada solo en que suene la música.

### Añadido
- **NewPipeExtractor** v0.27.2 como fuente de audio principal (módulo nativo Kotlin en `modules/newpipe`).
- **Respaldo automático** con el reproductor oficial de YouTube cuando el audio directo no está disponible. El vídeo se ve mientras suena y se pausa al salir de la app, como exige YouTube.

### Cambiado
- El catálogo ya no descarga el reproductor de YouTube al arrancar (crear la sesión: 649 → 124 ms en el PC).
- Al cambiar de canción, la anterior se calla al momento.
- Piped deja de ser un respaldo automático (encadenaba 7 servidores con esperas); se puede elegir a mano.

### Eliminado
- Resolución de audio por clientes InnerTube y su lista en Ajustes.
- `README.md` y `AGENTS.md`.

### Conocido
- YouTube pide verificación anti-bots en muchas canciones: en una prueba desde el PC, NewPipeExtractor obtuvo audio completo en 1 de 12. El reproductor oficial inició las 12.
- NewPipeExtractor es GPLv3: si se distribuye la app, su código tendría que publicarse bajo esa licencia.

## [0.3.4] — 2026-10-27

### Cambiado
- Nueva compilación con los últimos cambios del usuario.

## [0.3.3] — 2026-10-27

### Cambiado
- Nueva compilación con los últimos cambios del usuario.

## [0.3.2] — 2026-10-27

### Cambiado
- Nueva compilación con los últimos cambios del usuario.

## [0.3.1] — 2026-10-27

### Cambiado
- Nueva compilación con los últimos cambios del usuario (incluye `StreamResolver` probando primero `MusicRepository.getAudioStreams`).

## [0.3.0] — 2026-10-27

### Cambiado
- Cambios del usuario en la resolución del audio (`MusicRepository.getAudioStream` y `StreamResolver`).

## [0.2.0] — 2026-10-27

### Añadido
- **Fuente de audio configurable** (*Ajustes → Fuente de audio*): YouTube (InnerTube) o **tu propio servidor REST**.
  - `BackendClient`: `GET /search?q=` y `GET /streams/:id`, con timeout de 10 s, reintentos con backoff exponencial (5xx/429/408/red), token Bearer opcional y parser tolerante a variantes del esquema.
  - `pickBestStream`: elige automáticamente el flujo de mayor bitrate reproducible (o el de la calidad elegida), descartando WebM/Opus en iOS.
  - Las pistas del servidor se marcan `source: 'backend'` y siempre se resuelven allí. Con «Mi servidor» como proveedor, también el catálogo de YouTube se pide al backend por id.
  - Búsqueda: sección «En tu servidor» en paralelo a los resultados de YouTube.
  - Botón «Probar conexión».
- `usePlayerState()` / `usePlayerStatus()`: estado consolidado para la UI (`idle`/`buffering`/`playing`/`paused`/`error`, posición, duración, búfer, cola, shuffle, repetir y acciones).
- Reintento ante cortes de red con espera progresiva (1,5 s → 4 s), y URL nueva del backend si la anterior caduca.
- Contrato alternativo de backend: `GET /stream/:id → { streamUrl }` (se usa si `/streams/:id` responde 404).
- **Nivel de animaciones** (*Apariencia → Animaciones y rendimiento*): Completas / Reducidas / Mínimas. Sustituye a «Reducir movimiento», que se migra solo.
- **Calidad del cristal**: Alta / Equilibrada (blur más ligero) / Ahorro (sin blur real).

- **Importar playlists** (*Biblioteca → ☁︎*):
  - **YouTube Music / YouTube:** pega el enlace y se copia entera, recorriendo todas las páginas.
  - **Spotify:** CSV de Exportify (API oficial de Spotify). **Tidal, Apple Music, Deezer…:** CSV de TuneMyMusic o Soundiiz. También vale texto pegado («Artista - Título», «Título by Artista»…).
  - Emparejado automático con YouTube Music: puntúa título, artista y duración, normaliza "feat.", "Remastered"… y penaliza remixes, directos y covers no pedidos. En una prueba real acertó 9 de 9 canciones y descartó la inexistente, en unos 2 s.
  - Revisión: estados lista / dudosa / no encontrada, cambiar la canción elegida, descartar, y nombre de la playlist.
  - Respaldo: endpoint paginado del servidor propio `GET /playlist/:id?token=` (acepta `continuationToken`, `nextPageToken` o `nextpage`).

### Rendimiento
- La aurora animada se dibuja **detrás** del `BlurTargetView`: antes obligaba a recalcular el blur de la barra y del mini-reproductor en cada fotograma, aunque no se tocara nada. Además se pausa con el reproductor abierto y con la app en segundo plano.
- Estado de reproducción en un store compartido (`playbackUiStore`) con un solo par de listeners nativos. Antes cada fila de canción abría los suyos. Las filas usan `useTrackPlayback(id)` y solo se re-renderiza la que cambia.
- `freezeOnBlur` en pestañas y pantallas apiladas: lo que no está a la vista no se re-renderiza.
- Biblioteca (me gusta, historial), playlists y cola con `FlatList` virtualizada y ventanas de render ajustadas. Estanterías del inicio memoizadas, con `getItemLayout`.
- Imágenes con caché `memory-disk`. Sin transición de fundido con animaciones mínimas.
- Los colores de la carátula solo se actualizan si cambian, así se evita re-renderizar el tema entero.

### Corregido
- «source error» al reproducir: la verificación pedía 2 bytes, que googlevideo sirve aunque luego bloquee la reproducción real. Ahora usa `HEAD` con rango abierto `bytes=0-`, igual que ExoPlayer.
- Si ExoPlayer falla con un error de origen, se reintenta con el siguiente cliente InnerTube.
- Mensaje claro cuando YouTube bloquea la canción por su protección anti-bots.
- Nuevo orden de clientes por defecto (YTMUSIC, IOS, MWEB, ANDROID_VR…), con migración de los ajustes guardados.

### Conocido
- Desde octubre de 2026, YouTube exige un *PO token* (verificación anti-bots) para servir el audio completo de casi todas las pistas oficiales. En una muestra de 12 canciones populares, 0 sonaron de forma anónima. No se implementa la generación de ese token.

## [0.1.0] — 2026-10-27

Primera versión completa de la app.

### Añadido
- **Proyecto:** Expo SDK 58, React Native 0.88 (New Architecture), TypeScript estricto, Expo Router.
- **Capa de datos (`MusicRepository`)** con youtubei.js 18: búsqueda con filtros (canciones, vídeos, álbumes, artistas, playlists), sugerencias en vivo, «quizá quisiste decir», inicio de YouTube Music con scroll infinito, álbum, artista (populares, discografía, similares), playlists con paginación, radio/automix y letras.
- **Mappers independientes del idioma**: las secciones se clasifican por el tipo real de cada elemento, no por el título en inglés. Carátulas reescaladas a 1200 px.
- **`StreamResolver`**: cascada de clientes InnerTube configurable, selección de formato solo audio (Opus/WebM o AAC/M4A según calidad), descifrado con intérprete JS propio, verificación con `Range: bytes=0-1`, caché hasta la caducidad de la URL.
- **Motor de audio** (`@rntp/player` v5 / Media3): servicio en primer plano, notificación y pantalla de bloqueo, caché en disco LRU configurable, precarga de la siguiente pista, saltar silencios, velocidad, normalización de volumen por `loudnessDb`.
- **`QueueController`**: cola en JS con ventana nativa `[actual, siguiente]`, shuffle que conserva la actual, repetir off/todo/una, radio infinita al final de la cola, reproducir a continuación / añadir a la cola / mover / quitar, reintento automático con URL nueva ante errores 403, salto de pistas no reproducibles, temporizador de apagado con fundido o al terminar la canción, reanudar la cola y la posición al abrir.
- **Biblioteca local** (MMKV): me gusta, playlists propias (crear, renombrar, reordenar, borrar), guardados (álbumes/artistas/playlists), historial con contador de reproducciones, búsquedas recientes.
- **UI Liquid Glass**: blur real en Android 12+ vía `BlurTargetView`, tinte, reflejo especular, borde de luz, sombra; fondo aurora animado; barra de pestañas con «gota» líquida; mini-reproductor con deslizamiento para saltar; hojas inferiores de cristal; toasts.
- **Reproductor completo** con 4 diseños (inmersivo, clásico, minimal, vinilo giratorio), carátula con gesto para saltar, deslizar hacia abajo para cerrar, barra de progreso arrastrable con búfer, letras, códec/bitrate en vivo.
- **Personalización**: tema oscuro/AMOLED/claro/sistema, acento dinámico de la carátula o paletas o color libre (hex), 4 estilos de fondo, 3 tipografías + sistema, tamaño de texto, redondez, densidad, forma de carátula, estilos de mini-reproductor y barra, orden y visibilidad de las secciones de inicio, háptica, reducir movimiento, 4 «estilos rápidos» de un toque.
- Documentación: README, CHANGELOG, ROADMAP.
- Script `npm run build:apk` → `builds/musiquita-<versión>.apk` (arm64-v8a por defecto, `ABIS=all` para todas).

### Corregido
- «Reanudar al abrir» desactivado ahora vacía la cola al arrancar.

### Build (Windows)
- CMake 3.31.6 del SDK (`cmake.dir` en `local.properties`): su ninja 1.12 soporta rutas largas; con el 3.22.1 los módulos C++ (nitro-modules, worklets) fallaban por MAX_PATH.
- Config plugin `plugins/withKotlinJvmTargetValidation.js`: evita el error «Inconsistent JVM Target» de `react-native-image-colors` con JDK 21.
- Bloqueados permisos que la app no usa: `SYSTEM_ALERT_WINDOW` y almacenamiento antiguo.
