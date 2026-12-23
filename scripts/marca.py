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


def rebrand(text: str, folder: str) -> str:
    for name, value in OVERRIDES.get(folder, {}).items():
        pattern = re.compile(rf'(<string name="{name}"[^>]*>).*?(</string>)', re.S)
        text, count = pattern.subn(lambda m: m[1] + value + m[2], text)
        if count != 1:
            print(f"AVISO: {folder} ya no tiene el texto «{name}» (SimpMusic lo habrá cambiado de nombre)")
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
