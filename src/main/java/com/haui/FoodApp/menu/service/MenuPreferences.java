package com.haui.FoodApp.menu.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

record MenuPreferences(boolean mild, List<String> tags, boolean random, int count) {
    private static final Pattern RANDOM = Pattern.compile(
            "\\b(ngau nhien|random|bat ky|bat ki|tuy y|boc tham|chon dai|mon nao cung duoc)\\b");
    private static final Pattern COUNT = Pattern.compile("\\b(\\d+|mot|hai|ba) *(?:mon|phan)\\b");
    private static final List<String> KEYWORDS = List.of(
            "chay", "rau", "salad", "gỏi", "súp", "cháo", "cuốn", "canh", "cơm", "bún", "mì", "phở",
            "bánh", "gà", "bò", "heo", "thịt", "cá", "tôm", "hải sản", "trứng", "đậu", "nướng", "chiên",
            "lẩu", "ngọt", "chua", "mặn", "trà", "cà phê", "nước ép", "tráng miệng", "rẻ", "ít dầu");

    static MenuPreferences parse(String prompt) {
        String folded = Normalizer.normalize(prompt, Normalizer.Form.NFD).toLowerCase(Locale.ROOT)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replaceAll("[^a-z0-9]+", " ");
        boolean random = RANDOM.matcher(folded).find();
        var quantity = COUNT.matcher(folded);
        int count = quantity.find() ? switch (quantity.group(1)) {
            case "1", "mot" -> 1;
            case "2", "hai" -> 2;
            default -> 3;
        } : (random ? 1 : 3);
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
        return new MenuPreferences(mild, List.copyOf(tags), random, count);
    }

    String randomPattern() {
        // Chỉ ghép nhãn cố định. Mức cay được lọc riêng trong truy vấn.
        List<String> filters = new ArrayList<>();
        for (String tag : tags) {
            switch (tag) {
                case "ít cay", "rẻ", "ít dầu" -> { }
                case "ăn nhẹ" -> filters.add("salad|gỏi|súp|cháo|cuốn|rau");
                default -> filters.add(tag);
            }
        }
        return filters.isEmpty() ? "" : "\\m(" + String.join("|", filters) + ")\\M";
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
