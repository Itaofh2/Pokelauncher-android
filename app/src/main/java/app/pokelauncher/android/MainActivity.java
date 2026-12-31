package app.pokelauncher.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import app.pokelauncher.android.core.Game;
import app.pokelauncher.android.core.Node;
import app.pokelauncher.android.core.RomScanner;
import app.pokelauncher.android.core.Saves;

public class MainActivity extends Activity {
    private static final int PICK_ROMS = 1, PICK_AZAHAR = 2, PICK_RETRO = 3;
    private static final String[] KEYS = {null, "roms", "azahar", "retro"};
    private static final int MAX_BACKUPS = 20;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<Game> games = new ArrayList<>(), shown = new ArrayList<>();
    private final Map<String, Bitmap> covers = new HashMap<>();
    private SharedPreferences prefs;
    private TextView status;
    private EditText search;
    private Library adapter;
    private boolean scanning, launching;

    private static final class Scan {
        List<Game> games;
        Map<String, Bitmap> covers = new HashMap<>();
    }

    private interface Task<T> {
        T run() throws Exception;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("pokelauncher", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(0xFF1B1B2F);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(8), dp(8), 0);
        TextView title = text("PokeLauncher", 22, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        header.addView(button("Carpetas", v -> folders()));
        header.addView(button("Actualizar", v -> refresh()));
        root.addView(header);

        search = new EditText(this);
        search.setHint("Buscar");
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFF9A9AC0);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { filter(); }
        });
        root.addView(search);

        status = text("", 15, 0xFFFFB224);
        status.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(status);

        GridView grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(108));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setPadding(dp(8), 0, dp(8), dp(8));
        grid.setVerticalSpacing(dp(12));
        grid.setHorizontalSpacing(dp(8));
        adapter = new Library();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> actions(shown.get(position)));
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(root);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        launching = false;
        backupAfterPlaying();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    // --- biblioteca ---------------------------------------------------------------------------

    private SafNode folder(String key) {
        String uri = prefs.getString(key, null);
        return uri == null ? null : SafNode.root(getContentResolver(), Uri.parse(uri));
    }

    /** Solo desde el hilo de trabajo: crea la carpeta de copias si falta. */
    private Saves saves() throws IOException {
        SafNode roms = folder("roms");
        if (roms == null) throw new IOException("Primero elige la carpeta de juegos.");
        return new Saves(roms, folder("azahar"), folder("retro"), MAX_BACKUPS);
    }

    private <T> void background(Task<T> task, Consumer<T> done) {
        io.execute(() -> {
            try {
                T result = task.run();
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) done.accept(result);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    scanning = false;
                    launching = false;
                    status.setVisibility(View.GONE);
                    alert(e.getMessage() != null ? e.getMessage() : e.toString());
                });
            }
        });
    }

    private void refresh() {
        SafNode roms = folder("roms");
        if (roms == null) {
            show("Toca «Carpetas» y elige dónde están tus juegos.");
            return;
        }
        scanning = true;
        show("Buscando juegos…");
        SafNode azahar = folder("azahar");
        background(() -> {
            Scan scan = new Scan();
            scan.games = RomScanner.scan(roms, azahar);
            Node dir = roms.child("covers");
            if (dir != null && dir.isDir()) {
                for (Node file : dir.list()) {
                    Bitmap picture = picture(file);
                    if (picture != null)
                        scan.covers.put(RomScanner.stem(file.name()).toLowerCase(Locale.ROOT), picture);
                }
            }
            return scan;
        }, scan -> {
            scanning = false;
            games.clear();
            games.addAll(scan.games);
            covers.clear();
            covers.putAll(scan.covers);
            show(games.isEmpty() ? "No hay juegos de GB, GBC, GBA, DS o 3DS en esa carpeta." : "");
            filter();
            backupAfterPlaying();
        });
    }

    /** Portada puesta por el usuario en la carpeta covers, reducida para no gastar memoria. */
    private static Bitmap picture(Node file) {
        if (file.isDir()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream in = file.open()) {
            BitmapFactory.decodeStream(in, null, options);
        } catch (IOException e) {
            return null;
        }
        options.inSampleSize = Math.max(1, Math.max(options.outWidth, options.outHeight) / 320);
        options.inJustDecodeBounds = false;
        try (InputStream in = file.open()) {
            return BitmapFactory.decodeStream(in, null, options);
        } catch (IOException e) {
            return null;
        }
    }

    private void show(String message) {
        status.setText(message);
        status.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void filter() {
        String query = String.join(" ", RomScanner.normalize(search.getText().toString()));
        shown.clear();
        for (Game g : games)
            if (String.join(" ", RomScanner.normalize(g.title)).contains(query)) shown.add(g);
        adapter.notifyDataSetChanged();
    }

    private final class Library extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }

        @Override public Object getItem(int position) { return shown.get(position); }

        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View old, ViewGroup parent) {
            Game game = shown.get(position);
            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);

            Bitmap picture = game.entry == null ? null : covers.get(game.entry.key);
            View cover;
            if (picture != null) {
                ImageView image = new ImageView(MainActivity.this);
                image.setImageBitmap(picture);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                cover = image;
            } else {
                TextView label = text(game.entry != null ? game.entry.shortName : game.title, 16, Color.WHITE);
                label.setTypeface(Typeface.DEFAULT_BOLD);
                label.setGravity(Gravity.CENTER);
                label.setPadding(dp(6), dp(6), dp(6), dp(6));
                label.setShadowLayer(4, 0, 2, Color.BLACK);
                int[] colors = game.entry != null ? new int[] {game.entry.color1, game.entry.color2}
                        : new int[] {0xFF4A4A78, 0xFF2A2A48};
                GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
                background.setCornerRadius(dp(10));
                label.setBackground(background);
                cover = label;
            }
            card.addView(cover, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));

            TextView name = text(game.title, 13, Color.WHITE);
            name.setLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            card.addView(name);
            TextView platform = text(game.platformName() + (game.installed ? " · en Azahar" : ""), 11, 0xFF9A9AC0);
            platform.setGravity(Gravity.CENTER);
            platform.setSingleLine(true);
            card.addView(platform);
            return card;
        }
    }

    // --- jugar y copias -------------------------------------------------------------------------

    private void actions(Game game) {
        String[] options = {"Jugar", "Copiar la partida ahora", "Ver copias", "Abrir con otra app"};
        new AlertDialog.Builder(this)
                .setTitle(game.title)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) play(game);
                    else if (which == 1) backupNow(game);
                    else if (which == 2) copies(game);
                    else {
                        String error = Emulators.openWith(this, game);
                        if (error != null) alert(error);
                        else prefs.edit().putString("pending", game.id).apply();
                    }
                })
                .show();
    }

    private void play(Game game) {
        if (launching) return;
        launching = true;
        boolean auto = prefs.getBoolean("auto", true);
        background(() -> {
            if (!auto) return "";
            try {
                saves().create(game, "antes", true);
                return "";
            } catch (IOException e) {
                return "No se pudo copiar la partida: " + e.getMessage();
            }
        }, warning -> {
            if (!warning.isEmpty()) toast(warning);
            String error = Emulators.launch(this, game);
            if (error != null) {
                launching = false;
                alert(error);
            } else {
                prefs.edit().putString("pending", game.id).apply();
            }
        });
    }

    /** Al volver del emulador: copia la partida si ha cambiado. */
    private void backupAfterPlaying() {
        String pending = prefs.getString("pending", null);
        if (pending == null || scanning || !prefs.getBoolean("auto", true)) return;
        for (Game game : games) {
            if (!game.id.equals(pending)) continue;
            prefs.edit().remove("pending").apply();
            background(() -> saves().create(game, "despues", true) != null, copied -> {
                if (copied) toast("Partida copiada");
            });
            return;
        }
    }

    private void backupNow(Game game) {
        background(() -> {
            Saves saves = saves();
            if (!saves.hasSave(game))
                return "No encuentro la partida de este juego. Mira «Carpetas» o guarda una vez dentro del juego.";
            return saves.create(game, "manual", true) != null ? "Copia creada"
                    : "La partida no ha cambiado desde la última copia";
        }, this::toast);
    }

    private void copies(Game game) {
        background(() -> saves().list(game), list -> {
            if (list.isEmpty()) {
                alert("Todavía no hay copias de este juego.");
                return;
            }
            String[] labels = new String[list.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = list.get(i).label();
            new AlertDialog.Builder(this)
                    .setTitle("Copias · " + game.title)
                    .setItems(labels, (dialog, which) -> confirmRestore(game, list.get(which)))
                    .setNegativeButton("Cerrar", null)
                    .show();
        });
    }

    private void confirmRestore(Game game, Saves.Backup backup) {
        new AlertDialog.Builder(this)
                .setTitle("¿Restaurar esta copia?")
                .setMessage(backup.label() + "\n\nAntes cierra el juego en el emulador: si sigue abierto, "
                        + "puede pisar la partida. La actual se copia primero.")
                .setPositiveButton("Restaurar", (dialog, which) -> {
                    prefs.edit().remove("pending").apply();
                    background(() -> {
                        saves().restore(game, backup.file);
                        return "Partida restaurada";
                    }, this::toast);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // --- carpetas -------------------------------------------------------------------------------

    private String describe(String key) {
        SafNode node = folder(key);
        if (node == null) return "sin elegir";
        return node.path() != null ? node.path() : node.name();
    }

    private void folders() {
        boolean auto = prefs.getBoolean("auto", true);
        String[] options = {
                "Juegos: " + describe("roms"),
                "Azahar (partidas 3DS): " + describe("azahar"),
                "Partidas de RetroArch (GB/GBC/GBA): " + describe("retro"),
                "Copia automática: " + (auto ? "sí" : "no")};
        new AlertDialog.Builder(this)
                .setTitle("Carpetas")
                .setItems(options, (dialog, which) -> {
                    if (which == 3) {
                        prefs.edit().putBoolean("auto", !auto).apply();
                        folders();
                    } else {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                        startActivityForResult(intent, which + 1);
                    }
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null
                || request < PICK_ROMS || request > PICK_RETRO) return;
        Uri tree = data.getData();
        getContentResolver().takePersistableUriPermission(tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        prefs.edit().putString(KEYS[request], tree.toString()).apply();
        if (request == PICK_AZAHAR) {
            SafNode azahar = folder("azahar");
            background(() -> azahar.child("sdmc") != null, found -> {
                if (!found) alert("Esa carpeta no parece la de Azahar: no tiene la carpeta «sdmc».");
                refresh();
            });
        } else {
            refresh();
        }
    }

    // --- utilidades -----------------------------------------------------------------------------

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String content, int size, int color) {
        TextView view = new TextView(this);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(String label, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(action);
        return button;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void alert(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton("Aceptar", null).show();
    }
}
