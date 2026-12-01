package br.com.nfse.certificate;

import br.com.nfse.config.Environment;
import br.com.nfse.config.NfseProperties;
import br.com.nfse.signing.SignatureAlgorithm;
import br.com.nfse.testsupport.DryRunTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The keystore arrives either as a file or, from Bitwarden, as base64 text. Both
 * must yield the same key material, and the base64 path must never need a file.
 */
class CertificateLoaderTest {

    @TempDir
    static Path dir;
    static Path p12;

    @BeforeAll
    static void cert() throws Exception {
        p12 = DryRunTestSupport.generateDummyCert(dir);
    }

    private static NfseProperties props(NfseProperties.Certificate cert) {
        return new NfseProperties(Environment.LOCAL, 2, "http://localhost", "http://localhost", false, cert,
                new NfseProperties.Signature(SignatureAlgorithm.RSA_SHA256), new NfseProperties.Http(null, null));
    }

    @Test
    void loadsTheSameKeyFromBase64AsFromTheFile() throws Exception {
        KeyMaterial fromFile = new CertificateLoader(props(
                new NfseProperties.Certificate(p12.toString(), "changeit", "PKCS12"))).load();
        String base64 = Base64.getEncoder().encodeToString(Files.readAllBytes(p12));
        KeyMaterial fromBase64 = new CertificateLoader(props(
                new NfseProperties.Certificate("does/not/exist.p12", "changeit", "PKCS12", base64))).load();

        assertEquals(fromFile.certificate(), fromBase64.certificate());
        assertEquals(fromFile.privateKey(), fromBase64.privateKey());
    }

    @Test
    void acceptsBase64WrappedOnLinesLikeGnuBase64Prints() throws Exception {
        String wrapped = Base64.getMimeEncoder().encodeToString(Files.readAllBytes(p12)) + "\n";
        assertTrue(wrapped.contains("\r\n"));
        KeyMaterial material = new CertificateLoader(props(
                new NfseProperties.Certificate(null, "changeit", "PKCS12", wrapped))).load();
        assertTrue(material.keyStore().isKeyEntry(material.alias()));
    }

    @Test
    void aWrongPasswordNamesTheSourceButNotTheSecret() throws Exception {
        String base64 = Base64.getEncoder().encodeToString(Files.readAllBytes(p12));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> new CertificateLoader(props(
                new NfseProperties.Certificate(null, "wrong", "PKCS12", base64))).load());
        assertTrue(e.getMessage().contains("NFSE_CERT_P12_BASE64"));
        assertFalse(e.getMessage().contains(base64.substring(0, 20)));
    }

    @Test
    void invalidBase64IsReportedAsSuch() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> new CertificateLoader(props(
                new NfseProperties.Certificate(null, "changeit", "PKCS12", "%%% not base64 %%%"))).load());
        assertTrue(e.getMessage().contains("not valid base64"));
    }

    @Test
    void aMissingFileStillPointsAtTheOptions() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> new CertificateLoader(props(
                new NfseProperties.Certificate(dir.resolve("missing.p12").toString(), "changeit", "PKCS12"))).load());
        assertTrue(e.getMessage().contains("NFSE_BWS_ACCESS_TOKEN"));
    }

    @Test
    void toStringNeverIncludesTheKeystore() {
        NfseProperties.Certificate cert = new NfseProperties.Certificate(null, "pw", "PKCS12", "QUJDREVGRw==");
        assertFalse(cert.toString().contains("QUJDREVGRw"));
        assertFalse(cert.toString().contains("pw"));
    }
}
