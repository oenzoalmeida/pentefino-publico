package com.pentefino.document;
import org.slf4j.Logger; import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import java.io.*; import java.nio.file.*; import java.util.function.UnaryOperator;
@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "filesystem", matchIfMissing = true)
public class FilesystemDocumentStorage implements DocumentStorage {
    private static final Logger log = LoggerFactory.getLogger(FilesystemDocumentStorage.class);
    private final Path root;
    @Autowired
    public FilesystemDocumentStorage(@Value("${app.storage.root}") String root){this(root, System::getenv);}
    FilesystemDocumentStorage(String root, UnaryOperator<String> env){
        this.root=Path.of(root).toAbsolutePath().normalize();
        warnIfEphemeralOnRender(env);
    }
    void warnIfEphemeralOnRender(UnaryOperator<String> env){
        boolean onRender = env.apply("RENDER_SERVICE_ID") != null
                || env.apply("RENDER_INSTANCE_ID") != null
                || env.apply("RENDER_INTERNAL_HOSTNAME") != null;
        if (!onRender) return;
        var tmp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
        boolean ephemeralRoot = root.startsWith(tmp) || root.startsWith("/tmp") || root.startsWith("/var/tmp");
        if (ephemeralRoot) log.warn(
                "STORAGE_PROVIDER=filesystem no Render com STORAGE_ROOT em diretório temporário ({}): os "
                + "documentos gravados em /tmp são efêmeros e serão PERDIDOS a cada restart/redeploy. "
                + "Audits/findings persistem no Postgres, mas o download do PDF original falhará. Para "
                + "persistência, configure STORAGE_PROVIDER=r2 com S3_ENDPOINT/S3_BUCKET/S3_ACCESS_KEY/"
                + "S3_SECRET_KEY (ver README, seção 'Armazenamento de documentos').", root);
    }
    private Path resolve(String key){var path=root.resolve(key).normalize(); if(!path.startsWith(root)) throw new SecurityException("Chave inválida"); return path;}
    public void store(Path source,String key)throws IOException{
        var target=resolve(key);
        Files.createDirectories(target.getParent());
        try {
            moveAtomically(source,target);
        } catch (AtomicMoveNotSupportedException unsupported) {
            // /tmp e o volume /data/documents podem estar em filesystems diferentes no Railway.
            Files.move(source,target);
        }
    }
    protected void moveAtomically(Path source,Path target)throws IOException{Files.move(source,target,StandardCopyOption.ATOMIC_MOVE);}
    public InputStream open(String key)throws IOException{return Files.newInputStream(resolve(key),StandardOpenOption.READ);}
    public void delete(String key)throws IOException{Files.deleteIfExists(resolve(key));}
    public String backendName(){return "FILESYSTEM";}
}
