package ru.finance.cli;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;

public final class ConsoleIO {

    private final BufferedReader input;
    private final PrintWriter output;

    public ConsoleIO(Reader input, Writer output) {
        this.input = new BufferedReader(Objects.requireNonNull(input, "Не указан источник ввода"));
        this.output = new PrintWriter(Objects.requireNonNull(output, "Не указан вывод"), true);
    }

    public String readLine(String prompt) throws IOException {
        output.print(prompt);
        output.flush();

        String line = input.readLine();

        if (line == null) {
            throw new EOFException("Ввод завершён");
        }

        return line;
    }

    public String readRequired(String prompt) throws IOException {
        String value = readLine(prompt).strip();

        if (value.isEmpty()) {
            throw new IllegalArgumentException("Значение не должно быть пустым");
        }

        return value;
    }

    public BigDecimal readMoney(String prompt) throws IOException {
        String value = readRequired(prompt);

        if (!value.matches("-?\\d+([.,]\\d{1,2})?")) {
            throw new IllegalArgumentException(
                    "Введите сумму числом, максимум с двумя знаками "
                            + "после точки или запятой. Например: 1500,50");
        }

        return new BigDecimal(value.replace(',', '.'));
    }

    public int readInt(String prompt) throws IOException {
        String value = readRequired(prompt);

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Введите целое число", exception);
        }
    }

    public LocalDate readOptionalDate(String prompt) throws IOException {
        String value = readLine(prompt).strip();

        if (value.isEmpty()) {
            return null;
        }

        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Введите существующую дату в формате ГГГГ-ММ-ДД", exception);
        }
    }

    public LocalDate readDateOrToday(String prompt) throws IOException {
        LocalDate date = readOptionalDate(prompt);
        return date == null ? LocalDate.now() : date;
    }

    public boolean confirm(String prompt) throws IOException {
        return readLine(prompt).strip().equalsIgnoreCase("да");
    }

    public void println(String message) {
        output.println(message);
    }
}
