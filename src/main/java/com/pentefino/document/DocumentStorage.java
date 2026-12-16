package com.pentefino.document;
import java.io.*; import java.nio.file.Path;
public interface DocumentStorage {
    void store(Path source, String key) throws IOException;
    InputStream open(String key) throws IOException;
    void delete(String key) throws IOException;
    default String backendName() {
        return "FILESYSTEM";
    }
}
