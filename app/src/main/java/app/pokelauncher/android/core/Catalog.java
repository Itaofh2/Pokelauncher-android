package app.pokelauncher.android.core;

import java.util.Arrays;
import java.util.List;

/** Los juegos principales. Generado a partir de pokedex/catalog.py de PokeLauncher. */
public final class Catalog {
    public static final class Entry {
        public final String key, title, shortName, platform;
        public final int gen, order, color1, color2;
        public final String[] aliases, header, titleIds;
        Entry(String key, String title, String shortName, String platform, int gen, int order,
              int color1, int color2, String[] aliases, String[] header, String[] titleIds) {
            this.key = key; this.title = title; this.shortName = shortName; this.platform = platform;
            this.gen = gen; this.order = order; this.color1 = color1; this.color2 = color2;
            this.aliases = aliases; this.header = header; this.titleIds = titleIds;
        }
    }

    private static String[] a(String... values) { return values; }

    private static Entry e(String key, String title, String shortName, String platform, int gen, int order,
                           int color1, int color2, String[] aliases, String[] header, String[] titleIds) {
        return new Entry(key, title, shortName, platform, gen, order, color1, color2, aliases, header, titleIds);
    }

    public static final List<Entry> ALL = Arrays.asList(
        e("red", "Pokémon Edición Roja", "ROJA", "gb", 1, 1, 0xFFE53935, 0xFF7F0000,
                a("roja", "rojo", "red"), a("POKEMON RED"), a()),
        e("blue", "Pokémon Edición Azul", "AZUL", "gb", 1, 2, 0xFF1E63D6, 0xFF0A2A6B,
                a("azul", "blue"), a("POKEMON BLUE"), a()),
        e("yellow", "Pokémon Edición Amarilla", "AMARILLA", "gb", 1, 3, 0xFFFFD21F, 0xFFC79100,
                a("amarilla", "amarillo", "yellow"), a("POKEMON YELLOW"), a()),
        e("gold", "Pokémon Edición Oro", "ORO", "gbc", 2, 1, 0xFFD9A520, 0xFF6E4F00,
                a("oro", "gold"), a("POKEMON_GLD"), a()),
        e("silver", "Pokémon Edición Plata", "PLATA", "gbc", 2, 2, 0xFFB8C2CC, 0xFF5A6470,
                a("plata", "silver"), a("POKEMON_SLV"), a()),
        e("crystal", "Pokémon Edición Cristal", "CRISTAL", "gbc", 2, 3, 0xFF4FC3F7, 0xFF01579B,
                a("cristal", "crystal"), a("PM_CRYSTAL"), a()),
        e("ruby", "Pokémon Edición Rubí", "RUBÍ", "gba", 3, 1, 0xFFC2185B, 0xFF5C0020,
                a("rubi", "ruby"), a("AXV"), a()),
        e("sapphire", "Pokémon Edición Zafiro", "ZAFIRO", "gba", 3, 2, 0xFF1E40AF, 0xFF0B1A4F,
                a("zafiro", "sapphire"), a("AXP"), a()),
        e("firered", "Pokémon Edición Rojo Fuego", "ROJO FUEGO", "gba", 3, 3, 0xFFFF6D00, 0xFF8C1C00,
                a("rojo fuego", "fire red", "firered"), a("BPR"), a()),
        e("leafgreen", "Pokémon Edición Verde Hoja", "VERDE HOJA", "gba", 3, 4, 0xFF43A047, 0xFF14501A,
                a("verde hoja", "leaf green", "leafgreen"), a("BPG"), a()),
        e("emerald", "Pokémon Edición Esmeralda", "ESMERALDA", "gba", 3, 5, 0xFF0FA36B, 0xFF04402A,
                a("esmeralda", "emerald"), a("BPE"), a()),
        e("diamond", "Pokémon Edición Diamante", "DIAMANTE", "nds", 4, 1, 0xFF64B5F6, 0xFF1A3E7A,
                a("diamante", "diamond"), a("ADA"), a()),
        e("pearl", "Pokémon Edición Perla", "PERLA", "nds", 4, 2, 0xFFF48FB1, 0xFF8E2852,
                a("perla", "pearl"), a("APA"), a()),
        e("platinum", "Pokémon Edición Platino", "PLATINO", "nds", 4, 3, 0xFF9E9E9E, 0xFF37383C,
                a("platino", "platinum"), a("CPU"), a()),
        e("heartgold", "Pokémon Edición Oro HeartGold", "HEARTGOLD", "nds", 4, 4, 0xFFE5B53A, 0xFF7A4A00,
                a("heartgold", "heart gold"), a("IPK"), a()),
        e("soulsilver", "Pokémon Edición Plata SoulSilver", "SOULSILVER", "nds", 4, 5, 0xFFB0BEC5, 0xFF3A4A57,
                a("soulsilver", "soul silver"), a("IPG"), a()),
        e("black", "Pokémon Edición Negra", "NEGRA", "nds", 5, 1, 0xFF424242, 0xFF0A0A0A,
                a("negra", "negro", "black"), a("IRB"), a()),
        e("white", "Pokémon Edición Blanca", "BLANCA", "nds", 5, 2, 0xFFF5F5F5, 0xFFA9A9A9,
                a("blanca", "blanco", "white"), a("IRA"), a()),
        e("black2", "Pokémon Edición Negra 2", "NEGRA 2", "nds", 5, 3, 0xFF2E3B55, 0xFF05080F,
                a("negra 2", "negro 2", "black 2", "black2", "negra2"), a("IRE"), a()),
        e("white2", "Pokémon Edición Blanca 2", "BLANCA 2", "nds", 5, 4, 0xFFECE3E3, 0xFF9A8585,
                a("blanca 2", "blanco 2", "white 2", "white2", "blanca2"), a("IRD"), a()),
        e("x", "Pokémon X", "X", "3ds", 6, 1, 0xFF1976D2, 0xFF0A2E5C,
                a("x"), a(), a("0004000000055D00")),
        e("y", "Pokémon Y", "Y", "3ds", 6, 2, 0xFFD32F2F, 0xFF5E0A0A,
                a("y"), a(), a("0004000000055E00")),
        e("omegaruby", "Pokémon Rubí Omega", "RUBÍ OMEGA", "3ds", 6, 3, 0xFFB71C1C, 0xFF3E0000,
                a("rubi omega", "omega ruby", "omegaruby"), a(), a("000400000011C400")),
        e("alphasapphire", "Pokémon Zafiro Alfa", "ZAFIRO ALFA", "3ds", 6, 4, 0xFF0D47A1, 0xFF020F2E,
                a("zafiro alfa", "alpha sapphire", "alphasapphire"), a(), a("000400000011C500")),
        e("sun", "Pokémon Sol", "SOL", "3ds", 7, 1, 0xFFFFA000, 0xFF9A3B00,
                a("sol", "sun"), a(), a("0004000000164800")),
        e("moon", "Pokémon Luna", "LUNA", "3ds", 7, 2, 0xFF5C6BC0, 0xFF1A1F5C,
                a("luna", "moon"), a(), a("0004000000175E00")),
        e("ultrasun", "Pokémon Ultrasol", "ULTRASOL", "3ds", 7, 3, 0xFFFF7043, 0xFF7A1E00,
                a("ultrasol", "ultra sol", "ultra sun", "ultrasun"), a(), a("00040000001B5000")),
        e("ultramoon", "Pokémon Ultraluna", "ULTRALUNA", "3ds", 7, 4, 0xFF7E57C2, 0xFF250F55,
                a("ultraluna", "ultra luna", "ultra moon", "ultramoon"), a(), a("00040000001B5100")),
        e("letsgopikachu", "Pokémon Let's Go, Pikachu!", "LET'S GO PIKACHU", "switch", 7, 5, 0xFFFFD54F, 0xFFC77800,
                a("lets go pikachu", "let s go pikachu", "letsgo pikachu"), a(), a("010003F003A34000")),
        e("letsgoeevee", "Pokémon Let's Go, Eevee!", "LET'S GO EEVEE", "switch", 7, 6, 0xFFC49A6C, 0xFF5D3A1A,
                a("lets go eevee", "let s go eevee", "letsgo eevee"), a(), a("0100187003A36000")),
        e("sword", "Pokémon Espada", "ESPADA", "switch", 8, 1, 0xFF1E88E5, 0xFF0B2F5E,
                a("espada", "sword"), a(), a("0100ABF008968000")),
        e("shield", "Pokémon Escudo", "ESCUDO", "switch", 8, 2, 0xFFD81B60, 0xFF5A0026,
                a("escudo", "shield"), a(), a("01008DB008C2C000")),
        e("brilliantdiamond", "Pokémon Diamante Brillante", "DIAMANTE BRILLANTE", "switch", 8, 3, 0xFF5C8DF6, 0xFF1B2E73,
                a("diamante brillante", "brilliant diamond"), a(), a("0100000011D90000")),
        e("shiningpearl", "Pokémon Perla Reluciente", "PERLA RELUCIENTE", "switch", 8, 4, 0xFFF06292, 0xFF7A1F48,
                a("perla reluciente", "shining pearl"), a(), a("010018E011D92000")),
        e("legendsarceus", "Leyendas Pokémon: Arceus", "LEYENDAS ARCEUS", "switch", 8, 5, 0xFF8D7B4F, 0xFF2E2717,
                a("leyendas pokemon arceus", "leyendas arceus", "legends arceus", "arceus"), a(), a("01001F5010DFA000")),
        e("scarlet", "Pokémon Escarlata", "ESCARLATA", "switch", 9, 1, 0xFFE53935, 0xFF6A0E0E,
                a("escarlata", "scarlet"), a(), a("0100A3D008C5C000")),
        e("violet", "Pokémon Púrpura", "PÚRPURA", "switch", 9, 2, 0xFF8E24AA, 0xFF2E0640,
                a("purpura", "violet"), a(), a("01008F6008C5E000")));
}
