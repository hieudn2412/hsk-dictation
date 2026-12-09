package com.learning.dictation.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class GradingService {
    public record Difference(String type, String expected, String actual) {}
    public record Grade(int score, boolean correct, int editDistance, String normalizedAnswer,
                        List<Difference> differences) {}

    public String normalize(String text) {
        StringBuilder output = new StringBuilder();
        Normalizer.normalize(text, Normalizer.Form.NFKC).codePoints()
                .filter(cp -> !Character.isWhitespace(cp) && !Character.isSpaceChar(cp) && !isPunctuation(cp))
                .forEach(output::appendCodePoint);
        return output.toString();
    }

    private boolean isPunctuation(int cp) {
        return switch (Character.getType(cp)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION,
                 Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                 Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                 Character.OTHER_PUNCTUATION -> true;
            default -> false;
        };
    }

    public Grade grade(String expected, String submitted) {
        String answer = normalize(submitted);
        int[] target = normalize(expected).codePoints().toArray();
        int[] actual = answer.codePoints().toArray();
        int[][] cost = buildEditCosts(target, actual);
        List<Difference> differences = traceDifferences(target, actual, cost);
        int distance = cost[target.length][actual.length];
        int longest = Math.max(target.length, actual.length);
        int score = longest == 0 ? 100 : (int) Math.round(100.0 * (1.0 - (double) distance / longest));
        return new Grade(score, distance == 0, distance, answer, differences);
    }

    private int[][] buildEditCosts(int[] target, int[] actual) {
        int[][] cost = new int[target.length + 1][actual.length + 1];
        for (int i = 0; i <= target.length; i++) cost[i][0] = i;
        for (int j = 0; j <= actual.length; j++) cost[0][j] = j;
        for (int i = 1; i <= target.length; i++) {
            for (int j = 1; j <= actual.length; j++) {
                int substitution = cost[i - 1][j - 1] + (target[i - 1] == actual[j - 1] ? 0 : 1);
                cost[i][j] = Math.min(substitution, Math.min(cost[i - 1][j] + 1, cost[i][j - 1] + 1));
            }
        }
        return cost;
    }

    private List<Difference> traceDifferences(int[] target, int[] actual, int[][] cost) {
        List<Difference> differences = new ArrayList<>();
        int i = target.length;
        int j = actual.length;
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + (target[i - 1] == actual[j - 1] ? 0 : 1)) {
                differences.add(new Difference(target[i - 1] == actual[j - 1] ? "correct" : "substitution",
                        character(target[--i]), character(actual[--j])));
            } else if (i > 0 && cost[i][j] == cost[i - 1][j] + 1) {
                differences.add(new Difference("missing", character(target[--i]), ""));
            } else {
                differences.add(new Difference("extra", "", character(actual[--j])));
            }
        }
        Collections.reverse(differences);
        return List.copyOf(differences);
    }

    private String character(int cp) {
        return new String(Character.toChars(cp));
    }
}
