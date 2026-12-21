package com.smartsplit.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvWriterTest {

    private final CsvWriter writer = new CsvWriter();

    @Test
    void quotesFieldsThatContainCommasQuotesOrNewlines() {
        assertEquals("plain", writer.escape("plain"));
        assertEquals("\"Dinner, drinks\"", writer.escape("Dinner, drinks"));
        assertEquals("\"He said \"\"hi\"\"\"", writer.escape("He said \"hi\""));
        assertEquals("\"line1\nline2\"", writer.escape("line1\nline2"));
    }

    @Test
    void writesRfc4180RowsWithCrlf() {
        String csv = writer.write(
                List.of("description", "amount_cents"),
                List.of(List.of("Taxi, airport", "2500"))
        );
        assertTrue(csv.contains("description,amount_cents\r\n"));
        assertTrue(csv.contains("\"Taxi, airport\",2500\r\n"));
    }
}
