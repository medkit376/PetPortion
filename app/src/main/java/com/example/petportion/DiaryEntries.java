package com.example.petportion;

import java.io.IOException;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class DiaryEntries {
    enum Order { NEWEST, OLDEST, MOST_FOOD }

    private DiaryEntries() {}

    static List<Feeding> visible(List<Feeding> entries, String name, Pet species, Order order) {
        String query = name.trim().toLowerCase(Locale.ROOT);
        List<Feeding> result = new ArrayList<>();
        for (Feeding feeding : entries) {
            if ((species == null || feeding.pet == species)
                    && feeding.petName.toLowerCase(Locale.ROOT).contains(query)) {
                result.add(feeding);
            }
        }
        Comparator<Feeding> newest = Comparator.comparingLong((Feeding entry) -> entry.timestamp)
                .thenComparingLong(entry -> entry.id).reversed();
        if (order == Order.MOST_FOOD) {
            result.sort(Comparator.comparing((Feeding entry) -> entry.grams).reversed()
                    .thenComparing(newest));
        } else {
            result.sort(order == Order.OLDEST ? newest.reversed() : newest);
        }
        return result;
    }

    static void export(Writer writer, List<Feeding> entries, String header, String[] species)
            throws IOException {
        writer.write('\uFEFF');
        writer.write(header);
        writer.write("\r\n");
        SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        date.setTimeZone(TimeZone.getTimeZone("UTC"));
        for (Feeding feeding : entries) {
            writer.write(csvCell(feeding.petName) + "," + csvCell(species[feeding.pet.ordinal()]) + ","
                    + feeding.grams.stripTrailingZeros().toPlainString() + ","
                    + date.format(new Date(feeding.timestamp)) + "\r\n");
        }
    }

    private static String csvCell(String text) {
        String value = text;
        String trimmed = value.trim();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
