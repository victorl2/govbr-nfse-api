package br.com.nfse.config;

import io.github.victorl2.bwsm.Secret;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BitwardenSecretsTest {

    private static final UUID PERSONAL = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    private static Secret secret(String key, String value, UUID project) {
        return new Secret(UUID.randomUUID(), UUID.randomUUID(), project, key, value, "", null, null);
    }

    @Test
    void takesOnlyThisServicesSecrets() {
        Map<String, String> picked = BitwardenSecrets.select(List.of(
                secret("NFSE_CERT_P12_BASE64", "p12", PERSONAL),
                secret("NFSE_CERT_PASSWORD", "pw", PERSONAL),
                secret("INTER_CLIENT_SECRET", "not ours", PERSONAL),
                secret("nfse_lowercase", "not ours", PERSONAL)), "NFSE_", null);
        assertEquals(Map.of("NFSE_CERT_P12_BASE64", "p12", "NFSE_CERT_PASSWORD", "pw"), picked);
    }

    @Test
    void neverTakesItsOwnTokenVariables() {
        Map<String, String> picked = BitwardenSecrets.select(List.of(
                secret("NFSE_BWS_ACCESS_TOKEN", "x", PERSONAL),
                secret("NFSE_BWS_PROJECT_ID", "x", PERSONAL)), "NFSE_", null);
        assertTrue(picked.isEmpty());
    }

    @Test
    void canBeNarrowedToOneProject() {
        Map<String, String> picked = BitwardenSecrets.select(List.of(
                secret("NFSE_CERT_PASSWORD", "mine", PERSONAL),
                secret("NFSE_CERT_PASSWORD", "theirs", OTHER)), "NFSE_", PERSONAL);
        assertEquals(Map.of("NFSE_CERT_PASSWORD", "mine"), picked);
    }

    @Test
    void refusesDuplicateNamesInsteadOfPickingOne() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> BitwardenSecrets.select(List.of(
                secret("NFSE_CERT_PASSWORD", "a", PERSONAL),
                secret("NFSE_CERT_PASSWORD", "b", OTHER)), "NFSE_", null));
        assertTrue(e.getMessage().contains("NFSE_CERT_PASSWORD"));
        assertFalse(e.getMessage().contains("\"a\""));
    }

    @Test
    void withoutATokenNothingIsFetched() {
        // The test JVM must not reach the vault: the opt-in variable is not the
        // BWS_ACCESS_TOKEN a developer's shell may export.
        org.junit.jupiter.api.Assumptions.assumeTrue(System.getenv(BitwardenSecrets.TOKEN_VARIABLE) == null);
        assertTrue(BitwardenSecrets.load().isEmpty());
    }
}
