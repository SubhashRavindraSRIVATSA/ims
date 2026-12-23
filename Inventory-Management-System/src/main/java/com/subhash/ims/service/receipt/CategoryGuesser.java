package com.subhash.ims.service.receipt;

import org.springframework.stereotype.Component;

import com.subhash.ims.service.receipt.shop.ReceiptText;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Guesses a category (and optional parent) from a product name using French and English keywords.
 * A keyword ending in "!" must match a whole word; others match the start of a word (so plurals work).
 * Order matters: the first rule that matches wins, so specific rules come before general ones.
 */
@Component
public class CategoryGuesser {

    public record Guess(String category, String parent) {}

    private record Rule(String category, String parent, Pattern pattern) {}

    private static Rule rule(String category, String parent, String... keywords) {
        StringBuilder sb = new StringBuilder("\\b(?:");
        for (int i = 0; i < keywords.length; i++) {
            if (i > 0) sb.append('|');
            String k = keywords[i];
            sb.append(k.endsWith("!") ? Pattern.quote(k.substring(0, k.length() - 1)) + "\\b" : Pattern.quote(k));
        }
        return new Rule(category, parent, Pattern.compile(sb.append(')').toString()));
    }

    private static final List<Rule> RULES = List.of(
            rule("Christmas Decorations", "Decoration", "suspension", "guirlande", "boule de noel", "sapin"),
            rule("Car Accessories", "Electronics", "support tel", "voiture", "allume-cigare"),
            rule("Plants", "Decoration", "picea", "plante!", "orchidee", "succulente", "cactus"),
            // Before the food rules: "moule" alone is a mussel.
            rule("Kitchenware", "Household", "moule a ", "plateau en bois", "gant", "poele", "casserole"),
            // Clothing and baking first: their names often contain food or colour words.
            rule("Men's Clothing", "Clothing", "short h!", "shorts h!", "t-shirt h!", "pantalon h!", "pull h!",
                    "chaussettes h!", "boxer h!", "pyjama h!", "polo h!"),
            rule("Women's Clothing", "Clothing", "short f!", "shorts f!", "t-shirt f!", "pantalon f!", "pull f!",
                    "chaussettes f!", "pyjama f!", "legging", "soutien-gorge"),
            rule("Clothing", null, "short!", "shorts!", "t-shirt", "pantalon", "pull!", "chaussette", "pyjama",
                    "slip!", "boxer"),
            rule("Baking", "Grains & Pulses", "levure", "bicarbonate", "sucre vanill", "pepite", "cacao en poudre",
                    "baking powder", "yeast"),
            rule("Household", null, "lessive", "lenor", "adouc", "liquide vaisselle", "vaisselle", "savon", "papier toilette", "essuie",
                    "sac poubelle", "sacs poubelle", "eponge", "nettoyant", "shampoo", "dentifrice", "lingette", "javel",
                    "adoucissant", "detergent", "dish", "laundry", "toilet paper", "gel douche", "deodorant", "mouchoir"),
            rule("Frozen", null, "surgele", "glace", "sorbet", "frozen", "ice cream"),
            rule("Beverages", null, "jus", "eau!", "eaux!", "coca", "pepsi", "fanta", "orangina", "limonade", "soda", "biere",
                    "vin!", "cafe", "the!", "infusion", "sirop", "boisson", "perrier", "evian", "volvic", "juice", "water",
                    "beer", "wine", "tea!", "coffee", "badoit", "cidre", "whisky", "vodka"),
            rule("Snacks", null, "chips", "biscuit", "chocolat", "bonbon", "gateau", "cookie", "barre", "bar!", "madeleine",
                    "cacahuete", "amande", "noix", "snack", "papillote", "confiserie", "croustille", "pop corn", "nutella"),
            rule("Cheese", "Dairy", "fromage", "emmental", "camembert", "mozzarella", "comte", "gouda", "chevre", "brie",
                    "roquefort", "parmesan", "raclette", "cheddar", "cheese", "feta", "reblochon", "cantal", "paneer"),
            rule("Dairy", null, "lait", "yaourt", "yogourt", "yoghurt", "beurre", "creme", "milk", "butter", "cream",
                    "skyr", "fromage blanc", "oeuf", "egg"),
            rule("Oils & Liquids", null, "huile", "vinaigre", "oil!", "vinegar"),
            rule("Spices", null, "coriandre moulu", "coriandre en poudre", "epice", "curry", "curcuma", "paprika", "cumin", "poivre", "sel!", "cannelle", "spice",
                    "herbes de provence", "piment", "moutarde", "ketchup", "mayonnaise"),
            rule("Seafood", null, "saumon", "thon", "poisson", "crevette", "cabillaud", "colin", "sardine", "moule",
                    "fish", "salmon", "tuna", "shrimp"),
            rule("Meat", null, "poulet", "boeuf", "porc", "jambon", "saucisse", "steak", "dinde", "lardon", "viande",
                    "veau", "agneau", "merguez", "escalope", "chicken", "beef", "pork", "ham!", "bacon", "saucisson",
                    "cote de", "hache", "canard", "pate de campagne"),
            rule("Bakery", null, "pain!", "pain ", "baguette", "croissant", "brioche", "biscotte", "viennoiserie", "tartine",
                    "bread", "pain au"),
            rule("Grains & Pulses", null, "riz!", "riz ", "pate!", "pates!", "spaghetti", "farine", "lentille", "semoule",
                    "haricot sec", "haricot rouge", "haricot blanc", "pois chiche", "quinoa", "ble!", "flocon", "avoine", "rice", "pasta", "flour", "lentil",
                    "boulgour", "coquillette", "tagliatelle", "dal!", "dal "),
            rule("Vegetables", null, "tomate", "carotte", "salade", "courgette", "oignon", "pomme de terre", "poireau",
                    "concombre", "poivron", "champignon", "aubergine", "ail!", "brocoli", "chou", "epinard", "haricot vert",
                    "radis", "betterave", "celeri", "legume", "potato", "onion", "carrot", "lettuce", "patate", "avocat",
                    "mais!", "petits pois", "gombo", "okra", "haricot coco", "haricot plat", "coriandre", "aneth",
                    "persil", "menthe", "ciboulette"),
            rule("Fruits", null, "pomme", "banane", "orange", "citron", "fraise", "raisin", "poire", "kiwi", "mangue",
                    "ananas", "peche", "abricot", "cerise", "melon", "pasteque", "framboise", "myrtille", "clementine", "clemenvilla",
                    "mandarine", "fruit", "apple", "banana", "grape", "lemon", "nectarine", "prune"));

    /** Returns the best guess, or {@code null} when nothing matches. */
    public Guess guess(String productName) {
        String n = ReceiptText.norm(productName);
        for (Rule r : RULES) {
            if (r.pattern().matcher(n).find()) {
                return new Guess(r.category(), r.parent());
            }
        }
        return null;
    }
}
