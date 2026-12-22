package com.subhash.ims.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Makes French and English product names comparable: "Riz basmati" and "Basmati Rice" give the same key.
 * Words are translated to English and compared as a set, so word order does not matter. Only names made of
 * the same words match ("Riz" is not "Riz basmati"). To recognise a new product, add its words below.
 */
final class ProductNames {

    private ProductNames() {}

    /** Expressions of several words, replaced before the name is split (written without accents). */
    private static final List<Map.Entry<String, String>> PHRASES = List.of(
            Map.entry("pommes? de terre", "potato"),
            Map.entry("pois chiches?", "chickpea"),
            Map.entry("liquide vaisselle", "dishwashing liquid"),
            Map.entry("dish ?wash(ing)? liquid", "dishwashing liquid"),
            Map.entry("levure chimique", "baking powder"),
            Map.entry("papier toilette", "toilet paper"),
            Map.entry("sacs? poubelles?", "garbage bag"),
            Map.entry("haricots? verts?", "green bean"));

    /** French word (without accents, singular) to English. */
    private static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("riz", "rice"), Map.entry("huile", "oil"), Map.entry("tournesol", "sunflower"),
            Map.entry("sel", "salt"), Map.entry("gros", "coarse"), Map.entry("poivre", "pepper"),
            Map.entry("noir", "black"), Map.entry("vert", "green"), Map.entry("rouge", "red"),
            Map.entry("lait", "milk"), Map.entry("beurre", "butter"), Map.entry("fromage", "cheese"),
            Map.entry("oeuf", "egg"), Map.entry("yaourt", "yogurt"), Map.entry("farine", "flour"),
            Map.entry("sucre", "sugar"), Map.entry("pain", "bread"), Map.entry("eau", "water"),
            Map.entry("jus", "juice"), Map.entry("the", "tea"), Map.entry("cafe", "coffee"),
            Map.entry("tomate", "tomato"), Map.entry("avocat", "avocado"), Map.entry("carotte", "carrot"),
            Map.entry("oignon", "onion"), Map.entry("ail", "garlic"), Map.entry("pomme", "apple"),
            Map.entry("banane", "banana"), Map.entry("citron", "lemon"), Map.entry("fraise", "strawberry"),
            Map.entry("poulet", "chicken"), Map.entry("boeuf", "beef"), Map.entry("porc", "pork"),
            Map.entry("poisson", "fish"), Map.entry("saumon", "salmon"), Map.entry("thon", "tuna"),
            Map.entry("lentille", "lentil"), Map.entry("curcuma", "turmeric"), Map.entry("miel", "honey"),
            Map.entry("vinaigre", "vinegar"), Map.entry("savon", "soap"));

    /** Words that only join other words. "the" is left out: without its accent it is the French "thé". */
    private static final Set<String> FILLERS = Set.of("de", "d", "du", "des", "la", "le", "l", "les", "of");

    static String key(String name) {
        String s = Normalizer.normalize(name == null ? "" : name.toLowerCase(Locale.ROOT).replace("œ", "oe"),
                        Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^a-z0-9]+", " ");
        for (Map.Entry<String, String> phrase : PHRASES) {
            s = s.replaceAll("\\b" + phrase.getKey() + "\\b", phrase.getValue());
        }
        return Arrays.stream(s.strip().split(" "))
                .filter(w -> !FILLERS.contains(w))
                .map(ProductNames::word)
                .sorted()
                .collect(Collectors.joining(" "));
    }

    /** Singular, then English. Both languages get the same plural rule, so their results stay comparable. */
    private static String word(String w) {
        if (ENGLISH.containsKey(w)) return ENGLISH.get(w);             // "jus", "ananas"-like words end in s
        if (w.endsWith("oes")) w = w.substring(0, w.length() - 2);      // "potatoes", "tomatoes"
        String singular = w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w;
        return ENGLISH.getOrDefault(singular, singular);
    }
}
