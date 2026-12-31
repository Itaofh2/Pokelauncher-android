import app.pokelauncher.android.core.*;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.*;
import java.util.*;

/** Pruebas de la lógica sin Android (casos tomados de tests/test_core.py). Ejecuta: tests/run.sh */
public class CoreTest {
    static int checks;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    static File rom(File dir, String name, int size, int offset, byte[] data) throws IOException {
        byte[] all = new byte[size];
        System.arraycopy(data, 0, all, offset, data.length);
        File f = new File(dir, name);
        Files.write(f.toPath(), all);
        return f;
    }

    static File threeDs(File dir, String name, long programId) throws IOException {
        byte[] data = new byte[0x4200];
        System.arraycopy("NCSD".getBytes(), 0, data, 0x100, 4);
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x120, 0x4000 / 0x200);
        System.arraycopy("NCCH".getBytes(), 0, data, 0x4100, 4);
        b.putLong(0x4118, programId);
        File f = new File(dir, name);
        Files.write(f.toPath(), data);
        return f;
    }

    static File temp() throws IOException {
        return Files.createTempDirectory("pl").toFile();
    }

    static void put(File f, String text) throws IOException {
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), text);
    }

    static String get(File f) throws IOException {
        return Files.readString(f.toPath());
    }

    static List<Game> scan(File roms, File azahar) throws IOException {
        return RomScanner.scan(new FileNode(roms), azahar == null ? null : new FileNode(azahar));
    }

    static void detection() throws IOException {
        File d = temp();
        rom(d, "a.gb", 0x8000, 0x134, "POKEMON RED".getBytes());
        rom(d, "b.gbc", 0x8000, 0x134, "PM_CRYSTAL".getBytes());
        rom(d, "c.gba", 0x200, 0xAC, "BPES".getBytes());
        rom(d, "d.nds", 0x200, 0x0C, "IREO".getBytes());
        threeDs(d, "e.3ds", 0x0004000000055E00L);
        List<String> keys = new ArrayList<>();
        for (Game g : scan(d, null)) keys.add(g.entry.key);
        check(keys.equals(List.of("red", "crystal", "emerald", "black2", "y")), "detección " + keys);
        String[][] names = {
                {"Pokemon - Edicion Rojo Fuego (Spain)", "gba", "firered"}, {"Pokemon Rojo (S)", "gb", "red"},
                {"Pokémon Edición Negra 2 [España]", "nds", "black2"}, {"Pokemon - Black Version 2 (USA)", "nds", "black2"},
                {"Pokemon Ultra Sun", "3ds", "ultrasun"}, {"Pokemon Sol", "3ds", "sun"},
                {"Pokemon Rubi Omega", "3ds", "omegaruby"}, {"Pokemon Y", "3ds", "y"}, {"Pokemon HeartGold", "nds", "heartgold"}};
        for (String[] n : names) {
            Catalog.Entry e = RomScanner.matchByName(n[0], n[1]);
            check(e != null && e.key.equals(n[2]), "nombre " + n[0]);
        }
        check(RomScanner.matchByName("Mi Hack Raro", "gba") == null, "hack");
    }

    static void backups() throws IOException {
        File roms = temp();
        rom(roms, "Esmeralda.gba", 0x200, 0xAC, "BPES".getBytes());
        File sav = new File(roms, "Esmeralda.srm");
        put(sav, "partida-1");
        Game game = scan(roms, null).get(0);
        Saves saves = new Saves(new FileNode(roms), null, null, 3);
        Node first = saves.create(game, "antes", true);
        check(first != null, "primera copia");
        check(saves.create(game, "despues", true) == null, "sin cambios no duplica");
        put(sav, "partida-2");
        check(saves.create(game, "despues", true) != null, "segunda copia");
        check(saves.list(game).size() == 2, "dos copias");
        saves.restore(game, first);
        check(get(sav).equals("partida-1"), "restaurada");
        check(saves.list(game).get(0).reason.equals("pre-restaurar"), "copia previa");
        for (int i = 0; i < 5; i++) {
            put(sav, "p" + i);
            saves.create(game, "manual", true);
        }
        check(saves.list(game).size() == 3, "se guardan las 3 últimas");
        Node oldest = saves.list(game).get(2).file;
        put(sav, "actual");
        saves.restore(game, oldest);
        check(get(sav).equals("p2") && new File(oldest.path()).exists(), "restaurar la más antigua");
        check(scan(roms, null).size() == 1, "la carpeta de copias no sale como juego");
        check(Arrays.stream(roms.list()).noneMatch(n -> n.endsWith(".anterior") || n.endsWith(".restaurando")),
                "sin temporales");

        // copia dañada: la partida no se toca
        Node copy = saves.list(game).get(0).file;
        byte[] raw = Files.readAllBytes(new File(copy.path()).toPath());
        Files.write(new File(copy.path()).toPath(), Arrays.copyOf(raw, raw.length / 2));
        put(sav, "buena");
        boolean failed = false;
        try {
            saves.restore(game, copy);
        } catch (Saves.RestoreException e) {
            failed = true;
        }
        check(failed && get(sav).equals("buena"), "copia dañada");
    }

    static void retroArchFolder() throws IOException {
        File roms = temp(), retro = temp();
        rom(roms, "Esmeralda.gba", 0x200, 0xAC, "BPES".getBytes());
        File srm = new File(retro, "mGBA/Esmeralda.srm");
        put(srm, "A");
        Game game = scan(roms, null).get(0);
        Saves saves = new Saves(new FileNode(roms), null, new FileNode(retro), 20);
        Node copy = saves.create(game, "manual", true);
        put(srm, "B");
        saves.restore(game, copy);
        check(get(srm).equals("A") && !new File(roms, "Esmeralda.srm").exists(), "vuelve a RetroArch");
    }

    static void threeDsSaves() throws IOException {
        File roms = temp(), azahar = temp();
        threeDs(roms, "Pokemon X.3ds", 0x0004000000055D00L);
        String zero = "00000000000000000000000000000000";
        File data = new File(azahar, "sdmc/Nintendo 3DS/" + zero + "/" + zero + "/title/00040000/00055d00/data");
        put(new File(data, "00000001/main"), "A");
        Game game = scan(roms, azahar).get(0);
        Saves saves = new Saves(new FileNode(roms), new FileNode(azahar), null, 20);
        Node copy = saves.create(game, "manual", true);
        put(new File(data, "00000001/main"), "B");
        put(new File(data, "basura"), "?");
        saves.restore(game, copy);
        check(get(new File(data, "00000001/main")).equals("A") && !new File(data, "basura").exists(), "3DS");
        check(data.getParentFile().list().length == 1, "sin temporales 3DS");
    }

    static void installed() throws IOException {
        File azahar = temp();
        String zero = "00000000000000000000000000000000";
        File content = new File(azahar, "sdmc/Nintendo 3DS/" + zero + "/" + zero + "/title/00040000/00164800/content");
        content.mkdirs();
        byte[] app = new byte[0x200];
        System.arraycopy("NCCH".getBytes(), 0, app, 0x100, 4);
        ByteBuffer.wrap(app).order(ByteOrder.LITTLE_ENDIAN).putLong(0x118, 0x0004000000164800L);
        Files.write(new File(content, "00000000.app").toPath(), app);
        List<Game> games = scan(temp(), azahar);
        check(games.size() == 1 && games.get(0).installed && games.get(0).entry.key.equals("sun"), "instalado");
    }

    public static void main(String[] args) throws Exception {
        detection();
        backups();
        retroArchFolder();
        threeDsSaves();
        installed();
        System.out.println("OK: " + checks + " comprobaciones");
    }
}
