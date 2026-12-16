package com.terraiq.registry;

import com.terraiq.model.Claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Trie of survey numbers for fast prefix search (case-insensitive). */
public final class SurveyTrie {
    private static final class Node {
        final Map<Character, Node> children = new HashMap<>();
        final List<Claim> claims = new ArrayList<>();
    }

    private final Node root = new Node();

    public void insert(Claim claim) {
        Node cur = root;
        for (char ch : claim.surveyNo().toLowerCase().toCharArray()) {
            cur = cur.children.computeIfAbsent(ch, k -> new Node());
        }
        cur.claims.add(claim);
    }

    /** All claims whose survey number starts with the prefix, sorted by survey number. */
    public List<Claim> startsWith(String prefix) {
        Node cur = root;
        for (char ch : prefix.trim().toLowerCase().toCharArray()) {
            cur = cur.children.get(ch);
            if (cur == null) {
                return List.of();
            }
        }
        List<Claim> out = new ArrayList<>();
        collect(cur, out);
        out.sort(Comparator.comparing(Claim::surveyNo));
        return out;
    }

    private void collect(Node node, List<Claim> out) {
        out.addAll(node.claims);
        for (Node child : node.children.values()) {
            collect(child, out);
        }
    }
}
