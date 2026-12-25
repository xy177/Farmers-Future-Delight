package xy177.farmersfuturedelight.client.model;

import javax.annotation.Nullable;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

final class OreDiskCache {
    private static final Pattern MATERIAL = Pattern.compile("[a-z0-9][a-z0-9_]{0,47}");
    private static final String ENTRY = "data";
    private static final int MAX_DATA_BYTES = 64 * 1024 * 1024;
    private static final int MAX_ARCHIVE_BYTES = MAX_DATA_BYTES + 1024 * 1024;

    private final Path root;

    OreDiskCache(Path root) {
        this.root = root;
    }

    private static byte[] readEntry(ZipFile zip, Path file) throws IOException {
        ZipEntry entry = zip.getEntry(ENTRY);
        if (zip.size() != 1 || entry == null || entry.getMethod() != ZipEntry.DEFLATED
            || entry.getSize() < 0 || entry.getSize() > MAX_DATA_BYTES) {
            throw new IOException("Invalid ore cache entry: " + file);
        }
        byte[] data = new byte[(int) entry.getSize()];
        try (DataInputStream input = new DataInputStream(zip.getInputStream(entry))) {
            input.readFully(data);
            if (input.read() != -1) {
                throw new IOException("Incorrect ore cache entry length: " + file);
            }
        }
        CRC32 checksum = new CRC32();
        checksum.update(data);
        if (checksum.getValue() != entry.getCrc()) {
            throw new IOException("Incorrect ore cache checksum: " + file);
        }
        return data;
    }

    @Nullable
    byte[] read(String material) throws IOException {
        Path file = file(material);
        try {
            if (Files.size(file) > MAX_ARCHIVE_BYTES) {
                throw new IOException("Ore cache archive is too large: " + file);
            }
            try (ZipFile zip = new ZipFile(file.toFile())) {
                return readEntry(zip, file);
            }
        } catch (NoSuchFileException absent) {
            return null;
        } catch (FileNotFoundException failure) {
            // On Java 8, ZipFile can report a missing file this way.
            if (Files.notExists(file)) return null;
            throw failure;
        }
    }

    void write(String material, byte[] data) throws IOException {
        Path destination = file(material);
        if (data.length > MAX_DATA_BYTES) {
            throw new IOException("Ore cache entry is too large: " + destination);
        }
        Files.createDirectories(root);
        Path staging = Files.createTempFile(root, "ore-" + material + "-", ".tmp");
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(staging)))) {
            zip.putNextEntry(new ZipEntry(ENTRY));
            zip.write(data);
            zip.closeEntry();
        }
        // A failed write or move leaves its staging file outside the cache's lookup names.
        Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private Path file(String material) throws IOException {
        if (material == null || !MATERIAL.matcher(material).matches()) {
            throw new IOException("Invalid ore material for disk cache");
        }
        // The prefix keeps legal material names such as "con" and "nul" safe on Windows.
        return root.resolve("ore-" + material + ".zip");
    }
}
