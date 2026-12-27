#!/usr/bin/env python3
"""Joseo: pone nuestra marca en los textos que vienen de SimpMusic.

Uso: python scripts/marca.py

strings.xml de cada idioma = el de SimpMusic + lo que hace este script, nada más. Por eso al
actualizar basta con coger el suyo y volver a pasarlo (lo hace actualizar-simpmusic.sh).
Los textos que solo existen en Joseo van en values*/joseo_strings.xml.
Se puede pasar las veces que haga falta: la segunda vez no cambia nada.
"""
import io
import pathlib
import re

RES = pathlib.Path(__file__).resolve().parent.parent / "composeApp/src/commonMain/composeResources"

# «SimpMusic Lyrics» y «SimpMusic Charts» son servicios suyos y hay que llamarlos por su nombre.
BRAND = re.compile(r"SimpMusic(?! ?(?:[Ll]yrics|Charts?))")

# Textos suyos que aquí dicen otra cosa.
OVERRIDES = {
    "values": {
        "lt_scan_not_a_room": "That QR code is not from a room",
        "lt_scan_unreadable": "There is no room QR code in that image",
        "media_quality_note": "Quality changes from the next song. Downloaded songs keep theirs; ones kept in the cache improve by themselves on Wi-Fi.",
        "your_playlists": "Your playlists",
        "start_radio": "Mix from this song",
        "theme_color_default": "Joseo palette",
        "credit_app": "Your music, your way. Joseo is a personal app: it is not on any store and has no ads or tracking.",
        "help_build_lyrics_database": "Share lyrics with SimpMusic Lyrics",
        "about_us": "About",
        "auto_backup_description": "Saves a full copy in Download/Joseo. It holds your sign-in, so do not give it to anyone",
        "time_out_check_internet_connection_or_change_piped_instance_in_settings": "This song couldn't be played (%1$s)",
        "app_icon_liquid_glass": "Bolt",
        "app_icon_old_school": "Neon bolt",
        "app_icon_minimalism_light": "Grooves",
        "app_icon_minimalism_dark": "Neon grooves",
        "app_icon_pixel": "Black and white bolt",
    },
    "values-es": {
        "lt_scan_not_a_room": "Ese código QR no es de una sala",
        "lt_scan_unreadable": "En esa imagen no hay ningún código QR de una sala",
        "media_quality_note": "La calidad cambia desde la siguiente canción. Las descargadas mantienen la suya; las guardadas en caché mejoran solas con wifi.",
        "your_playlists": "Tus playlists",
        "start_radio": "Mix de esta canción",
        "theme_color_default": "Paleta de Joseo",
        "credit_app": "Tu música, a tu manera. Joseo es una app personal: no está en ninguna tienda y no tiene anuncios ni seguimiento.",
        "help_build_lyrics_database": "Compartir letras con SimpMusic Lyrics",
        "help_build_lyrics_database_description": "Envía tus letras guardadas a su base de datos comunitaria",
        "about_us": "Acerca de",
        "auto_backup_description": "Guarda una copia completa en Descargas/Joseo. Lleva tu sesión iniciada: no se la pases a nadie",
        "time_out_check_internet_connection_or_change_piped_instance_in_settings": "No se ha podido reproducir la canción (%1$s)",
        "app_icon_liquid_glass": "Rayo",
        "app_icon_old_school": "Rayo neón",
        "app_icon_minimalism_light": "Surcos",
        "app_icon_minimalism_dark": "Surcos neón",
        "app_icon_pixel": "Rayo en blanco y negro",
    },
}


# Textos que SimpMusic aún no ha traducido. En cuanto lo haga, vale el suyo.
MISSING = {
    "values-es": {
        "podcasts": "Pódcasts",
        "genres": "Géneros",
        "block_song_or_artist": "Bloquear canción o artista",
        "block_description": "Lo que bloquees no sale en los mixes, la cola infinita ni Inicio. En playlists y álbumes sigue estando",
        "blocked_songs_and_artists": "Canciones y artistas bloqueados",
        "blocked_none": "Nada bloqueado",
        "blocked_empty": "Bloquea una canción o un artista desde el menú de cualquier canción",
        "unblock": "Desbloquear",
        "share_as_image": "Compartir como imagen",
        "share_link": "Compartir enlace",
        "lyrics_sources": "Fuentes de letras",
        "lyrics_sources_off": "Todas las fuentes están apagadas",
        "find_other_lyrics": "Buscar otras letras",
        "use_these_lyrics": "Usar estas letras",
        "back_to_automatic_lyrics": "Volver a las letras automáticas",
        "find_lyrics_nothing": "No se han encontrado letras. Prueba a cambiar el título o el artista.",
        "find_lyrics_no_answer": "%1$s no responde",
        "prefer_word_by_word": "Preferir palabra por palabra",
        "prefer_word_by_word_description": "Sigue buscando si una fuente solo tiene la letra por líneas",
        "lyrics_provided_by": "Letra de %1$s",
        "sleep_end_of_queue": "Al acabar la cola",
        "sleep_end_of_album": "Al acabar el álbum",
        "sleep_radio_never_ends": "El mix no se acaba nunca",
        "sleep_songs_hint": "Cuenta la canción que suena",
        "remove_dislike": "Quitar no me gusta",
        "dislike_removed": "No me gusta quitado",
        "skip_disliked_songs": "Saltar las que no me gustan",
        "skip_disliked_songs_description": "Pasa de largo cuando sale una canción con no me gusta en YouTube. Si la tocas tú, suena",
        "pause_when_muted": "Pausar al silenciar",
        "pause_when_muted_description": "Se pausa cuando el volumen llega a cero y sigue cuando vuelve",
        "resume_long_tracks": "Seguir pódcasts y pistas largas",
        "resume_long_tracks_description": "Empieza donde lo dejaste en pódcasts y pistas de más de 10 minutos",
        "pause_all": "Pausar todas",
        "resume_downloads": "Reanudar",
        "retry_failed_downloads": "Reintentar %1$d",
        "offline_only": "Solo música descargada",
        "offline_only_description": "Pone solo lo que has descargado y deja de usar internet",
        "offline_only_home_message": "Joseo pone solo lo que has descargado. Apágalo para volver a buscar y escuchar en línea.",
        "offline_only_not_downloaded": "No está descargada. Apaga «Solo música descargada» para escucharla.",
        "turn_off": "Apagar",
        "media_quality": "Calidad",
        "media_quality_note": "La calidad cambia desde la siguiente canción. Las descargadas o guardadas mantienen la suya.",
        "media_quality_audio_wifi": "Audio · Wi-Fi",
        "media_quality_audio_streaming": "Audio · En línea",
        "media_quality_audio_mobile": "Audio · Datos móviles",
        "media_quality_audio_download": "Audio · Descargas",
        "media_quality_video_wifi": "Vídeo · Wi-Fi",
        "media_quality_video_streaming": "Vídeo · En línea",
        "media_quality_video_mobile": "Vídeo · Datos móviles",
        "media_quality_video_download": "Vídeo · Descargas",
        "media_quality_summary": "Wi-Fi %1$s · Datos móviles %2$s · Descargas %3$s",
        "media_quality_summary_desktop": "En línea %1$s · Descargas %2$s",
        "media_quality_artwork": "Carátulas",
        "media_quality_same_as_wifi": "Igual que con Wi-Fi",
        "smaller_artwork_mobile": "Carátulas más pequeñas con datos móviles",
        "smaller_artwork_mobile_description": "Carga cada carátula al tamaño al que se ve",
        "text_size": "Tamaño del texto",
        "text_size_small": "Pequeño",
        "text_size_default": "Normal",
        "text_size_large": "Grande",
        "secure_dns": "DNS seguro",
        "secure_dns_description": "Busca las direcciones por HTTPS en vez de con el DNS de tu red.",
        "secure_dns_off": "Apagado",
        "recognize_history": "Canciones reconocidas",
        "recognize_history_empty": "Aquí se guardan las canciones que reconozcas",
        "analytics_top_genres": "Géneros más escuchados",
        "analytics_sessions": "Ratos de escucha",
        "analytics_longest_session": "El más largo",
        "custom_range": "Otras fechas…",
        "analytics_custom": "Otras fechas",
        "you_and_artist": "Tú y %1$s",
        "artist_you_plays": "Veces",
        "artist_you_time": "Tiempo escuchado",
        "artist_you_first": "Primera vez",
        "artist_you_top_song": "La que más",
        "help_and_feedback": "Ayuda y opiniones",
        "tips_turn_off": "Mostrar consejos",
        "tips_turn_off_info": "Consejos cortos junto a funciones que aún no has probado",
        "tips_show_again": "Volver a ver los consejos",
        "tips_show_again_info": "Empieza otra vez desde el primero",
        "youtube_session_expired_title": "La sesión de YouTube ha caducado",
        "youtube_session_expired_sign_in": "Volver a entrar",
        "romanization_japanese": "Japonés",
        "romanization_korean": "Coreano",
        "romanization_chinese": "Chino",
        "romanization_russian": "Ruso",
        "romanization_greek": "Griego",
    },
}


def rebrand(text: str, folder: str) -> str:
    for name, value in OVERRIDES.get(folder, {}).items():
        pattern = re.compile(rf'(<string name="{name}"[^>]*>).*?(</string>)', re.S)
        text, count = pattern.subn(lambda m: m[1] + value + m[2], text)
        if count != 1:
            print(f"AVISO: {folder} ya no tiene el texto «{name}» (SimpMusic lo habrá cambiado de nombre)")
    added = "".join(f'    <string name="{name}">{value}</string>\n' for name, value in MISSING.get(folder, {}).items() if f'name="{name}"' not in text)
    text = text.replace("</resources>", added + "</resources>")
    # Solo lo que se lee, nunca el nombre de un recurso ni un comentario.
    return re.sub(r">[^<]*<", lambda m: BRAND.sub("Joseo", m[0]), text)


def main() -> None:
    changed = 0
    for path in sorted(RES.glob("values*/strings.xml")):
        with io.open(path, encoding="utf-8", newline="") as file:
            old = file.read()
        new = rebrand(old, path.parent.name)
        if new != old:
            with io.open(path, "w", encoding="utf-8", newline="") as file:
                file.write(new)
            changed += 1
    print(f"Marca aplicada: {changed} idiomas cambiados")


if __name__ == "__main__":
    main()
