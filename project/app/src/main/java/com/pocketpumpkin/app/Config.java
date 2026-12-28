package com.pocketpumpkin.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Changes single settings in pumpkin.toml and leaves everything else alone. */
final class Config {
    private Config() {}

    /** section is "" for settings at the top of the file. value is written as TOML. */
    static String set(String toml, String section, String key, String value) {
        List<String> lines = new ArrayList<>(Arrays.asList(toml.split("\n")));
        if (toml.isEmpty()) lines.clear();
        String header = "[" + section + "]";
        int start = 0;
        if (!section.isEmpty()) {
            start = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).trim().equals(header)) { start = i + 1; break; }
            }
            if (start < 0) {
                lines.add(header);
                lines.add(key + " = " + value);
                return String.join("\n", lines) + "\n";
            }
        }
        int end = start;
        while (end < lines.size() && !lines.get(end).trim().startsWith("[")) {
            String line = lines.get(end).trim();
            int eq = line.indexOf('=');
            if (eq > 0 && line.substring(0, eq).trim().equals(key)) {
                lines.set(end, key + " = " + value);
                return String.join("\n", lines) + "\n";
            }
            end++;
        }
        lines.add(end, key + " = " + value);
        return String.join("\n", lines) + "\n";
    }

    static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
    }
}
