package com.mhtmlunpacker.app;

import java.io.File;
import java.io.FilenameFilter;
import java.util.Locale;

public final class MainActivity$$ExternalSyntheticLambda15 implements FilenameFilter {
    @Override // java.io.FilenameFilter
    public final boolean accept(File file, String str) {
        return str.toLowerCase(Locale.ROOT).endsWith(".zip");
    }
}
