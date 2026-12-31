package app.pokelauncher.android.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Escaneo e identificación de juegos. Port de pokedex/romscan.py (sin Switch ni .cia). */
public final class RomScanner {
    public static final String BACKUP_DIR = "PokeLauncher-copias";
    private static final Set<String> FILLER = new HashSet<>(Arrays.asList(
            "pokemon", "version", "edicion", "edition", "ed", "the", "and"));
    private static final Pattern BRACKETS = Pattern.compile("[\\(\\[\\{].*?[\\)\\]\\}]");

    private RomScanner() {}

    public static String platformOf(String fileName) {
        switch (extension(fileName)) {
            case ".gb": return "gb";
            case ".gbc": return "gbc";
            case ".gba": return "gba";
            case ".nds": return "nds";
            case ".3ds": case ".cci": case ".cxi": case ".3dsx": return "3ds";
            default: return null;
        }
    }

    public static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String stem(String name) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name : name.substring(0, dot);
    }

    public static List<String> normalize(String text) {
        text = BRACKETS.matcher(text).replaceAll(" ");
        text = Normalizer.normalize(text, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replace("'", "").replace("\u2019", "");
        List<String> out = new ArrayList<>();
        for (String t : text.split("[^a-z0-9]+"))
            if (!t.isEmpty() && !FILLER.contains(t)) out.add(t);
        return out;
    }

    public static Catalog.Entry matchByName(String stem, String platform) {
        List<String> tokens = normalize(stem);
        boolean gameboy = platform.equals("gb") || platform.equals("gbc");
        Catalog.Entry best = null;
        int bestWords = 0, bestLength = 0;
        for (Catalog.Entry e : Catalog.ALL) {
            boolean allowed = gameboy ? e.platform.equals("gb") || e.platform.equals("gbc")
                    : e.platform.equals(platform);
            if (!allowed) continue;
            for (String alias : e.aliases) {
                List<String> phrase = normalize(alias);
                if (phrase.isEmpty()) phrase = Arrays.asList(alias.trim().split("\\s+"));
                if (Collections.indexOfSubList(tokens, phrase) < 0) continue;
                if (phrase.size() > bestWords || (phrase.size() == bestWords && alias.length() > bestLength)) {
                    best = e; bestWords = phrase.size(); bestLength = alias.length();
                }
            }
        }
        return best;
    }

    private static byte[] read(Node file, long offset, int size) {
        try (InputStream in = file.open()) {
            long left = offset;
            while (left > 0) {
                long n = in.skip(left);
                if (n <= 0) {
                    if (in.read() < 0) return new byte[0];
                    n = 1;
                }
                left -= n;
            }
            byte[] buf = new byte[size];
            int got = 0;
            while (got < size) {
                int n = in.read(buf, got, size - got);
                if (n < 0) break;
                got += n;
            }
            return got == size ? buf : Arrays.copyOf(buf, got);
        } catch (IOException | SecurityException e) {
            return new byte[0];
        }
    }

    private static String ascii(byte[] data, boolean stopAtZero) {
        StringBuilder s = new StringBuilder();
        for (byte b : data) {
            if (stopAtZero && b == 0) break;
            if (b >= 0) s.append((char) b);
        }
        return s.toString();
    }

    private static String ncchTitleId(byte[] ncch) {
        if (ncch.length < 0x200 || !ascii(Arrays.copyOfRange(ncch, 0x100, 0x104), false).equals("NCCH"))
            return null;
        return String.format(Locale.ROOT, "%016X",
                ByteBuffer.wrap(ncch).order(ByteOrder.LITTLE_ENDIAN).getLong(0x118));
    }

    private static String title3ds(Node file) {
        byte[] head = read(file, 0, 0x200);
        if (head.length < 0x200) return null;
        if (!ascii(Arrays.copyOfRange(head, 0x100, 0x104), false).equals("NCSD")) return ncchTitleId(head);
        long offset = (ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).getInt(0x120) & 0xFFFFFFFFL) * 0x200;
        return ncchTitleId(read(file, offset, 0x200));
    }

    private static Catalog.Entry byTitleId(String titleId) {
        for (Catalog.Entry e : Catalog.ALL)
            if (Arrays.asList(e.titleIds).contains(titleId)) return e;
        return null;
    }

    private static Catalog.Entry byHeader(Node file, String platform) {
        String code;
        if (platform.equals("gb") || platform.equals("gbc"))
            code = ascii(read(file, 0x134, 16), true).trim();
        else if (platform.equals("gba"))
            code = ascii(read(file, 0xAC, 4), false);
        else
            code = ascii(read(file, 0x0C, 4), false);
        for (Catalog.Entry e : Catalog.ALL) {
            boolean same = platform.startsWith("gb") && !platform.equals("gba")
                    ? e.platform.equals("gb") || e.platform.equals("gbc") : e.platform.equals(platform);
            if (!same) continue;
            for (String h : e.header)
                if (code.startsWith(h)) return e;
        }
        return null;
    }

    public static Game identify(Node rom, Node folder) {
        String name = rom.name(), platform = platformOf(name);
        Catalog.Entry entry = null;
        String titleId = null;
        if (platform.equals("3ds")) {
            titleId = title3ds(rom);
            if (titleId != null) entry = byTitleId(titleId);
        } else {
            entry = byHeader(rom, platform);
        }
        if (entry == null) {
            entry = matchByName(stem(name), platform);
            if (entry != null && titleId == null && entry.titleIds.length > 0) titleId = entry.titleIds[0];
        }
        String title = entry != null ? entry.title
                : stem(name).replaceAll("[\\(\\[].*?[\\)\\]]", "").replace('_', ' ').trim();
        if (title.isEmpty()) title = stem(name);
        return new Game(makeId(name, platform), title, platform, titleId, entry, rom, folder, false);
    }

    public static String makeId(String fileName, String platform) {
        String slug = String.join("-", normalize(stem(fileName)));
        if (slug.isEmpty()) slug = "rom";
        if (slug.length() > 40) slug = slug.substring(0, 40);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1")
                    .digest(fileName.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return String.format(Locale.ROOT, "%s-%s-%02x%02x%02x", platform, slug,
                    hash[0] & 255, hash[1] & 255, hash[2] & 255);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** @param azahar carpeta de usuario de Azahar, o null. */
    public static List<Game> scan(Node roms, Node azahar) throws IOException {
        List<Game> games = new ArrayList<>();
        if (roms != null) scanFolder(roms, games, 0);
        if (azahar != null) {
            Set<String> have = new HashSet<>();
            for (Game g : games) if (g.titleId != null) have.add(g.titleId);
            for (Game g : installed(azahar)) if (have.add(g.titleId)) games.add(g);
        }
        games.sort(Comparator.<Game>comparingInt(g -> g.entry == null ? 99 : g.entry.gen)
                .thenComparingInt(g -> g.entry == null ? 99 : g.entry.order)
                .thenComparing(g -> g.title.toLowerCase(Locale.ROOT)));
        return games;
    }

    private static void scanFolder(Node dir, List<Game> out, int depth) throws IOException {
        for (Node n : dir.list()) {
            if (n.isDir()) {
                if (depth < 6 && !n.name().equals(BACKUP_DIR) && !n.name().startsWith("."))
                    scanFolder(n, out, depth + 1);
            } else if (platformOf(n.name()) != null) {
                out.add(identify(n, dir));
            }
        }
    }

    private static Node dig(Node from, String... names) throws IOException {
        for (String name : names) {
            if (from == null) return null;
            from = from.child(name);
        }
        return from;
    }

    private static List<Node> dirs(Node parent) throws IOException {
        List<Node> out = new ArrayList<>();
        if (parent != null) for (Node n : parent.list()) if (n.isDir()) out.add(n);
        return out;
    }

    /** Juegos instalados en Azahar desde un .cia. */
    private static List<Game> installed(Node azahar) throws IOException {
        List<Game> games = new ArrayList<>();
        for (Node id0 : dirs(dig(azahar, "sdmc", "Nintendo 3DS")))
            for (Node id1 : dirs(id0))
                for (Node title : dirs(dig(id1, "title", "00040000"))) {
                    Node content = title.child("content");
                    if (content == null) continue;
                    List<Node> apps = new ArrayList<>(content.list());
                    apps.sort(Comparator.comparing(Node::name));
                    for (Node app : apps) {
                        if (app.isDir() || !extension(app.name()).equals(".app")) continue;
                        String tid = ncchTitleId(read(app, 0, 0x200));
                        if (tid == null) continue;
                        Catalog.Entry e = byTitleId(tid);
                        games.add(new Game("3ds-instalado-" + tid.toLowerCase(Locale.ROOT),
                                e != null ? e.title : "Juego 3DS " + tid, "3ds", tid, e, app, content, true));
                        break;
                    }
                }
        return games;
    }
}
