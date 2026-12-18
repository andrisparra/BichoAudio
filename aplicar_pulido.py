# Pulido: karaoke más corto y sin mover títulos, corazón con fade, sin logo CD en portada,
# miniatura a la izquierda de los títulos y espaciado de títulos. Si algo no coincide, NO escribe nada.
import os
import shutil
import sys

BASE = "app/src/main/java/com/parraanimation/parraamp/"
UI = BASE + "Ui.kt"
SONG = "app/src/main/java/com/parrasoftware/fidelidac/ui/songlist/ClipOverlay.kt"

CAMBIOS_UI = [
    ("\n            CoverHiResBadge(visible = item.mediaId == cdBadgeId, cd = true)", ""),
    ("Column(Modifier.fillMaxWidth().padding(start = clipShift(), end = 140.dp))",
     "Column(Modifier.fillMaxWidth().padding(start = clipShift(), end = 100.dp))"),
    ("lineHeight = 31.sp, maxLines = 1", "lineHeight = 28.sp, maxLines = 1"),
    ("lineHeight = 24.sp, maxLines = 1", "lineHeight = 22.sp, maxLines = 1"),
    ("        // Deslizador de voz, debajo del corazón\n",
     "        var vozAbierta by remember { mutableStateOf(false) }\n"
     "        // Deslizador de voz, debajo del corazón\n"),
    ("        VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp))",
     "        Box(Modifier.align(Alignment.BottomEnd).padding(end = 4.dp).size(44.dp, 130.dp)) {\n"
     "            VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.BottomEnd), onAbierto = { vozAbierta = it })\n"
     "        }"),
    ("        IconButton(onClick = onFav, modifier = Modifier.align(Alignment.TopEnd).size(40.dp)) {\n"
     "            Image(\n"
     "                painter = painterResource(if (isFav) R.drawable.heart_fill else R.drawable.heart_outline),\n"
     "                contentDescription = null,\n"
     "                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(likeTint),\n"
     "                modifier = Modifier.size(26.dp).graphicsLayer { scaleX = likeScale.value; scaleY = likeScale.value }\n"
     "            )\n"
     "        }",
     "        androidx.compose.animation.AnimatedVisibility(\n"
     "            visible = !vozAbierta,\n"
     "            modifier = Modifier.align(Alignment.TopEnd),\n"
     "            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(350)),\n"
     "            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250))\n"
     "        ) {\n"
     "        IconButton(onClick = onFav, modifier = Modifier.size(40.dp)) {\n"
     "            Image(\n"
     "                painter = painterResource(if (isFav) R.drawable.heart_fill else R.drawable.heart_outline),\n"
     "                contentDescription = null,\n"
     "                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(likeTint),\n"
     "                modifier = Modifier.size(26.dp).graphicsLayer { scaleX = likeScale.value; scaleY = likeScale.value }\n"
     "            )\n"
     "        }\n"
     "        }"),
]

CAMBIOS_SONG = [
    ("    val target = 0.dp", "    val target = if (ClipUi.visible) 72.dp else 0.dp"),
    ("modifier = Modifier.align(Alignment.CenterEnd).padding(end = 62.dp),",
     "modifier = Modifier.align(Alignment.CenterStart),"),
]


def aplicar(texto, cambios, nombre):
    for viejo, nuevo in cambios:
        if nuevo and nuevo in texto and viejo not in texto:
            continue
        veces = texto.count(viejo)
        if veces == 0 and not nuevo:
            continue
        if veces != 1:
            sys.exit("No aplicado en " + nombre + ": el fragmento aparece " + str(veces) +
                     " veces (debe ser 1). Nada fue modificado.\n>>> " + viejo[:90])
        texto = texto.replace(viejo, nuevo)
    return texto


def main():
    if not os.path.exists(UI) or not os.path.exists(SONG):
        sys.exit("No encuentro los archivos. ¿Estás en ~/BichoAudio?")
    with open(UI, encoding="utf-8") as f:
        ui = f.read()
    with open(SONG, encoding="utf-8") as f:
        song = f.read()
    nuevo_ui = aplicar(ui, CAMBIOS_UI, "Ui.kt")
    nuevo_song = aplicar(song, CAMBIOS_SONG, "ClipOverlay.kt")
    if nuevo_ui != ui and not os.path.exists(UI + ".respaldo_pulido"):
        shutil.copy(UI, UI + ".respaldo_pulido")
    if nuevo_song != song and not os.path.exists(SONG + ".respaldo_pulido"):
        shutil.copy(SONG, SONG + ".respaldo_pulido")
    with open(UI, "w", encoding="utf-8") as f:
        f.write(nuevo_ui)
    with open(SONG, "w", encoding="utf-8") as f:
        f.write(nuevo_song)
    shutil.copy("VoiceSlider.kt", BASE + "VoiceSlider.kt")
    print("Listo. Pulido aplicado.")


if __name__ == "__main__":
    main()
