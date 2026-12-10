package es.daw2a.bshipalong.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.stereotype.Component;

/** Un directorio por contexto para H2 en memoria; persistente para el resto. */
@Component
public class AvatarStorage implements AutoCloseable {
    private final Path directory;
    private final boolean temporary;

    public AvatarStorage(StorageProperties properties, DataSource dataSource) throws SQLException, IOException {
        String url;
        try (var connection = dataSource.getConnection()) {
            url = connection.getMetaData().getURL();
        }
        temporary = url != null && url.startsWith("jdbc:h2:mem:");
        directory = temporary
                ? Files.createTempDirectory("bshipalong-avatars-")
                : Path.of(properties.avatarsPath()).toAbsolutePath().normalize();
    }

    public Path directory() {
        return directory;
    }

    @Override
    public void close() throws IOException {
        if (!temporary || !Files.exists(directory, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return;
        // walkFileTree no sigue enlaces simbólicos, ni siquiera si sustituyen la raíz.
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public java.nio.file.FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override
            public java.nio.file.FileVisitResult postVisitDirectory(Path dir, IOException error) throws IOException {
                if (error != null) throw error;
                Files.delete(dir);
                return java.nio.file.FileVisitResult.CONTINUE;
            }
        });
    }
}
