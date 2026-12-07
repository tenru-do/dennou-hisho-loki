import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Keep source artwork history; omit only explicitly audited retired motion packs. */
class TrimLegacyMotionAssets {
    private static final Set<String> RETIRED = Set.of(
        "loki_transition_flow_v475.bin", "loki_transition_flow_v476.bin",
        "loki_transition_flow_v479.bin", "loki_transition_flow_v480.bin",
        "loki_transition_flow_v481.bin", "loki_transition_flow_v482.bin");

    public static void main(String[] args) throws Exception {
        Path apk = Path.of(args[0]).toAbsolutePath(), root = Path.of(args[1]);
        // A restored runtime reference must fail the build rather than ship a missing asset.
        for (String folder : List.of("src", "assets", "res")) {
            Path directory = root.resolve(folder);
            if (!Files.isDirectory(directory)) continue;
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.filter(Files::isRegularFile).toList()) {
                    String name = path.getFileName().toString();
                    if (!name.endsWith(".java") && !name.endsWith(".json") && !name.endsWith(".xml")) continue;
                    String text = Files.readString(path);
                    for (String retired : RETIRED) {
                        if (text.contains(retired)) throw new IOException("Retired motion pack referenced by " + path + ": " + retired);
                    }
                }
            }
        }
        String renderer = Files.readString(root.resolve("src/com/example/rokidkeyboardbridge/FullBodyMorphRenderer.java"));
        if (!renderer.contains("ASSET=\"loki_transition_flow_v486.bin\""))
            throw new IOException("Motion loader changed; review retired pack exclusions before building");

        Path temp = Files.createTempFile(apk.getParent(), "motion-assets-", ".apk");
        int removed = 0;
        long bytes = 0;
        try {
            try (ZipFile input = new ZipFile(apk.toFile());
                 ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(temp))) {
                if (input.getEntry("assets/loki_transition_flow_v486.bin") == null)
                    throw new IOException("Current motion pack missing");
                var entries = input.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry source = entries.nextElement();
                    String name = source.getName();
                    if (name.startsWith("assets/") && RETIRED.contains(name.substring(7))) {
                        removed++; bytes += source.getCompressedSize(); continue;
                    }
                    ZipEntry target = new ZipEntry(name);
                    target.setMethod(source.getMethod()); target.setTime(source.getTime());
                    if (source.getMethod() == ZipEntry.STORED) {
                        target.setSize(source.getSize()); target.setCrc(source.getCrc());
                    }
                    output.putNextEntry(target);
                    if (!source.isDirectory()) try (InputStream in = input.getInputStream(source)) { in.transferTo(output); }
                    output.closeEntry();
                }
            }
            Files.move(temp, apk, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
        System.out.println("Omitted " + removed + " retired motion packs (" + bytes + " compressed bytes); source originals retained");
    }
}
