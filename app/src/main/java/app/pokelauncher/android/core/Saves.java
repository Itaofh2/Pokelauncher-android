package app.pokelauncher.android.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;

/**
 * Partidas y copias de seguridad. Port de pokedex/saves.py, con el mismo formato de .zip
 * para que las copias de la PC sirvan en el celular.
 */
public final class Saves {
    private static final Pattern SAVE_SUFFIX = Pattern.compile(
            "(sav|srm|rtc|dsv|ss\\d|ml\\d|state\\d*|state\\.auto)", Pattern.CASE_INSENSITIVE);
    private static final String ZERO_ID = "00000000000000000000000000000000";
    private static final int LIMIT = 128 << 20;

    /** Mensaje para enseñar tal cual al usuario. */
    public static final class RestoreException extends IOException {
        RestoreException(String message) { super(message); }
    }

    public static final class Backup {
        public final Node file;
        public final String created, reason;
        Backup(Node file, String created, String reason) {
            this.file = file; this.created = created; this.reason = reason;
        }
        public String label() {
            String r;
            switch (reason) {
                case "antes": r = "Antes de jugar"; break;
                case "despues": r = "Después de jugar"; break;
                case "pre-restaurar": r = "Antes de restaurar"; break;
                case "ruleta": r = "Antes de la ruleta"; break;
                case "pkhex": r = "Antes de PKHeX"; break;
                case "cierre": r = "Antes de forzar el cierre"; break;
                default: r = "Manual";
            }
            String d = created.length() >= 19 ? created.substring(8, 10) + "/" + created.substring(5, 7)
                    + "/" + created.substring(0, 4) + " " + created.substring(11, 19) : created;
            return d + " · " + r;
        }
    }

    /** Un archivo o carpeta que forma parte de la partida. */
    private static final class Item {
        final Node node;
        final String where;   // "rom", "retro", "retro/<carpeta>" o "azahar"
        Item(Node node, String where) { this.node = node; this.where = where; }
    }

    private final Node backupsRoot, azahar, retroSaves;
    private final int keep;

    /** @param backupsParent carpeta donde se crea PokeLauncher-copias. */
    public Saves(Node backupsParent, Node azahar, Node retroSaves, int keep) throws IOException {
        this.backupsRoot = dirIn(backupsParent, RomScanner.BACKUP_DIR);
        this.azahar = azahar;
        this.retroSaves = retroSaves;
        this.keep = Math.max(1, keep);
    }

    private static Node dirIn(Node parent, String name) throws IOException {
        Node dir = parent.child(name);
        return dir != null ? dir : parent.createDir(name);
    }

    // --- dónde está la partida ------------------------------------------------------------

    private static boolean belongs(String fileName, String romName) {
        String prefix = RomScanner.stem(romName) + ".";
        return !fileName.equals(romName) && fileName.startsWith(prefix)
                && SAVE_SUFFIX.matcher(fileName.substring(prefix.length())).matches();
    }

    private static void collect(Node dir, String where, String romName, List<Item> out) throws IOException {
        List<Node> found = new ArrayList<>();
        for (Node n : dir.list()) if (!n.isDir() && belongs(n.name(), romName)) found.add(n);
        found.sort(Comparator.comparing(Node::name));
        for (Node n : found) out.add(new Item(n, where));
    }

    private Node data3ds(Game game, boolean create) throws IOException {
        if (azahar == null || game.titleId == null) return null;
        String tid = game.titleId.toUpperCase(Locale.ROOT);
        Node dir = azahar;
        for (String name : new String[] {"sdmc", "Nintendo 3DS", ZERO_ID, ZERO_ID, "title",
                tid.substring(0, 8).toLowerCase(Locale.ROOT), tid.substring(8).toLowerCase(Locale.ROOT), "data"}) {
            Node next = dir.child(name);
            if (next == null) {
                if (!create) return null;
                next = dir.createDir(name);
            }
            dir = next;
        }
        return dir;
    }

    private List<Item> items(Game game) throws IOException {
        List<Item> out = new ArrayList<>();
        if (game.platform.equals("3ds")) {
            Node data = data3ds(game, false);
            if (data != null) out.add(new Item(data, "azahar"));
            return out;
        }
        collect(game.folder, "rom", game.rom.name(), out);
        if (retroSaves != null && game.isGameBoy()) {
            collect(retroSaves, "retro", game.rom.name(), out);
            for (Node sub : retroSaves.list())
                if (sub.isDir()) collect(sub, "retro/" + sub.name(), game.rom.name(), out);
        }
        return out;
    }

    public boolean hasSave(Game game) throws IOException {
        for (Item item : items(game)) if (!files(item.node, "").isEmpty()) return true;
        return false;
    }

    /** Archivos de un nodo, con su ruta relativa, en orden estable. */
    private static List<Map.Entry<String, Node>> files(Node node, String prefix) throws IOException {
        List<Map.Entry<String, Node>> out = new ArrayList<>();
        if (!node.isDir()) {
            out.add(new AbstractMap.SimpleEntry<>(node.name(), node));
            return out;
        }
        List<Node> children = new ArrayList<>(node.list());
        children.sort(Comparator.comparing(Node::name));
        for (Node c : children) {
            if (c.isDir()) out.addAll(files(c, prefix + c.name() + "/"));
            else out.add(new AbstractMap.SimpleEntry<>(prefix + c.name(), c));
        }
        return out;
    }

    private static byte[] bytes(InputStream in, int[] total) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) {
            total[0] += n;
            if (total[0] > LIMIT) throw new IOException("La partida es demasiado grande para copiarla");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] data) {
        StringBuilder s = new StringBuilder();
        for (byte b : data) s.append(String.format("%02x", b & 255));
        return s.toString();
    }

    // --- copias ----------------------------------------------------------------------------

    public List<Backup> list(Game game) throws IOException {
        List<Backup> out = new ArrayList<>();
        Node folder = backupsRoot.child(game.id);
        if (folder == null) return out;
        for (Node zip : folder.list()) {
            if (!zip.name().endsWith(".zip")) continue;
            Map<?, ?> meta = manifest(zip);
            if (meta != null && meta.get("created") instanceof String) {
                Object reason = meta.get("reason");
                out.add(new Backup(zip, (String) meta.get("created"),
                        reason instanceof String ? (String) reason : "manual"));
            }
        }
        out.sort((a, b) -> b.created.compareTo(a.created));
        return out;
    }

    /** El manifest va primero en el .zip: no hace falta leer el resto. */
    private static Map<?, ?> manifest(Node zip) {
        try (ZipInputStream in = new ZipInputStream(zip.open())) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                if (e.getName().equals("manifest.json"))
                    return (Map<?, ?>) Json.parse(new String(bytes(in, new int[1]), StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
        return null;
    }

    /** Devuelve null si no hay partida o si es igual a la última copia. */
    public Node create(Game game, String reason, boolean skipIfUnchanged) throws IOException {
        return create(game, reason, skipIfUnchanged, null);
    }

    private Node create(Game game, String reason, boolean skipIfUnchanged, String protect) throws IOException {
        List<Item> items = items(game);
        items.removeIf(item -> {
            try {
                return files(item.node, "").isEmpty();
            } catch (IOException e) {
                return false;
            }
        });
        if (items.isEmpty()) return null;

        MessageDigest digest = sha256();
        Map<String, byte[]> data = new LinkedHashMap<>();
        StringBuilder entries = new StringBuilder();
        int[] total = new int[1];
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            for (Map.Entry<String, Node> f : files(item.node, "")) {
                byte[] content;
                try (InputStream in = f.getValue().open()) {
                    content = bytes(in, total);
                }
                digest.update((i + "/" + f.getKey()).getBytes(StandardCharsets.UTF_8));
                digest.update(content);
                data.put("files/" + i + "/" + f.getKey(), content);
            }
            String path = item.node.path() != null ? item.node.path() : item.node.name();
            entries.append(i > 0 ? "," : "").append("{\"index\":").append(i)
                    .append(",\"type\":\"").append(item.node.isDir() ? "dir" : "file")
                    .append("\",\"path\":").append(Json.quote(path))
                    .append(",\"where\":").append(Json.quote(item.where)).append('}');
        }
        String fingerprint = hex(digest.digest());
        if (skipIfUnchanged) {
            List<Backup> old = list(game);
            if (!old.isEmpty()) {
                Map<?, ?> meta = manifest(old.get(0).file);
                if (meta != null && fingerprint.equals(meta.get("fingerprint"))) return null;
            }
        }

        Date now = new Date();
        String created = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.ROOT).format(now);
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(now);
        String manifest = "{\"game_id\":" + Json.quote(game.id) + ",\"title\":" + Json.quote(game.title)
                + ",\"created\":\"" + created + "\",\"reason\":" + Json.quote(reason)
                + ",\"fingerprint\":\"" + fingerprint + "\",\"entries\":[" + entries + "]}";

        Node folder = dirIn(backupsRoot, game.id);
        String name = stamp + "-" + reason + ".zip";
        for (int n = 2; folder.child(name) != null; n++) name = stamp + "-" + n + "-" + reason + ".zip";
        Node target = folder.createFile(name);
        try (ZipOutputStream out = new ZipOutputStream(target.write())) {
            out.putNextEntry(new ZipEntry("manifest.json"));
            out.write(manifest.getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> f : data.entrySet()) {
                out.putNextEntry(new ZipEntry(f.getKey()));
                out.write(f.getValue());
            }
        } catch (IOException e) {
            target.delete();
            throw e;
        }
        List<Backup> all = list(game);
        for (int i = keep; i < all.size(); i++)
            if (!all.get(i).file.name().equals(protect)) all.get(i).file.delete();
        return target;
    }

    // --- restaurar -------------------------------------------------------------------------

    private static final String DAMAGED = "Esta copia está dañada y no se puede usar. Prueba con otra de la lista.";

    private static final class Saved {
        boolean dir;
        String path, where;
        final Map<String, byte[]> files = new LinkedHashMap<>();
    }

    /** Lee la copia entera y la comprueba antes de tocar nada. */
    private static List<Saved> open(Node zip) throws IOException {
        Map<Integer, Saved> byIndex = new LinkedHashMap<>();
        MessageDigest digest = sha256();
        Object fingerprint = null;
        int[] total = new int[1];
        try (ZipInputStream in = new ZipInputStream(zip.open())) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                byte[] content = bytes(in, total);
                if (e.getName().equals("manifest.json")) {
                    Map<?, ?> meta = (Map<?, ?>) Json.parse(new String(content, StandardCharsets.UTF_8));
                    fingerprint = meta.get("fingerprint");
                    for (Object o : (List<?>) meta.get("entries")) {
                        Map<?, ?> m = (Map<?, ?>) o;
                        Saved s = new Saved();
                        s.dir = "dir".equals(m.get("type"));
                        s.path = (String) m.get("path");
                        s.where = (String) m.get("where");
                        byIndex.put(((Double) m.get("index")).intValue(), s);
                    }
                } else if (e.getName().startsWith("files/") && !e.getName().endsWith("/")) {
                    String[] parts = e.getName().split("/", 3);
                    Saved s = parts.length == 3 ? byIndex.get(Integer.parseInt(parts[1])) : null;
                    if (s == null || !safe(parts[2])) throw new RestoreException(DAMAGED);
                    s.files.put(parts[2], content);
                    digest.update((parts[1] + "/" + parts[2]).getBytes(StandardCharsets.UTF_8));
                    digest.update(content);
                }
            }
        } catch (ZipException | EOFException | RuntimeException e) {
            throw new RestoreException(DAMAGED);
        }
        if (byIndex.isEmpty()) throw new RestoreException(DAMAGED);
        for (Saved s : byIndex.values())
            if (s.path == null || s.files.isEmpty() || (!s.dir && s.files.size() != 1))
                throw new RestoreException(DAMAGED);
        if (fingerprint != null && !fingerprint.equals(hex(digest.digest())))
            throw new RestoreException(DAMAGED);
        return new ArrayList<>(byIndex.values());
    }

    private static boolean safe(String relative) {
        for (String part : relative.split("/", -1))
            if (part.isEmpty() || part.equals(".") || part.equals("..") || part.contains("\\")) return false;
        return true;
    }

    private static final class Target {
        final Node dir;
        final String name;
        final Saved saved;
        Node fresh, old;
        Target(Node dir, String name, Saved saved) { this.dir = dir; this.name = name; this.saved = saved; }
    }

    /** Dónde va hoy este archivo o carpeta de la copia. */
    private Target destination(Saved s, Game game) throws IOException {
        if (s.dir) {
            Node data = game.platform.equals("3ds") ? data3ds(game, true) : null;
            if (data == null)
                throw new RestoreException("No sé dónde guarda este juego. Elige la carpeta de Azahar en Carpetas.");
            // La carpeta que contiene "data"
            String tid = game.titleId.toLowerCase(Locale.ROOT);
            Node parent = azahar;
            for (String n : new String[] {"sdmc", "Nintendo 3DS", ZERO_ID, ZERO_ID, "title",
                    tid.substring(0, 8), tid.substring(8)}) parent = parent.child(n);
            return new Target(parent, "data", s);
        }
        if (game.platform.equals("3ds")) throw new RestoreException(DAMAGED);
        String[] parts = s.path.split("[\\\\/]");
        String name = parts[parts.length - 1];
        String stem = RomScanner.stem(game.rom.name());
        if (!name.startsWith(stem + ".")) name = stem + RomScanner.extension(name);
        if (!belongs(name, game.rom.name())) throw new RestoreException(DAMAGED);

        if (s.where != null) {
            if (s.where.equals("rom")) return new Target(game.folder, name, s);
            if (retroSaves == null)
                throw new RestoreException("Esta copia es de la carpeta de partidas de RetroArch. Elígela en Carpetas.");
            if (s.where.startsWith("retro/")) {
                String sub = s.where.substring(6);
                if (!safe(sub)) throw new RestoreException(DAMAGED);
                return new Target(dirIn(retroSaves, sub), name, s);
            }
            return new Target(retroSaves, name, s);
        }

        // Copia hecha en la PC: mGBA usa .sav y RetroArch usa .srm
        List<Item> now = items(game);
        boolean battery = game.isGameBoy() && (name.endsWith(".sav") || name.endsWith(".srm"));
        String other = battery ? stem + ".srm" : name;
        Item match = null;
        for (Item item : now)
            if (item.node.name().equals(other)) match = item;       // la de RetroArch va al final y manda
        if (match == null)
            for (Item item : now) if (item.node.name().equals(name)) match = item;
        if (match != null) {
            Node dir = game.folder;
            if (match.where.equals("retro")) dir = retroSaves;
            else if (match.where.startsWith("retro/")) dir = retroSaves.child(match.where.substring(6));
            return new Target(dir, match.node.name(), s);
        }
        if (battery && retroSaves != null) {
            Node core = retroSaves.child("mGBA");
            return new Target(core != null ? core : retroSaves, stem + ".srm", s);
        }
        return new Target(game.folder, battery ? stem + ".srm" : name, s);
    }

    private static void deleteQuietly(Node node) {
        try {
            if (node != null) node.delete();
        } catch (IOException ignored) {
            // se queda el temporal
        }
    }

    private static void writeFile(Node dir, String relative, byte[] content) throws IOException {
        String[] parts = relative.split("/");
        for (int i = 0; i < parts.length - 1; i++) dir = dirIn(dir, parts[i]);
        try (OutputStream out = dir.createFile(parts[parts.length - 1]).write()) {
            out.write(content);
        }
    }

    /**
     * Restaura una copia. Antes guarda el estado actual. La partida no se toca hasta tener
     * todo escrito aparte; si algo falla al cambiarlo, se deja como estaba.
     */
    public void restore(Game game, Node backup) throws IOException {
        List<Saved> saved = open(backup);
        List<Target> targets = new ArrayList<>();
        for (Saved s : saved) {
            Target t = destination(s, game);
            for (Target o : targets)
                if (o.name.equals(t.name) && o.dir.path() != null && o.dir.path().equals(t.dir.path()))
                    t = null;                       // dos entradas al mismo sitio: vale la primera
            if (t == null) continue;
            targets.add(t);
        }
        create(game, "pre-restaurar", false, backup.name());
        try {
            for (Target t : targets) {
                String tmp = t.name + ".restaurando";
                deleteQuietly(t.dir.child(tmp));
                if (t.saved.dir) {
                    t.fresh = t.dir.createDir(tmp);
                    for (Map.Entry<String, byte[]> f : t.saved.files.entrySet())
                        writeFile(t.fresh, f.getKey(), f.getValue());
                } else {
                    t.fresh = t.dir.createFile(tmp);
                    try (OutputStream out = t.fresh.write()) {
                        out.write(t.saved.files.values().iterator().next());
                    }
                }
            }
            for (Target t : targets) {
                Node current = t.dir.child(t.name);
                deleteQuietly(t.dir.child(t.name + ".anterior"));
                if (current != null) t.old = current.rename(t.name + ".anterior");
                t.fresh = t.fresh.rename(t.name);
            }
        } catch (IOException | RuntimeException e) {
            for (Target t : targets) {
                if (t.fresh != null) deleteQuietly(t.fresh);
                if (t.old != null) {
                    try {
                        t.old.rename(t.name);
                    } catch (IOException ignored) {
                        // queda como .anterior y en la copia "Antes de restaurar"
                    }
                }
            }
            throw e;
        }
        for (Target t : targets) deleteQuietly(t.old);
    }
}
