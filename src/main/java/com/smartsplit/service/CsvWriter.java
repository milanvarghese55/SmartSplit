package com.smartsplit.service;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RFC 4180 CSV writer: comma-separated fields, CRLF line endings, and quoting
 * for fields that contain commas, quotes, or line breaks.
 */
@Component
public class CsvWriter {

    public String write(List<String> headers, List<List<String>> rows) {
        StringBuilder out = new StringBuilder();
        appendRow(out, headers);
        for (List<String> row : rows) {
            appendRow(out, row);
        }
        return out.toString();
    }

    public String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean mustQuote = value.contains(",")
                || value.contains("\"")
                || value.contains("\r")
                || value.contains("\n");
        if (!mustQuote) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private void appendRow(StringBuilder out, List<String> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(escape(fields.get(i)));
        }
        out.append("\r\n");
    }
}
