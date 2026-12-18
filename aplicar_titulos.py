# Títulos más pequeños y en su posición original; la miniatura de video queda a la derecha.
# Si algo no coincide, NO escribe nada. Se puede repetir sin problema.
import os
import shutil
import sys

BASE = "app/src/main/java/com/parraanimation/parraamp/"
SONG = "app/src/main/java/com/parrasoftware/fidelidac/ui/songlist/ClipOverlay.kt"

CAMBIOS_UI = [
    ("Column(Modifier.fillMaxWidth().padding(start = clipShift(), end = 56.dp))",
     "Column(Modifier.fillMaxWidth().padding(start = clipShift(), end = 140.dp))"),
    ("                    t.title.length <= 16 -> 27.sp\n"
     "                    t.title.length <= 24 -> 23.sp\n"
     "                    else -> 20.sp",
     "                    t.title.length <= 16 -> 23.sp\n"
     "                    t.title.length <= 24 -> 20.sp\n"
     "                    else -> 17.sp"),
    ("t.artist, color = Color.White, fontSize = 20.sp",
     "t.artist, color = Color.White, fontSize = 17.sp"),
]

CAMBIOS_SONG = [
    ("    val target = if (ClipUi.visible) 72.dp else 0.dp",
     "    val target = 0.dp"),
    ("modifier = Modifier.align(Alignment.CenterStart),",
     "modifier = Modifier.align(Alignment.CenterEnd).padding(end = 62.dp),"),
]


def aplicar(texto, cambios, nombre):
    for viejo, nuevo in cambios:
        if nuevo in texto and viejo not in texto:
            continue
        veces = texto.count(viejo)
        if veces != 1:
            sys.exit("No aplicado en " + nombre + ": el fragmento aparece " + str(veces) +
                     " veces (debe ser 1). Nada fue modificado.\n>>> " + viejo[:90])
        texto = texto.replace(viejo, nuevo)
    return texto


def main():
    for ruta in (BASE + "Ui.kt", SONG):
        if not os.path.exists(ruta):
            sys.exit("No encuentro " + ruta + ". ¿Estás en ~/BichoAudio?")
    with open(BASE + "Ui.kt", encoding="utf-8") as f:
        ui = f.read()
    with open(SONG, encoding="utf-8") as f:
        song = f.read()
    nuevo_ui = aplicar(ui, CAMBIOS_UI, "Ui.kt")
    nuevo_song = aplicar(song, CAMBIOS_SONG, "ClipOverlay.kt")
    if nuevo_ui != ui and not os.path.exists(BASE + "Ui.kt.respaldo_titulos"):
        shutil.copy(BASE + "Ui.kt", BASE + "Ui.kt.respaldo_titulos")
    if nuevo_song != song and not os.path.exists(SONG + ".respaldo_titulos"):
        shutil.copy(SONG, SONG + ".respaldo_titulos")
    with open(BASE + "Ui.kt", "w", encoding="utf-8") as f:
        f.write(nuevo_ui)
    with open(SONG, "w", encoding="utf-8") as f:
        f.write(nuevo_song)
    print("Listo. Títulos en su posición, más pequeños, y miniatura a la derecha.")


if __name__ == "__main__":
    main()
