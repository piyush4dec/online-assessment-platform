package com.chalknboard.shared.infra;

import java.util.ArrayList;
import java.util.List;

/** Minimal RFC-4180-style line splitter shared by the CSV importers. Embedded newlines are not supported. */
public final class Csv {

    private Csv() {
    }

    /** Splits one line: commas separate, double quotes group, and {@code ""} escapes a quote. */
    public static List<String> splitLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }
}
