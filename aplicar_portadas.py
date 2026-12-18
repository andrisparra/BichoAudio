# Aplica los cambios de precarga de portadas a Ui.kt.
# Si alguna parte no se encuentra exactamente una vez, NO escribe nada.
import os
import shutil
import sys

RUTA = "app/src/main/java/com/parraanimation/parraamp/Ui.kt"
ORIGEN = "PortadasCache.kt"
DESTINO = "app/src/main/java/com/parraanimation/parraamp/PortadasCache.kt"

CAMBIOS = [
    (
        "private fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {",
        "internal fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {",
    ),
    (
        "private val artCache = object",
        "internal val artCache = object",
    ),
    (
        "internal val coverGate = Semaphore(3)",
        "internal val coverGate = Semaphore(4)",
    ),
    (
        'return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") }, uri, px) {',
        'return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") ?: PortadasCache.miniEnMemoria(it) }, uri, px) {',
    ),
    (
        "if (d > 0) delay(90L * d) // las portadas de atrás esperan un poco: la de adelante carga primero",
        "// sin espera fija: la cola de carga ya ordena las portadas",
    ),
    (
        "        // Carrusel de portadas: la de adelante es la que suena",
        "        // Miniaturas de todas las canciones, en segundo plano\n"
        "        val ctxMini = LocalContext.current\n"
        "        LaunchedEffect(covers) {\n"
        "            val pares = covers.mapNotNull { m ->\n"
        "                m.mediaId.toLongOrNull()?.let { id -> id to ContentUris.withAppendedId(audioCollection(), id) }\n"
        "            }\n"
        "            PortadasCache.precargarMinis(ctxMini, pares, round(carousel.pos).toInt())\n"
        "        }\n"
        "        // Carrusel de portadas: la de adelante es la que suena",
    ),
    (
        "    // Entrar a búsqueda: el carrusel avanza una portada",
        "    // Portadas grandes de ±6 canciones alrededor de la posición, en segundo plano\n"
        "    val ctxGrandes = LocalContext.current\n"
        "    LaunchedEffect(round(carousel.pos).toInt(), covers.size) {\n"
        "        val uris = covers.mapNotNull { m ->\n"
        "            m.mediaId.toLongOrNull()?.let { id -> ContentUris.withAppendedId(audioCollection(), id) }\n"
        "        }\n"
        "        PortadasCache.precargarGrandes(ctxGrandes, uris, round(carousel.pos).toInt())\n"
        "    }\n\n"
        "    // Entrar a búsqueda: el carrusel avanza una portada",
    ),
]


def main():
    if not os.path.exists(RUTA):
        sys.exit("No encuentro " + RUTA + ". ¿Estás dentro de ~/BichoAudio?")
    if not os.path.exists(ORIGEN):
        sys.exit("No encuentro " + ORIGEN + " junto a este script.")

    with open(RUTA, encoding="utf-8") as f:
        texto = f.read()

    for viejo, nuevo in CAMBIOS:
        veces = texto.count(viejo)
        if veces != 1:
            sys.exit("Cambio no aplicado: el texto aparece " + str(veces) +
                     " veces (debe aparecer 1). Nada fue modificado.\n>>> " + viejo[:80])
        texto = texto.replace(viejo, nuevo)

    shutil.copy(RUTA, RUTA + ".respaldo_portadas")
    with open(RUTA, "w", encoding="utf-8") as f:
        f.write(texto)
    shutil.copy(ORIGEN, DESTINO)
    print("Listo. Cambios aplicados a Ui.kt y PortadasCache.kt copiado.")
    print("Respaldo: " + RUTA + ".respaldo_portadas")


if __name__ == "__main__":
    main()
