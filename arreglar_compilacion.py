# Arregla el error de compilación en Ui.kt:
#  - el bloque "Portadas grandes" estaba insertado dos veces (ctxGrandes repetido)
#  - dentro del bloque se usaba `it` en vez de `id`
# Deja un solo bloque, correcto. Si no encuentra el punto de inserción, no escribe nada.
import re
import shutil
import sys

RUTA = "app/src/main/java/com/parraanimation/parraamp/Ui.kt"
MARCA = "    // Portadas grandes de ±6 canciones alrededor de la posición, en segundo plano\n"
ANCLA = "    // Entrar a búsqueda: el carrusel avanza una portada"

BLOQUE = (
    MARCA +
    "    val ctxGrandes = LocalContext.current\n"
    "    LaunchedEffect(round(carousel.pos).toInt(), covers.size) {\n"
    "        val uris = covers.mapNotNull { m ->\n"
    "            m.mediaId.toLongOrNull()?.let { id -> ContentUris.withAppendedId(audioCollection(), id) }\n"
    "        }\n"
    "        PortadasCache.precargarGrandes(ctxGrandes, uris, round(carousel.pos).toInt())\n"
    "    }\n\n"
)


def main():
    try:
        with open(RUTA, encoding="utf-8") as f:
            texto = f.read()
    except FileNotFoundError:
        sys.exit("No encuentro " + RUTA + ". ¿Estás en ~/BichoAudio?")

    # Quita todas las copias del bloque (correctas o no)
    patron = re.compile(re.escape(MARCA) + r".*?\n    \}\n\n", re.DOTALL)
    encontrados = len(patron.findall(texto))
    limpio = patron.sub("", texto)

    if limpio.count(ANCLA) != 1:
        sys.exit("No aplicado: no encuentro el punto de inserción. Nada fue modificado.")

    nuevo = limpio.replace(ANCLA, BLOQUE + ANCLA)
    shutil.copy(RUTA, RUTA + ".respaldo_arreglo")
    with open(RUTA, "w", encoding="utf-8") as f:
        f.write(nuevo)
    print("Listo. Copias encontradas: " + str(encontrados) + ". Ahora hay una sola, corregida.")


if __name__ == "__main__":
    main()
