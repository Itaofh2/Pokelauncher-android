package app.pokelauncher.android.core;

public final class Game {
    public final String id, title, platform, titleId;
    public final Catalog.Entry entry;   // null = no reconocido
    public final Node rom, folder;      // folder: carpeta donde está la ROM
    public final boolean installed;     // instalado dentro de Azahar

    public Game(String id, String title, String platform, String titleId, Catalog.Entry entry,
                Node rom, Node folder, boolean installed) {
        this.id = id; this.title = title; this.platform = platform; this.titleId = titleId;
        this.entry = entry; this.rom = rom; this.folder = folder; this.installed = installed;
    }

    public boolean isGameBoy() {
        return platform.equals("gb") || platform.equals("gbc") || platform.equals("gba");
    }

    public String platformName() {
        switch (platform) {
            case "gb": return "Game Boy";
            case "gbc": return "Game Boy Color";
            case "gba": return "Game Boy Advance";
            case "nds": return "Nintendo DS";
            default: return "Nintendo 3DS";
        }
    }
}
