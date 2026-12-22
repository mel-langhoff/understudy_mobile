package art.understudyitstechnically.mobile;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** A local transfer archive: only known, bounded files are read; no files are extracted. */
public final class CostumeTake {
    private static final int IMAGE_LIMIT = 16 * 1024 * 1024;
    private static final int META_LIMIT = 128 * 1024;
    private static final Set<String> IMAGES = new HashSet<>(Arrays.asList("source.png", "raw.png", "art.png"));
    private static final Set<String> META = new HashSet<>(Arrays.asList("take.json", "review.json"));
    private final Map<String, byte[]> files;
    private CostumeTake(Map<String, byte[]> files) { this.files = files; }

    public byte[] get(String name) { return files.get(name); }

    public static CostumeTake read(InputStream input) throws IOException {
        Map<String, byte[]> result = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(input))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory() || (!IMAGES.contains(name) && !META.contains(name))
                    || result.containsKey(name)) throw new IOException("Unexpected or repeated entry: " + name);
                int limit = IMAGES.contains(name) ? IMAGE_LIMIT : META_LIMIT;
                if (entry.getSize() > limit) throw new IOException("Entry too large: " + name);
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = zip.read(buffer)) != -1) {
                    if (data.size() + n > limit) throw new IOException("Entry too large: " + name);
                    data.write(buffer, 0, n);
                }
                byte[] bytes = data.toByteArray();
                if (bytes.length == 0) throw new IOException("Empty entry: " + name);
                if (IMAGES.contains(name) && !isPng(bytes)) throw new IOException("Expected PNG: " + name);
                result.put(name, bytes);
                zip.closeEntry();
            }
        }
        if (!result.keySet().containsAll(IMAGES) || !result.containsKey("take.json"))
            throw new IOException("Incomplete Windows Costume Department take.");
        return new CostumeTake(result);
    }

    private static boolean isPng(byte[] bytes) {
        byte[] sig = {(byte)137,80,78,71,13,10,26,10};
        if (bytes.length < 33) return false;
        for (int i=0; i<sig.length; i++) if(bytes[i]!=sig[i]) return false;
        return true;
    }
}
