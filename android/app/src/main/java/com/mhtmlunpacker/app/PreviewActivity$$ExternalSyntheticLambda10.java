package com.mhtmlunpacker.app;

import java.io.File;

public final class PreviewActivity$$ExternalSyntheticLambda10 implements Runnable {
    public final PreviewActivity f$0;
    public final String f$1;
    public final File f$2;

    public PreviewActivity$$ExternalSyntheticLambda10(PreviewActivity previewActivity, String str, File file) {
        this.f$0 = previewActivity;
        this.f$1 = str;
        this.f$2 = file;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$loadPreview$3(this.f$1, this.f$2);
    }
}
