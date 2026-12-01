package br.com.nfse.config;

import io.github.victorl2.bwsm.BitwardenException;
import io.github.victorl2.bwsm.Secret;
import io.github.victorl2.bwsm.SecretsManagerClient;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Settings fetched from Bitwarden Secrets Manager, so the e-CNPJ and its
 * password live in the vault instead of on disk.
 *
 * <p>Opt-in through {@code NFSE_BWS_ACCESS_TOKEN}, not the {@code BWS_ACCESS_TOKEN}
 * that {@code bws} reads: a token exported in a developer's shell must not make
 * {@code mvn test} reach into the real vault. When set, every secret whose name
 * starts with {@code NFSE_} is fetched once, at startup, and answers for the
 * environment variable of the same name. A real environment variable always
 * wins, so a single value can still be overridden locally.
 *
 * <p>Startup fails if the token is set but the vault cannot be read. Running with
 * the dummy certificate because Bitwarden was unreachable would be worse than
 * not running.
 */
final class BitwardenSecrets {

    static final String TOKEN_VARIABLE = "NFSE_BWS_ACCESS_TOKEN";
    /** Optional: only take secrets from this project, when the token sees several. */
    static final String PROJECT_VARIABLE = "NFSE_BWS_PROJECT_ID";
    static final String PREFIX = "NFSE_";

    private BitwardenSecrets() {
    }

    static Map<String, String> load() {
        String token = System.getenv(TOKEN_VARIABLE);
        if (token == null || token.isBlank()) {
            return Map.of();
        }
        String project = System.getenv(PROJECT_VARIABLE);
        SecretsManagerClient.Builder builder = SecretsManagerClient.builder().accessToken(token);
        String server = System.getenv(SecretsManagerClient.ENV_SERVER_URL);
        if (server != null && !server.isBlank()) {
            builder.serverUrl(server);
        }
        try (SecretsManagerClient client = builder.build()) {
            return select(client.secrets().sync(null).secrets(), PREFIX,
                    project == null || project.isBlank() ? null : UUID.fromString(project.strip()));
        } catch (BitwardenException e) {
            throw new IllegalStateException("Could not load settings from Bitwarden Secrets Manager ("
                    + TOKEN_VARIABLE + " is set): " + e.getMessage(), e);
        }
    }

    /**
     * The secrets this service reads: names with the service's prefix, from the
     * given project if one is named. Two secrets with the same name are refused
     * rather than resolved by whichever the server listed last.
     */
    static Map<String, String> select(Collection<Secret> secrets, String prefix, UUID project) {
        Map<String, String> out = new TreeMap<>();
        for (Secret secret : secrets) {
            String name = secret.key();
            if (name == null || !name.startsWith(prefix) || name.startsWith(prefix + "BWS_")) {
                continue;
            }
            if (project != null && !project.equals(secret.projectId())) {
                continue;
            }
            if (out.put(name, secret.value()) != null) {
                throw new IllegalStateException("Bitwarden has more than one secret named '" + name
                        + "'. Delete the extra one, or set " + PROJECT_VARIABLE + " to pick a project.");
            }
        }
        return out;
    }
}
