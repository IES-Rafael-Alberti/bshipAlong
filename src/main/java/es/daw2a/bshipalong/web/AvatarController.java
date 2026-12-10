package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.config.AvatarStorage;
import es.daw2a.bshipalong.repository.AppUserRepository;
import java.awt.image.BufferedImage;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.security.Principal;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users/me/avatar")
public class AvatarController {
    private static final long MAX_BYTES = 1_000_000;
    private static final long MAX_PIXELS = 4_000_000;
    private static final byte[] DEFAULT = defaultAvatar();
    private final AppUserRepository users;
    private final Path directory;

    public AvatarController(AppUserRepository users, AvatarStorage storage) {
        this.users = users;
        this.directory = storage.directory();
    }

    @GetMapping(produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> get(Principal principal) throws IOException {
        String key = users.findByUsername(principal.getName()).orElseThrow().getAvatarPath();
        Path target = key != null && key.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png")
                ? directory.resolve(key).normalize() : null;
        byte[] image = target != null && target.getParent().equals(directory)
                && Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(target) : DEFAULT;
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(image);
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> put(Principal principal, @RequestPart("avatar") MultipartFile avatar)
            throws IOException {
        if (avatar.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty avatar");
        if (avatar.getSize() > MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        byte[] png = normalize(avatar.getBytes());
        var user = users.findByUsername(principal.getName()).orElseThrow();
        Files.createDirectories(directory);
        String key = UUID.randomUUID() + ".png";
        Files.write(directory.resolve(key), png, StandardOpenOption.CREATE_NEW);
        if (users.updateAvatarForActiveUser(user.getId(), key) != 1) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return ResponseEntity.noContent().build();
    }

    private static byte[] defaultAvatar() {
        var image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(new Color(225, 232, 238));
        graphics.fillRect(0, 0, 128, 128);
        graphics.setColor(new Color(105, 125, 145));
        graphics.fillOval(44, 24, 40, 40);
        graphics.fillOval(25, 72, 78, 70);
        graphics.dispose();
        try {
            var output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot create default avatar", ex);
        }
    }

    private byte[] normalize(byte[] bytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg")) {
                    throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
                var output = new ByteArrayOutputStream();
                ImageIO.write(decoded, "png", output);
                return output.toByteArray();
            } catch (IOException | IndexOutOfBoundsException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image");
            } finally {
                reader.dispose();
            }
        }
    }
}
