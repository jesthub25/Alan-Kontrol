package com.alankontrol.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class Dosyalar {

    private Dosyalar() {}

    /** Önce geçici dosyaya yazar: sunucu yazma sırasında çökse bile eski dosya sağlam kalır. */
    public static void guvenliYaz(Path dosya, String icerik) throws IOException {
        Files.createDirectories(dosya.getParent());
        Path gecici = dosya.resolveSibling(dosya.getFileName() + ".tmp");
        Files.write(gecici, icerik.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(gecici, dosya, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(gecici, dosya, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
