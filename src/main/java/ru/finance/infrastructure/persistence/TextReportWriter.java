package ru.finance.infrastructure.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

public final class TextReportWriter {

    public void write(Path file, String report) throws IOException {
        Objects.requireNonNull(file, "Не указан файл отчёта");
        Objects.requireNonNull(report, "Не указан текст отчёта");

        AtomicFileWriter.write(file, report);
    }
}
