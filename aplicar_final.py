# UN SOLO COMANDO: aplica todas las actualizaciones en el orden correcto.
# Es seguro repetirlo: lo que ya está aplicado se salta.
import aplicar_todo
import arreglar_compilacion
import aplicar_ajustes
import aplicar_titulos

for paso in (aplicar_todo, arreglar_compilacion, aplicar_ajustes, aplicar_titulos):
    paso.main()
print("TODO APLICADO. Ahora sube los cambios: git add app ; git commit -m 'Actualización completa' ; git push")
