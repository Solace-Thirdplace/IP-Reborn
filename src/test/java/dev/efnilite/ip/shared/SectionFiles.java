package dev.efnilite.ip.shared;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Reads the built-in sections without a server. */
final class SectionFiles {

    private static final Path FOLDER = Path.of("src/main/resources/schematics");

    private SectionFiles() {
    }

    @SuppressWarnings("unchecked")
    static Map<String, Map<Pos, String>> all() throws IOException, ClassNotFoundException {
        Map<String, Map<Pos, String>> all = new TreeMap<>();
        try (Stream<Path> files = Files.list(FOLDER)) {
            for (Path file : files.filter(path -> path.getFileName().toString().startsWith("parkour-")).toList()) {
                try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file))) {
                    in.readObject(); // version
                    Map<Integer, String> palette = new HashMap<>();
                    ((Map<String, Integer>) in.readObject()).forEach((data, id) -> palette.put(id, data));
                    Map<Pos, String> blocks = new HashMap<>();
                    ((Map<String, Integer>) in.readObject()).forEach((at, id) -> {
                        String[] xyz = at.split(",");
                        blocks.put(new Pos((int) Double.parseDouble(xyz[0]), (int) Double.parseDouble(xyz[1]),
                                (int) Double.parseDouble(xyz[2])), palette.get(id));
                    });
                    all.put(file.getFileName().toString(), blocks);
                }
            }
        }
        return all;
    }
}
