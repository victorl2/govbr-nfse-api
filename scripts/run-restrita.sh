#!/usr/bin/env bash
#
# Runs the service against PRODUÇÃO RESTRITA with the real e-CNPJ A1.
#
# With BWS_ACCESS_TOKEN exported, the e-CNPJ and its password come from
# Bitwarden Secrets Manager at startup (NFSE_CERT_P12_BASE64, NFSE_CERT_PASSWORD)
# and nothing is read from disk or the Keychain.
#
# Otherwise the certificate password is read from the macOS Keychain so it never appears
# in files, environment exports, or shell history. Store it once with:
#
#   security add-generic-password -a nfse -s nfse-cert -w
#
# (prompts for the password interactively). The certificate itself is expected
# at ~/.nfse/ecnpj.p12 (chmod 600) or wherever NFSE_CERT_PATH points.
#
set -euo pipefail

if [[ ! -f target/nfse.jar ]]; then
  echo "target/nfse.jar not found — run: mvn -DskipTests package" >&2
  exit 1
fi

if [[ -n "${BWS_ACCESS_TOKEN:-}" ]]; then
  exec env NFSE_PROFILE=restrita NFSE_BWS_ACCESS_TOKEN="$BWS_ACCESS_TOKEN" \
    java -jar target/nfse.jar
fi

CERT="${NFSE_CERT_PATH:-$HOME/.nfse/ecnpj.p12}"
if [[ ! -f "$CERT" ]]; then
  echo "certificate not found: $CERT" >&2
  exit 1
fi

PASS="$(security find-generic-password -a nfse -s nfse-cert -w)" || {
  echo "no Keychain entry — store the password first:" >&2
  echo "  security add-generic-password -a nfse -s nfse-cert -w" >&2
  exit 1
}

exec env NFSE_PROFILE=restrita NFSE_CERT_PATH="$CERT" NFSE_CERT_PASSWORD="$PASS" \
  java -jar target/nfse.jar
