package dev.efnilite.ip.shared;

import java.util.List;

/**
 * A kind of jump, with every size it can come in.
 *
 * @param level the first level it comes up at, 1 to 4
 */
public record Technique(String name, int level, List<Piece> variants) {

    public Technique {
        variants = List.copyOf(variants);
    }
}
