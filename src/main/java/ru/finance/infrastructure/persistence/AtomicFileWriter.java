package ru.finance.infrastructure.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class AtomicFileWriter {

    private AtomicFileWriter() {}

    static void write(Path file, String content) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Path directory = target.getParent();

        Files.createDirectories(directory);

        Path temporary = Files.createTempFile(directory, "finance-", ".tmp");

        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);

            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
