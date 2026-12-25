import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.List;

/** Aligns, signs and verifies the APK with Google's apksig library. */
public class Sign {
    public static void main(String[] a) throws Exception {
        KeyStore keys = KeyStore.getInstance("PKCS12");
        try (FileInputStream in = new FileInputStream(a[0])) {
            keys.load(in, "android".toCharArray());
        }
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder("key",
                (PrivateKey) keys.getKey("key", "android".toCharArray()),
                List.of((X509Certificate) keys.getCertificate("key"))).build();
        new ApkSigner.Builder(List.of(signer)).setInputApk(new File(a[1]))
                .setOutputApk(new File(a[2])).setMinSdkVersion(33).build().sign();
        ApkVerifier.Result result = new ApkVerifier.Builder(new File(a[2])).setMinCheckedPlatformVersion(33).build().verify();
        System.out.println("signature verified: " + result.isVerified() + " " + result.getErrors());
        if (!result.isVerified()) System.exit(1);
    }
}
