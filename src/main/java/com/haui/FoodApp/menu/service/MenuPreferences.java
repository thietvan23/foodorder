package com.haui.FoodApp.menu.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

record MenuPreferences(boolean mild, List<String> tags) {
    private static final List<String> KEYWORDS = List.of(
            "chay", "rau", "salad", "gỏi", "súp", "cháo", "cuốn", "canh", "cơm", "bún", "mì", "phở",
            "bánh", "gà", "bò", "heo", "thịt", "cá", "tôm", "hải sản", "trứng", "đậu", "nướng", "chiên",
            "lẩu", "ngọt", "chua", "mặn", "trà", "cà phê", "nước ép", "tráng miệng", "rẻ", "ít dầu");

    static MenuPreferences parse(String prompt) {
        // Chỉ chuyển các nhãn có sẵn sang AI, kể cả khi khách nhập thông tin riêng tư.
        String text = " " + Normalizer.normalize(prompt, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}]+", " ") + " ";
        boolean mild = text.contains(" ít cay ") || text.contains(" không cay ")
                || text.contains(" không ăn cay ") || text.contains(" không thích cay ")
                || text.contains(" bớt cay ") || text.contains(" không ớt ");
        List<String> tags = new ArrayList<>();
        if (mild) {
            tags.add("ít cay");
        } else if (text.contains(" cay ")) {
            tags.add("cay");
        }
        if (text.contains(" nhẹ ")) {
            tags.add("ăn nhẹ");
        }
        for (String keyword : KEYWORDS) {
            if (text.contains(" " + keyword + " ")) {
                tags.add(keyword);
            }
        }
        return new MenuPreferences(mild, List.copyOf(tags));
    }

    String preferredPattern() {
        List<String> terms = new ArrayList<>(tags);
        if (tags.contains("ăn nhẹ")) {
            terms.addAll(List.of("salad", "gỏi", "súp", "cháo", "cuốn", "rau", "nhẹ"));
        }
        if (mild) {
            terms.add("không cay");
        }
        return terms.isEmpty() ? "" : "\\m(" + String.join("|", terms) + ")\\M";
    }
}
