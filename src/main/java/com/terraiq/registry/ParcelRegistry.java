package com.terraiq.registry;

import com.terraiq.exception.OverlappingParcelException;
import com.terraiq.model.Claim;
import com.terraiq.model.Parcel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Registry of parcels (HashMap by label) and survey claims (Trie for search). */
public final class ParcelRegistry {
    private final Map<String, Parcel> byLabel = new LinkedHashMap<>();
    private final List<Claim> claims = new ArrayList<>();
    private final SurveyTrie trie = new SurveyTrie();
    private final OverlapDetector detector = new OverlapDetector();

    public ParcelRegistry(List<Parcel> parcels, List<Claim> existingClaims) {
        for (Parcel p : parcels) {
            byLabel.put(p.label(), p);
        }
        for (Claim c : existingClaims) {
            claims.add(c);
            trie.insert(c);
        }
    }

    /** Accepts "P-03", "p3", "3" and returns "P-03". */
    public static String normalizeLabel(String text) {
        String t = text.trim().toUpperCase().replace("P", "").replace("-", "").trim();
        try {
            return String.format("P-%02d", Integer.parseInt(t));
        } catch (NumberFormatException e) {
            return text.trim().toUpperCase();
        }
    }

    public Optional<Parcel> find(String label) {
        return Optional.ofNullable(byLabel.get(normalizeLabel(label)));
    }

    public List<Parcel> parcels() {
        return List.copyOf(byLabel.values());
    }

    public List<Claim> claims() {
        return List.copyOf(claims);
    }

    public List<Claim> search(String prefix) {
        return trie.startsWith(prefix);
    }

    /** Claims loaded from the file may overlap (disputes); this lists them. */
    public List<Overlap> overlaps() {
        return detector.detect(claims);
    }

    /**
     * Adds a new claim only if it does not overlap an existing one.
     *
     * @throws OverlappingParcelException if it overlaps
     */
    public void register(Claim claim) {
        for (Claim existing : claims) {
            boolean rowsOverlap = claim.r1() <= existing.r2() && existing.r1() <= claim.r2();
            boolean colsOverlap = claim.c1() <= existing.c2() && existing.c1() <= claim.c2();
            if (rowsOverlap && colsOverlap) {
                throw new OverlappingParcelException("Claim " + claim.surveyNo() + " overlaps " + existing.surveyNo()
                        + " (" + existing.owner() + ")");
            }
        }
        claims.add(claim);
        trie.insert(claim);
    }
}
