# PokeLauncher para Android (port no oficial)

Primera versión para Android de [PokeLauncher](https://github.com/vprxject/pokelauncher),
de V Project. Licencia GPL-3.0, igual que el original.

**Compila en GitHub, pero todavía no se ha probado en un celular.** Solo la lógica de juegos y copias
tiene pruebas (`sh tests/run.sh`).

## Qué hace

- Biblioteca de tus juegos de GB, GBC, GBA, DS y 3DS, con buscador.
- Abre cada juego en RetroArch (mGBA), melonDS o Azahar.
- Copia la partida antes y después de jugar, y permite restaurar. Guarda 20 por juego.

No incluye: ruleta, randomizer, PKHeX, auto locke, sala online ni Switch.
Los .cia solo aparecen si ya están instalados en Azahar.

## Sacar el APK

- **GitHub:** sube el proyecto a un repositorio (con la carpeta `.github`). En la pestaña
  *Actions*, abre la ejecución y descarga `PokeLauncher-apk`.
- **Android Studio:** abre la carpeta y usa *Build > Build APK(s)*.

## Preparar el celular (una vez)

1. Junta tus juegos en una carpeta (no la raíz ni Descargas, Android no deja elegirlas)
   y elígela en *Carpetas > Juegos*.
2. **GB/GBC/GBA:** instala RetroArch (el de retroarch.com), descarga el núcleo mGBA y dale
   permiso de archivos. Para las copias haz una de estas dos cosas: elige su carpeta de
   partidas (normalmente `RetroArch/saves`) en *Carpetas*, o activa en RetroArch, en los
   ajustes de guardado, que las partidas se escriban en la carpeta del juego.
3. **DS:** en melonDS añade **la misma carpeta de juegos**. Si no, melonDS guarda la partida
   en su carpeta privada y no se puede copiar.
4. **3DS:** abre Azahar, termina su configuración y elige su carpeta en
   *Carpetas > Azahar*.

## Extras

- Portadas propias: crea la carpeta `covers` dentro de la de juegos, con imágenes `.png`
  o `.jpg` llamadas como la clave del juego en `Catalog.java` (por ejemplo `emerald.png`).
- Copias de la PC: copia la carpeta de copias de ese juego dentro de `PokeLauncher-copias`,
  sin cambiarle el nombre. Se reconoce si el archivo del juego se llama igual en la PC y
  en el celular.
