# Diseño e ideas de la Musiquita original

Lo que rescatamos de la app en React Native, con los valores exactos para portarlo a Compose. El código antiguo ya no existe.

## Identidad visual

- Oscuro por defecto, con fondo `#07060B` teñido un 4 % con el acento. Claro `#F6F5FA` con la misma mezcla. AMOLED `#000000`.
- Texto `#F7F7FB` en oscuro y `#0D0C12` en claro. Secundario al 68 % y terciario al 42 %.
- El acento sale de la carátula (por defecto), de una paleta o de un color propio.
- Legibilidad del acento, hasta 8 pasos: en oscuro, con luminancia < 0,18, mezclar 18 % de blanco; en claro, con luminancia > 0,45, 18 % de negro.
- Texto sobre acento: `#0B0B10` si la luminancia del acento es > 0,42; si no, blanco.
- Radio base 22 (ajustable 0–40). Derivados: xs 0,3 · sm 0,5 · md 0,75 · xl 1,4.
- Fuentes: Outfit (por defecto), Plus Jakarta Sans, Space Grotesk o la del sistema. Escala de texto 0,85–1,3.

## Cristal

Cinco capas, de abajo arriba:

1. Desenfoque real de lo que hay detrás, intensidad 60 (10–100).
2. Tinte: `#0B0A12` + 12 % de acento en oscuro, `#FFFFFF` + 6 % en claro. Opacidad 0,35 (0–0,9).
3. Reflejo superior a 170°. Oscuro: blanco 0,14 → 0,03 (38 %) → 0 (60 %) → 0,04. Claro: 0,75 → 0,25 (40 %) → 0,05.
4. Borde de luz: 1 px blanco al 10 % (claro 70 %), más brillo interior arriba de blanco al 22 %.
5. Sombra: `0 10 30` negro 0,45 y `0 2 6` negro 0,25.

En Joseo desde el 2026-12-31: cristal solo en lo que flota, con desenfoque de 10 a 22 dp, saturación 1,2, un reflejo leve y borde de 1 px (`JoseoGlass.kt`, `LiquidGlassContainer.kt`). Lo que se desliza va liso: blanco al 8 % en oscuro y al 60 % en claro (`flatCard`).

- Cristal con desenfoque solo en lo que flota (barra, mini-reproductor, hojas). Dentro de listas, tinte sin desenfoque.
- Sin desenfoque, sumar 0,45 a la opacidad del tinte en lo flotante y 0,1 en listas, para que el texto se lea.
- Calidad: Alta, Equilibrada (desenfoque × 0,55) y Ahorro (sin desenfoque).

## Fondos

- **Aurora** (por defecto): tres manchas radiales con los colores de la paleta.
  - Opacidad 0,55 en oscuro y 0,4 en claro, por la intensidad (0,75). Degradado de cada mancha: 100 % → 45 % (al 35 %) → 0 (al 70 %).
  - Centros (x, y): (0,10, 0,08), (0,95, 0,35), (0,25, 0,85). Tamaño: 0,95 × lado mayor.
  - Ciclo de 26 s, fases 0, 0,33 y 0,66, amplitud 50–60 px, escala ± 12 %.
- Otros: malla, foco, dúo, carátula desenfocada, degradado y sólido.
- Viñeta inferior 0,85 para que se lea el texto. En Joseo es 0,34 y la opacidad 0,56 (claro 0,42): con 0,85 la barra y el mini-reproductor quedaban sobre casi negro y el cristal no tenía nada que refractar.
- Se pausa con el reproductor abierto y en segundo plano, y va **detrás** de la capa que se desenfoca. Si no, el cristal se recalcula en cada fotograma.

### Paletas

| Nombre | Acento | Aurora |
|---|---|---|
| Aurora | `#8B5CF6` | `#7C3AED` `#06B6D4` `#EC4899` |
| Atardecer | `#FB7185` | `#F43F5E` `#F59E0B` `#8B5CF6` |
| Océano | `#38BDF8` | `#0EA5E9` `#22D3EE` `#6366F1` |
| Neón | `#A3E635` | `#84CC16` `#22D3EE` `#E879F9` |
| Sakura | `#F472B6` | `#F9A8D4` `#C084FC` `#FDA4AF` |
| Bosque | `#34D399` | `#059669` `#84CC16` `#0EA5E9` |
| Lava | `#F97316` | `#DC2626` `#F97316` `#7C2D12` |
| Mono | `#E5E5E5` | `#404040` `#737373` `#A3A3A3` |
| Galaxia | `#818CF8` | `#312E81` `#7C3AED` `#0EA5E9` |
| Caramelo | `#FF6AD5` | `#FF6AD5` `#94D0FF` `#C774E8` |
| Vaporwave | `#22D3EE` | `#FF71CE` `#01CDFE` `#B967FF` |
| Oro | `#FBBF24` | `#B45309` `#FBBF24` `#78350F` |
| Cereza | `#F43F5E` | `#881337` `#F43F5E` `#4C0519` |
| Menta | `#5EEAD4` | `#2DD4BF` `#A7F3D0` `#38BDF8` |
| Café | `#D6A676` | `#78350F` `#A16207` `#44403C` |
| Ártico | `#BAE6FD` | `#E0F2FE` `#7DD3FC` `#64748B` |
| Matrix | `#22C55E` | `#14532D` `#22C55E` `#052E16` |
| Melocotón | `#FDBA74` | `#FDBA74` `#FDA4AF` `#FDE68A` |

## Movimiento

- Tres niveles: Completas, Reducidas (sin movimiento ambiental ni rebotes) y Mínimas (casi nada).
- **Gota de la barra**: el indicador viaja con muelle (amortiguación 16, rigidez 180, masa 0,7), se estira a 1,35 en horizontal y vuelve a 1 (9 / 160).
- La carátula «respira»: escala 0,88 en pausa y 1 al sonar (14 / 120).
- Vinilo: una vuelta cada 14 s; 24 s con animaciones reducidas.

## Reproductor

- Diseños: **Inmersivo** (controles en panel de cristal sobre la carátula desenfocada), **Clásico**, **Minimal** (título grande y carátula pequeña) y **Vinilo**.
- Deslizar la carátula cambia de canción (90 px o 900 px/s, giro de ± 8°). Deslizar hacia abajo cierra (140 px o 1100 px/s).
- Resplandor de la carátula y del botón de play con el color dominante.
- Barra de progreso: línea, gruesa, neón, puntos u onda. Muestra el búfer, engorda al tocarla y salta al soltar.
- Botón de play: círculo, squircle, cristal o sin fondo.
- Botones inferiores elegibles y ordenables: letra, temporizador, calidad, radio, cola, añadir y compartir.
- Etiqueta con códec y kbps reales.

## Barras, listas e inicio

- Barra inferior y mini-reproductor flotantes o acoplados. Pestañas ordenables y ocultables, menos Ajustes. Indicador: gota, punto, línea o ninguno.
- Mini-reproductor: progreso en barra, relleno o ninguno; me gusta y anterior opcionales.
- Filas simples, con divisor o en tarjeta. Densidad cómoda o compacta. Carátula redondeada, cuadrada o circular.
- Inicio con saludo según la hora y secciones ordenables y ocultables: selección rápida, recientes, mixes, tu música y YouTube.

## Temas compartibles

- Código `MSQ1.` + base64 de un JSON solo con ajustes de estética.
- Al importar se valida cada valor contra su lista o rango, y lo que falte conserva el valor actual. Un código ajeno nunca puede romper la interfaz.
- **Tema al azar**: colores HSL con saturación 0,65–0,95 y luz 0,50–0,65. Nunca toca tamaño de texto, densidad ni qué información se ve.
- Varios temas guardados con nombre.

## Importar playlists

Entradas: enlace de YouTube Music, CSV (Exportify, TuneMyMusic, Soundiiz) con separador `,` `;` o tabulador, y texto pegado («Artista - Título», «Título by Artista», «Título⇥Artista»).

Emparejado, que acertó 9 de 9 canciones en una prueba real:

- Normalizar: minúsculas, sin acentos ni signos, sin «feat.», «remastered», «radio edit», «official video», corchetes ni paréntesis de versión.
- Parecido de texto: igual 1; uno contiene al otro 0,9; si no, palabras comunes entre palabras totales.
- Puntuación: título 55 %, artista 35 %, duración 10 % (≤ 3 s: 1; ≤ 8 s: 0,6; ≤ 20 s: 0,2). Sin duración: título 60 %, artista 40 %.
- × 0,75 si el candidato es remix, directo, cover, karaoke, acústico, sped up, slowed, 8D o nightcore y el original no lo decía.
- ≥ 0,72 se acepta solo; entre 0,40 y 0,72 va a revisión; por debajo, no encontrada.
- Buscar canciones (6 primeras) y, si no hay, vídeos (4 primeros). Tres búsquedas a la vez, cancelable.
- Pantalla de revisión: cambiar la elegida, descartar y poner nombre a la playlist.
