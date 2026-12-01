package br.com.nfse.config;

import br.com.nfse.signing.SignatureAlgorithm;

import java.time.Duration;

/**
 * All NFS-e integration settings. Built by {@link Settings#fromEnvironment()} —
 * the profile (local / restrita / producao) fixes the environment-specific
 * values, and only the certificate and optional overrides come from env vars.
 */
public record NfseProperties(
        Environment environment,
        int tpAmb,
        String sefinBaseUrl,
        String adnBaseUrl,
        boolean connectivityCheckOnStartup,
        Certificate certificate,
        Signature signature,
        Http http
) {
    /**
     * @param path     the keystore file; ignored when {@code base64} is set
     * @param password the keystore password
     * @param type     the keystore type, PKCS12 by default
     * @param base64   the keystore itself, base64-encoded, when it comes from
     *                 Bitwarden instead of a file; null otherwise
     */
    public record Certificate(String path, String password, String type, String base64) {

        public Certificate(String path, String password, String type) {
            this(path, password, type, null);
        }

        /** Where the keystore came from, for logs. Never the contents. */
        public String source() {
            return base64 != null ? "NFSE_CERT_P12_BASE64" : path;
        }

        @Override
        public String toString() {
            return "Certificate[source=" + source() + ", type=" + typeOrDefault() + "]";
        }

        public String typeOrDefault() {
            return (type == null || type.isBlank()) ? "PKCS12" : type;
        }
    }

    public record Signature(SignatureAlgorithm algorithm) {
        public SignatureAlgorithm algorithmOrDefault() {
            return algorithm == null ? SignatureAlgorithm.RSA_SHA256 : algorithm;
        }
    }

    public record Http(Duration connectTimeout, Duration readTimeout) {
        public Duration connectTimeoutOrDefault() {
            return connectTimeout == null ? Duration.ofSeconds(10) : connectTimeout;
        }
        public Duration readTimeoutOrDefault() {
            return readTimeout == null ? Duration.ofSeconds(60) : readTimeout;
        }
    }

    public Http httpOrDefault() {
        return http == null ? new Http(null, null) : http;
    }
}
