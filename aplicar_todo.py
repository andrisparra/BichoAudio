# Aplica TODAS las actualizaciones en orden:
#   1) Precarga de portadas   2) Deslizador de voz (v2)   3) Quitar logos de títulos (v3)
#   4) Logo CD en portada + deslizador en carrusel clásico (v4)
# Es seguro re-ejecutarlo: lo que ya estaba aplicado se salta.
# Si algún fragmento no coincide, NO escribe nada.
import os
import shutil
import sys

BASE = "app/src/main/java/com/parraanimation/parraamp/"
UI = BASE + "Ui.kt"
HIRES = BASE + "HiResCorner.kt"

# Cada cambio: (viejo, nuevo). Un cambio se considera aplicado si "nuevo" ya existe.
CAMBIOS_UI = [
    # ---- 1) Precarga de portadas ----
    ("private fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {",
     "internal fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {"),
    ("private val artCache = object",
     "internal val artCache = object"),
    ("internal val coverGate = Semaphore(3)",
     "internal val coverGate = Semaphore(4)"),
    ('return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") }, uri, px) {',
     'return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") ?: PortadasCache.miniEnMemoria(it) }, uri, px) {'),
    ("if (d > 0) delay(90L * d) // las portadas de atrás esperan un poco: la de adelante carga primero",
     "// sin espera fija: la cola de carga ya ordena las portadas"),
    ("        // Carrusel de portadas: la de adelante es la que suena",
     "        // Miniaturas de todas las canciones, en segundo plano\n"
     "        val ctxMini = LocalContext.current\n"
     "        LaunchedEffect(covers) {\n"
     "            val pares = covers.mapNotNull { m ->\n"
     "                m.mediaId.toLongOrNull()?.let { id -> id to ContentUris.withAppendedId(audioCollection(), id) }\n"
     "            }\n"
     "            PortadasCache.precargarMinis(ctxMini, pares, round(carousel.pos).toInt())\n"
     "        }\n"
     "        // Carrusel de portadas: la de adelante es la que suena"),
    ("    // Entrar a búsqueda: el carrusel avanza una portada",
     "    // Portadas grandes de ±6 canciones alrededor de la posición, en segundo plano\n"
     "    val ctxGrandes = LocalContext.current\n"
     "    LaunchedEffect(round(carousel.pos).toInt(), covers.size) {\n"
     "        val uris = covers.mapNotNull { m ->\n"
     "            m.mediaId.toLongOrNull()?.let { id -> ContentUris.withAppendedId(audioCollection(), it) }\n"
     "        }\n"
     "        PortadasCache.precargarGrandes(ctxGrandes, uris, round(carousel.pos).toInt())\n"
     "    }\n\n"
     "    // Entrar a búsqueda: el carrusel avanza una portada"),

    # ---- 2) Deslizador de voz (v2): badge Hi-Res y deslizador bajo el corazón ----
    ('scope, "", Modifier.fillMaxSize()',
     'scope, badgeId, Modifier.fillMaxSize()'),
    ("        // Me gusta: corazón de ondas.",
     "        // Deslizador de voz, debajo del corazón\n"
     "        VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 4.dp))\n"
     "        // Me gusta: corazón de ondas."),

    # ---- 4) Logo CD en portada + deslizador en clásico (v4) ----
    ("    var shownCdFor by remember { mutableStateOf(\"\") }",
     "    var cdBadgeFor by remember { mutableStateOf(\"\") }\n"
     "    var shownCdFor by remember { mutableStateOf(\"\") }"),
    ("        cdOverlay = false\n        cdAppear.snapTo(0f)",
     "        cdOverlay = false\n        cdBadgeFor = \"\"\n        cdAppear.snapTo(0f)"),
    ("        cdOverlay = false\n        blurOn = false",
     "        cdOverlay = false\n        cdBadgeFor = mediaId\n        blurOn = false"),
    ("scope, badgeId, Modifier.fillMaxSize(), inputOn = !vizHero)",
     "scope, badgeId, Modifier.fillMaxSize(), inputOn = !vizHero, cdBadgeId = cdBadgeFor)\n"
     "            if (flatT.value < 0.5f) VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp))"),
    ("    inputOn: Boolean = true\n) {",
     "    inputOn: Boolean = true,\n    cdBadgeId: String = \"\"\n) {"),
    ("StackCover(item, i, carousel, pauseScale, flatT, playing, badgeId)",
     "StackCover(item, i, carousel, pauseScale, flatT, playing, badgeId, cdBadgeId)"),
    ("    playing: Boolean,\n    badgeId: String\n) {",
     "    playing: Boolean,\n    badgeId: String,\n    cdBadgeId: String\n) {"),
    ("            CoverHiResBadge(visible = item.mediaId == badgeId)",
     "            CoverHiResBadge(visible = item.mediaId == badgeId)\n"
     "            CoverHiResBadge(visible = item.mediaId == cdBadgeId, cd = true)"),
]

# ---- 3) Quitar logos Hi-Res y CD de la fila de títulos (v3): se borra el bloque ----
BLOQUE_LOGOS = '''        // Logo Hi-Res: a la derecha de los títulos, solo en canciones Hi-Res
        AnimatedVisibility(
            visible = hiRes,
            modifier = Modifier.align(Alignment.BottomEnd),
            enter = fadeIn(tween(500, delayMillis = 200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(500, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(250))
        ) {
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
            )
        }
        // Logo CD QUALITY: misma posición que el Hi-Res, para canciones de 16 bits
        AnimatedVisibility(
            visible = cd && !hiRes,
            modifier = Modifier.align(Alignment.BottomEnd),
            enter = fadeIn(tween(500, delayMillis = 200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(500, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(250))
        ) {
            Image(
                painter = painterResource(R.drawable.cd_quality_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(56.dp)
            )
        }
'''

CAMBIOS_HIRES = [
    ("fun BoxWithConstraintsScope.CoverHiResBadge(visible: Boolean) {",
     "fun BoxWithConstraintsScope.CoverHiResBadge(visible: Boolean, cd: Boolean = false) {"),
    ("painter = painterResource(R.drawable.hires_audio),",
     "painter = painterResource(if (cd) R.drawable.cd_quality_logo else R.drawable.hires_audio),"),
]


def aplicar(texto, cambios, nombre):
    for viejo, nuevo in cambios:
        if nuevo and nuevo in texto:
            continue  # ya aplicado
        veces = texto.count(viejo)
        if veces == 1:
            texto = texto.replace(viejo, nuevo)
        elif veces == 0 and not nuevo:
            continue
        else:
            sys.exit("No aplicado en " + nombre + ": el fragmento aparece " + str(veces) +
                     " veces (debe ser 1). Nada fue modificado.\n>>> " + viejo[:90])
    return texto


def quitar_logos(texto):
    if BLOQUE_LOGOS not in texto:
        if "visible = cd && !hiRes" in texto:
            sys.exit("No aplicado: el bloque de logos cambió. Nada fue modificado.")
        return texto  # ya quitado
    if texto.count(BLOQUE_LOGOS) != 1:
        sys.exit("No aplicado: el bloque de logos aparece más de una vez. Nada fue modificado.")
    return texto.replace(BLOQUE_LOGOS, "")


def main():
    for ruta in (UI, HIRES, "VoiceSlider.kt", "PortadasCache.kt", "icono_voz.png"):
        if not os.path.exists(ruta) and not os.path.exists(os.path.join(os.getcwd(), os.path.basename(ruta))):
            sys.exit("No encuentro " + ruta + ". ¿Estás en ~/BichoAudio con el ZIP descomprimido?")
    if not os.path.exists(UI):
        sys.exit("No encuentro " + UI + ". ¿Estás en ~/BichoAudio?")

    with open(UI, encoding="utf-8") as f:
        ui = f.read()
    with open(HIRES, encoding="utf-8") as f:
        hires = f.read()

    nuevo_ui = quitar_logos(aplicar(ui, CAMBIOS_UI, "Ui.kt"))
    nuevo_hires = aplicar(hires, CAMBIOS_HIRES, "HiResCorner.kt")

    if nuevo_ui != ui and not os.path.exists(UI + ".respaldo_todo"):
        shutil.copy(UI, UI + ".respaldo_todo")
    if nuevo_hires != hires and not os.path.exists(HIRES + ".respaldo_todo"):
        shutil.copy(HIRES, HIRES + ".respaldo_todo")

    with open(UI, "w", encoding="utf-8") as f:
        f.write(nuevo_ui)
    with open(HIRES, "w", encoding="utf-8") as f:
        f.write(nuevo_hires)

    shutil.copy("PortadasCache.kt", BASE + "PortadasCache.kt")
    shutil.copy("VoiceSlider.kt", BASE + "VoiceSlider.kt")
    os.makedirs("app/src/main/res/drawable-nodpi", exist_ok=True)
    shutil.copy("icono_voz.png", "app/src/main/res/drawable-nodpi/icono_voz.png")
    print("Listo. Todas las actualizaciones están aplicadas.")


if __name__ == "__main__":
    main()
