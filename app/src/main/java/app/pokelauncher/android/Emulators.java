package app.pokelauncher.android;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;

import app.pokelauncher.android.core.Game;

/** Cómo se le pasa un juego a cada emulador de Android. */
final class Emulators {
    // Si añades un paquete aquí, añádelo también en <queries> del AndroidManifest.
    private static final String[] RETROARCH = {"com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32"};
    private static final String[] MELONDS = {"me.magnum.melonds", "me.magnum.melonds.nightly"};
    private static final String[] AZAHAR = {"org.azahar_emu.azahar", "io.github.lime3ds.android"};

    private Emulators() {}

    private static String installed(Activity activity, String[] packages) {
        for (String name : packages) {
            try {
                activity.getPackageManager().getPackageInfo(name, 0);
                return name;
            } catch (PackageManager.NameNotFoundException ignored) {
                // se prueba el siguiente
            }
        }
        return null;
    }

    /** Devuelve null si se abrió, o qué ha fallado. */
    static String launch(Activity activity, Game game) {
        SafNode rom = (SafNode) game.rom;
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String emulator, pkg;
        if (game.isGameBoy()) {
            emulator = "RetroArch";
            pkg = installed(activity, RETROARCH);
            if (pkg != null) {
                String path = rom.path();
                if (path == null) return "RetroArch necesita que los juegos estén en la memoria del celular o en la SD.";
                intent.setClassName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture");
                intent.putExtra("ROM", path);
                intent.putExtra("LIBRETRO", "/data/data/" + pkg + "/cores/mgba_libretro_android.so");
                intent.putExtra("CONFIGFILE", Environment.getExternalStorageDirectory().getPath()
                        + "/Android/data/" + pkg + "/files/retroarch.cfg");
            }
        } else if (game.platform.equals("nds")) {
            emulator = "melonDS";
            pkg = installed(activity, MELONDS);
            if (pkg != null) {
                intent.setClassName(pkg, "me.magnum.melonds.ui.emulator.EmulatorActivity");
                intent.setAction(pkg + ".LAUNCH_ROM");
                intent.setData(rom.uri());
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            }
        } else {
            emulator = "Azahar";
            pkg = installed(activity, AZAHAR);
            if (pkg != null) {
                intent.setClassName(pkg, "org.citra.citra_emu.activities.EmulationActivity");
                intent.setData(rom.uri());
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        }
        if (pkg == null) return "No encuentro " + emulator + ". Instálalo y ábrelo una vez.";
        try {
            activity.startActivity(intent);
            return null;
        } catch (ActivityNotFoundException | SecurityException e) {
            return "No pude abrir " + emulator + ": " + e.getMessage();
        }
    }

    /** Para usar otro emulador: el sistema enseña las apps que abren el archivo. */
    static String openWith(Activity activity, Game game) {
        Uri uri = ((SafNode) game.rom).uri();
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/octet-stream");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(Intent.createChooser(intent, game.title));
            return null;
        } catch (ActivityNotFoundException | SecurityException e) {
            return "No hay ninguna app que abra este archivo.";
        }
    }
}
