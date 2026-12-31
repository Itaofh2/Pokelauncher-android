package app.pokelauncher.android.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/** Archivo o carpeta. En el celular es SAF; en las pruebas, java.io.File. */
public interface Node {
    String name();
    boolean isDir();
    List<Node> list() throws IOException;
    InputStream open() throws IOException;
    /** Escribe desde cero. */
    OutputStream write() throws IOException;
    Node createFile(String name) throws IOException;
    Node createDir(String name) throws IOException;
    void delete() throws IOException;
    Node rename(String newName) throws IOException;
    /** Ruta real en el dispositivo, o null si no se conoce. */
    String path();

    /** Hijo por nombre, o null. */
    default Node child(String name) throws IOException {
        for (Node n : list()) if (n.name().equals(name)) return n;
        return null;
    }
}
