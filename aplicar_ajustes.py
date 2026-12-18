# Ajustes: deslizador plegable bajo el corazón (uno solo), logo Hi-Res más pequeño.
# Si algo no coincide, NO escribe nada. Se puede repetir sin problema.
import os
import shutil
import sys

BASE = "app/src/main/java/com/parraanimation/parraamp/"
UI = BASE + "Ui.kt"
HIRES = BASE + "HiResCorner.kt"

CAMBIOS_UI = [
    # Quitar el deslizador del carrusel clásico (el de arriba)
    ("\n            if (flatT.value < 0.5f) VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp))",
     ""),
    # Un solo deslizador: plegado, bajo el corazón, se despliega hacia arriba
    ("        VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 4.dp))",
     "        VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp))"),
    # Logo Hi-Res: aparece al empezar la animación a pantalla completa, no después
    ("        logoOverlay = true\n        blurOn = true\n",
     "        logoOverlay = true\n        badgeReady = true\n        blurOn = true\n"),
]

CAMBIOS_HIRES = [
    ("modifier = Modifier.size(w * 0.155f)",
     "modifier = Modifier.size(w * 0.105f)"),
]


def aplicar(texto, cambios, nombre):
    for viejo, nuevo in cambios:
        if nuevo and nuevo in texto and viejo not in texto:
            continue
        veces = texto.count(viejo)
        if veces == 1:
            texto = texto.replace(viejo, nuevo)
        elif veces == 0 and not nuevo:
            if "CenterEnd).padding(end = 4.dp))" in texto:
                sys.exit("No aplicado en " + nombre + ": el deslizador de arriba sigue, con otro formato. Nada fue modificado.")
            continue
        else:
            sys.exit("No aplicado en " + nombre + ": el fragmento aparece " + str(veces) +
                     " veces (debe ser 1). Nada fue modificado.\n>>> " + viejo[:90])
    return texto


def main():
    if not os.path.exists(UI) or not os.path.exists(HIRES):
        sys.exit("No encuentro los archivos. ¿Estás en ~/BichoAudio?")
    with open(UI, encoding="utf-8") as f:
        ui = f.read()
    with open(HIRES, encoding="utf-8") as f:
        hires = f.read()
    nuevo_ui = aplicar(ui, CAMBIOS_UI, "Ui.kt")
    nuevo_hires = aplicar(hires, CAMBIOS_HIRES, "HiResCorner.kt")

    if nuevo_ui != ui and not os.path.exists(UI + ".respaldo_ajustes"):
        shutil.copy(UI, UI + ".respaldo_ajustes")
    if nuevo_hires != hires and not os.path.exists(HIRES + ".respaldo_ajustes"):
        shutil.copy(HIRES, HIRES + ".respaldo_ajustes")
    with open(UI, "w", encoding="utf-8") as f:
        f.write(nuevo_ui)
    with open(HIRES, "w", encoding="utf-8") as f:
        f.write(nuevo_hires)
    shutil.copy("VoiceSlider.kt", BASE + "VoiceSlider.kt")
    print("Listo. Un solo deslizador plegable y logo Hi-Res más pequeño.")


if __name__ == "__main__":
    main()
