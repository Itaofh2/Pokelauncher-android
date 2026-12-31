package app.pokelauncher.android;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import app.pokelauncher.android.core.Node;

/** Un archivo o carpeta dentro de una carpeta que el usuario ha elegido. */
final class SafNode implements Node {
    private final ContentResolver resolver;
    private final Uri tree;
    private final String documentId, name;
    private final boolean dir;

    private SafNode(ContentResolver resolver, Uri tree, String documentId, String name, boolean dir) {
        this.resolver = resolver;
        this.tree = tree;
        this.documentId = documentId;
        this.name = name;
        this.dir = dir;
    }

    static SafNode root(ContentResolver resolver, Uri tree) {
        String id = DocumentsContract.getTreeDocumentId(tree);
        String name = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1);
        return new SafNode(resolver, tree, id, name, true);
    }

    Uri uri() {
        return DocumentsContract.buildDocumentUriUsingTree(tree, documentId);
    }

    @Override public String name() { return name; }

    @Override public boolean isDir() { return dir; }

    @Override public List<Node> list() throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId);
        String[] columns = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE};
        try (Cursor c = resolver.query(children, columns, null, null, null)) {
            if (c == null) throw new IOException("No se puede leer " + name);
            List<Node> out = new ArrayList<>();
            while (c.moveToNext()) {
                out.add(new SafNode(resolver, tree, c.getString(0), c.getString(1),
                        Document.MIME_TYPE_DIR.equals(c.getString(2))));
            }
            return out;
        } catch (RuntimeException e) {
            throw new IOException("No se puede leer " + name + ". Vuelve a elegir la carpeta.", e);
        }
    }

    @Override public InputStream open() throws IOException {
        InputStream in = resolver.openInputStream(uri());
        if (in == null) throw new IOException("No se puede leer " + name);
        return in;
    }

    @Override public OutputStream write() throws IOException {
        OutputStream out = resolver.openOutputStream(uri(), "wt");
        if (out == null) throw new IOException("No se puede escribir " + name);
        return out;
    }

    private Node create(String mime, String newName, boolean isDir) throws IOException {
        Uri created = DocumentsContract.createDocument(resolver, uri(), mime, newName);
        if (created == null) throw new IOException("No se pudo crear " + newName);
        return new SafNode(resolver, tree, DocumentsContract.getDocumentId(created), newName, isDir);
    }

    @Override public Node createFile(String newName) throws IOException {
        return create("application/octet-stream", newName, false);
    }

    @Override public Node createDir(String newName) throws IOException {
        return create(Document.MIME_TYPE_DIR, newName, true);
    }

    @Override public void delete() throws IOException {
        if (!DocumentsContract.deleteDocument(resolver, uri())) throw new IOException("No se pudo borrar " + name);
    }

    @Override public Node rename(String newName) throws IOException {
        Uri renamed = DocumentsContract.renameDocument(resolver, uri(), newName);
        if (renamed == null) throw new IOException("No se pudo renombrar " + name);
        return new SafNode(resolver, tree, DocumentsContract.getDocumentId(renamed), newName, dir);
    }

    /** Ruta real: solo para la memoria interna y la tarjeta SD. */
    @Override public String path() {
        if (!"com.android.externalstorage.documents".equals(tree.getAuthority())) return null;
        int colon = documentId.indexOf(':');
        if (colon < 0) return null;
        String volume = documentId.substring(0, colon), rest = documentId.substring(colon + 1);
        String base;
        if (volume.equals("primary")) base = Environment.getExternalStorageDirectory().getPath();
        else if (volume.equals("home")) base = Environment.getExternalStorageDirectory().getPath() + "/Documents";
        else base = "/storage/" + volume;
        return rest.isEmpty() ? base : base + "/" + rest;
    }
}
