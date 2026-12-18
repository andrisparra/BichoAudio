# Corazón de contorno que se vuelve rojo y se queda rojo; títulos pegados a la barra de progreso.
# Si algo no coincide, NO escribe nada. Se puede repetir sin problema.
import os
import shutil
import sys

UI = "app/src/main/java/com/parraanimation/parraamp/Ui.kt"

CAMBIOS = [
    # Títulos bajados: pegados a la barra de progreso
    ("Column(Modifier.fillMaxWidth().padding(start = clipShift(), end = 100.dp))",
     "Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = clipShift(), end = 100.dp))"),
    # Al abrir la app, si ya es favorita, arranca en rojo
    ("val likeMix = remember { androidx.compose.animation.core.Animatable(0f) }",
     "val likeMix = remember { androidx.compose.animation.core.Animatable(if (isFav) 1f else 0f) }"),
    # Al dar like se queda rojo (antes volvía a blanco)
    ("                likeMix.animateTo(0f, androidx.compose.animation.core.tween(900))\n", ""),
    # Corazón normal de contorno; relleno rojo al dar like
    ("            Image(\n"
     "                painter = painterResource(if (isFav) R.drawable.heart_fill else R.drawable.heart_outline),\n"
     "                contentDescription = null,\n"
     "                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(likeTint),\n",
     "            androidx.compose.material3.Icon(\n"
     "                imageVector = if (isFav) androidx.compose.material.icons.Icons.Rounded.Favorite else androidx.compose.material.icons.Icons.Outlined.FavoriteBorder,\n"
     "                contentDescription = null,\n"
     "                tint = likeTint,\n"),
]


def main():
    if not os.path.exists(UI):
        sys.exit("No encuentro " + UI + ". ¿Estás en ~/BichoAudio?")
    with open(UI, encoding="utf-8") as f:
        texto = f.read()
    for viejo, nuevo in CAMBIOS:
        if nuevo and nuevo in texto and viejo not in texto:
            continue
        if not nuevo and viejo not in texto:
            continue
        veces = texto.count(viejo)
        if veces != 1:
            sys.exit("No aplicado: el fragmento aparece " + str(veces) + " veces (debe ser 1). Nada fue modificado.\n>>> " + viejo[:90])
        texto = texto.replace(viejo, nuevo)
    if not os.path.exists(UI + ".respaldo_corazon"):
        shutil.copy(UI, UI + ".respaldo_corazon")
    with open(UI, "w", encoding="utf-8") as f:
        f.write(texto)
    print("Listo. Corazón de contorno rojo permanente y títulos pegados a la barra.")


if __name__ == "__main__":
    main()
