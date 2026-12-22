package com.mhtmlunpacker.app;

import android.net.Uri;

public final class PreviewActivity$$ExternalSyntheticLambda6 implements Runnable {
    public final PreviewActivity f$0;
    public final Uri f$1;

    public PreviewActivity$$ExternalSyntheticLambda6(PreviewActivity previewActivity, Uri uri) {
        this.f$0 = previewActivity;
        this.f$1 = uri;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.lambda$loadPreview$5(this.f$1);
    }
}
