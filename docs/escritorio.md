# Ruta de la versión de PC

Estado a 2026-12-23. **Hecho:** identidad y carpeta de datos propias (`.joseo`), lateral con Sala y Mi móvil, sala a dos columnas, clic derecho y teclado, instalador `.msi` por usuario con su actualizador, doble clic en `.joseo` y publicación junto al APK (`scripts/build-pc.sh`).

**Interfaz (rediseño del 2026-12-23):** fuera la cápsula flotante y el panel derecho. `escritorio/ReproductorPc.kt` pone la barra fija y abre la página grande (`JoseoDesktopPage`: portada a la izquierda, Letra o Cola a la derecha) sobre todo lo demás. `escritorio/TablaCanciones.kt` da a las canciones columnas de álbum y duración, y a las páginas de playlist, álbum y artista un tinte arriba en vez de un color entero. Ventana mínima de 980×620.

**Comprobado:** la app entera dibujada sin ventana, con su base de datos real, y pruebas automáticas del teclado, los archivos y el script de actualización. **Sin comprobar:** el instalador en un PC, que suene con sesión, la sincronización con un móvil, una sala entre móvil y PC, y el consumo con el cristal.

Lo que sigue es el plan original.

## De qué se parte

SimpMusic ya tiene versión de Windows, macOS y Linux, y Joseo comparte con ella casi todo el código:

- **Compila hoy.** El código de escritorio (`:composeApp:compileKotlinJvm`) incluye lo nuestro: Inicio, Buscar, Biblioteca, salas, cristal e importación.
- **Reproduce con libmpv**, que se descarga con `./gradlew :composeApp:mpvSetupAll`. En este PC aún no está descargado.
- **Sesión sin escribir contraseñas:** el móvil se la pasa al PC con un QR (*Ajustes → Enviar inicios de sesión*). La importación desde el navegador, en Windows, solo sirve para los de la familia de Firefox.
- **Biblioteca compartida:** la sincronización entre móvil y PC de SimpMusic lleva me gusta, playlists e historial por la red de casa.
- **Extras que ya existen:** mini-reproductor en ventana propia, icono en la bandeja, controles multimedia de Windows y pantalla completa con F11.

## Qué falta para que sea Joseo

| Qué | Dónde | Cómo está |
|---|---|---|
| Nombre, icono e identificador | `desktopApp/build.gradle.kts`, `conveyor.conf`, `DesktopApp.kt`, `WindowsProtocolRegistrar.kt` | Dicen SimpMusic |
| Carpeta de datos | `getHomeFolderPath(".simpmusic")` y tres rutas en `core/media/media-jvm` | La misma que SimpMusic: con los dos instalados se pisarían |
| Reproductor | `escritorio/ReproductorPc.kt`, `JoseoDesktopPage.kt` | Hecho: barra fija y página a dos columnas |
| Barra lateral | `DesktopSidebar.kt` | La de SimpMusic, con sus secciones |
| Actualizaciones | `appupdate/AppUpdater.kt` | Solo hay versión de Android |
| Copia de la biblioteca | `librarycopy/` | Solo Android: usa la copia de Google del móvil |
| Abrir un `.joseo` con doble clic | `MainActivity.openPlaylistFile` | Solo Android. *Importar playlist → Elegir archivo* ya es común |

## Fases

### 0. Que arranque
1. Descargar libmpv y abrir la app en modo desarrollo (`:desktopApp:run`).
2. Separar la carpeta de datos (`.joseo`) y el identificador **antes** de usarla en serio, para no tener que mover datos después.
3. Comprobar que suena, que la sesión llega desde el móvil por QR y cuánto tarda la primera canción.

**Hecha cuando:** se inicia sesión y suena una playlist entera.

### 1. Una sala entre móvil y PC
1. Abrir una sala en el PC y entrar desde un móvil, y al revés.
2. Medir si van a la vez con reproductores reales. En las pruebas automáticas, con reproductores simulados, había unos 0,1 s entre los dos.
3. Página de sala a dos columnas: la cola a la izquierda y la gente, los ambientes y los estilos a la derecha. El código, grande, para leerlo desde el sofá.
4. Dejar elegir qué aparatos suenan: con todos en la misma habitación, el PC pone la música y los móviles solo piden.

**Hecha cuando:** tres personas aguantan una hora de sala con el PC de altavoz.

### 2. Interfaz de escritorio
1. Barra lateral propia: Inicio, Buscar, Sala y tus playlists.
2. Reproductor a lo ancho: carátula y letra a la vez, con la cola al lado.
3. Ratón y teclado: clic derecho para el menú de una canción, botones al pasar por encima (deslizar es cosa del móvil), espacio para pausar y Ctrl+F para buscar.
4. Comprobar el consumo con el cristal activado. SimpMusic midió bastante más gráfica con él, y aquí se juega.

### 3. Instalador y actualización
1. **Instalador `.msi` por usuario**, hecho con el empaquetador de Compose: no pide administrador. SimpMusic usa Conveyor, que obliga a instalar un certificado a mano.
2. Windows avisará de «editor desconocido», porque un certificado de firma se paga. Con tres personas se acepta el aviso.
3. `AppUpdater` para PC: mismo repositorio y mismas versiones que el móvil, comprobando el SHA-256 antes de instalar.
4. Que `publicar.sh` suba el `.apk` y el `.msi` juntos. Si las versiones no van a la par, una sala puede mezclar una Joseo nueva y otra vieja.

### 4. Después
Doble clic en `.joseo`, enlaces de sala que abran Joseo, y macOS o Linux solo si alguien lo pide.

## Riesgos

- **El servidor de las salas es de Metrolist**, gratuito y ajeno. Su programa es público, así que si cierra se puede montar uno propio y publicar una versión con la nueva dirección. Todos tendrían que estar en el mismo.
- **YouTube** puede tratar distinto al PC y al móvil. En el PC, las canciones se piden con el mismo código, pero no está medido con sesión.
- **Cada actualización de SimpMusic** toca también el escritorio. Lo nuestro, en archivos propios, como en el móvil.
