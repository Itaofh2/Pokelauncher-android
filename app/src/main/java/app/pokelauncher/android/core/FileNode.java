package app.pokelauncher.android.core;

import java.io.*;
import java.util.*;

public final class FileNode implements Node {
    private final File f;
    public FileNode(File f) { this.f = f; }
    public String name() { return f.getName(); }
    public boolean isDir() { return f.isDirectory(); }
    public List<Node> list() throws IOException {
        File[] files = f.listFiles();
        if (files == null) throw new IOException("No se puede leer " + f);
        Arrays.sort(files);
        List<Node> out = new ArrayList<>();
        for (File c : files) out.add(new FileNode(c));
        return out;
    }
    public InputStream open() throws IOException { return new FileInputStream(f); }
    public OutputStream write() throws IOException { return new FileOutputStream(f); }
    public Node createFile(String name) throws IOException {
        File c = new File(f, name);
        if (!c.createNewFile()) throw new IOException("Ya existe " + c);
        return new FileNode(c);
    }
    public Node createDir(String name) throws IOException {
        File c = new File(f, name);
        if (!c.mkdir()) throw new IOException("No se pudo crear " + c);
        return new FileNode(c);
    }
    public void delete() throws IOException {
        if (f.isDirectory()) for (Node c : list()) c.delete();
        if (!f.delete()) throw new IOException("No se pudo borrar " + f);
    }
    public Node rename(String newName) throws IOException {
        File to = new File(f.getParentFile(), newName);
        if (to.exists() || !f.renameTo(to)) throw new IOException("No se pudo renombrar " + f);
        return new FileNode(to);
    }
    public String path() { return f.getAbsolutePath(); }
}
