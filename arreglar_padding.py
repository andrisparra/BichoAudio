# Corrige el error de compilación: 'padding' sin importar en ClipOverlay.kt (línea 71).
# Si el import ya existe, no hace nada. Si no encuentra el punto de inserción, no escribe nada.
import os
import shutil
import sys

RUTA = "app/src/main/java/com/parrasoftware/fidelidac/ui/songlist/ClipOverlay.kt"
IMPORT = "import androidx.compose.foundation.layout.padding\n"
ANCLA = "import kotlinx.coroutines.delay\n"


def main():
    if not os.path.exists(RUTA):
        sys.exit("No encuentro " + RUTA + ". ¿Estás en ~/BichoAudio?")
    with open(RUTA, encoding="utf-8") as f:
        texto = f.read()
    if IMPORT in texto:
        print("Ya está arreglado: el import de padding existe.")
        return
    if texto.count(ANCLA) != 1:
        sys.exit("No aplicado: no encuentro el punto de inserción. Nada fue modificado.")
    shutil.copy(RUTA, RUTA + ".respaldo_padding")
    with open(RUTA, "w", encoding="utf-8") as f:
        f.write(texto.replace(ANCLA, IMPORT + ANCLA))
    print("Listo. Import de padding agregado a ClipOverlay.kt.")


if __name__ == "__main__":
    main()
