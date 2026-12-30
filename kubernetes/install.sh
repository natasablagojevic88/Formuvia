#!/usr/bin/env bash
# Puts Formuvia with its database on a Kubernetes cluster, or applies a changed .env.
#   ./install.sh            installs
#   ./install.sh --show     only prints what would be applied, without the passwords
# With k3s and no kubectl of its own: KUBECTL="k3s kubectl" ./install.sh
set -euo pipefail
cd "$(dirname "$0")"

KUBECTL="${KUBECTL:-kubectl}"
fail() { echo "$*" >&2; exit 1; }

[ -f .env ] || fail "There is no .env: copy .env.example to .env and fill it in."
command -v envsubst >/dev/null || fail "envsubst is missing: install the package gettext-base (Debian, Ubuntu) or gettext."

set -a
. ./.env
set +a

for name in HOST DB_PASSWORD ADMIN_PASSWORD HTTPS_PORT APP_PORT NAMESPACE DB_NAME DB_USER \
	DB_STORAGE FILES_STORAGE APP_IMAGE APP_HOSTNAME TZ APP_MEMORY; do
	[ -n "${!name:-}" ] || fail "Fill in $name in .env."
done
if [ -n "${CERT_FILE:-}${KEY_FILE:-}" ]; then
	[ -f "${CERT_FILE:-}" ] && [ -f "${KEY_FILE:-}" ] || fail "CERT_FILE or KEY_FILE does not exist."
	STS_SECONDS=31536000
else
	command -v openssl >/dev/null || fail "openssl is missing: install the package openssl."
	# "only https from now on" would leave no way past the warning about the certificate
	STS_SECONDS=0
fi

# ---------------------------------------------------------------- values worked out from .env
APP_URL="https://$HOST"
[ "$HTTPS_PORT" = 443 ] || APP_URL="$APP_URL:$HTTPS_PORT"

STORAGE_CLASS_LINE="# the default StorageClass"
[ -z "${STORAGE_CLASS:-}" ] || STORAGE_CLASS_LINE="storageClassName: \"$STORAGE_CLASS\""

MIDDLEWARES="$NAMESPACE-formuvia-headers@kubernetescrd,$NAMESPACE-formuvia-compress@kubernetescrd"
CLIENT_AUTH=NoClientCert
if [ "${CLIENT_CERT:-false}" = true ]; then
	MIDDLEWARES="$MIDDLEWARES,$NAMESPACE-formuvia-client-cert@kubernetescrd"
	CLIENT_AUTH=RequestClientCert # asks, does not require, does not check the issuer
fi
export APP_URL STORAGE_CLASS_LINE STS_SECONDS MIDDLEWARES CLIENT_AUTH

# the passwords are not in formuvia.yaml: they go into the Secret below
render() { envsubst <formuvia.yaml; }

if [ "${1:-}" = --show ]; then
	render
	exit 0
fi

# ---------------------------------------------------------------- what the cluster has to have
$KUBECTL get crd middlewares.traefik.io >/dev/null || fail "Traefik was not found in the cluster (or the cluster does not answer)."

# ---------------------------------------------------------------- namespace, passwords, certificate
apply() { $KUBECTL apply -f -; }
$KUBECTL create namespace "$NAMESPACE" --dry-run=client -o yaml | apply
encode() { printf %s "$1" | base64 | tr -d '\n'; }
apply <<END
apiVersion: v1
kind: Secret
metadata:
  name: formuvia
  namespace: $NAMESPACE
data:
  database.password: $(encode "$DB_PASSWORD")
  admin.default.password: $(encode "$ADMIN_PASSWORD")
END

save_certificate() {
	$KUBECTL -n "$NAMESPACE" create secret tls formuvia-tls --cert="$1" --key="$2" --dry-run=client -o yaml | apply
}
# the certificate in the cluster is for HOST and is good for 30 more days
certificate_is_good() {
	local pem
	pem="$($KUBECTL -n "$NAMESPACE" get secret formuvia-tls -o 'jsonpath={.data.tls\.crt}' 2>/dev/null | base64 -d)" || return 1
	[ -n "$pem" ] || return 1
	openssl x509 -noout -checkend 2592000 <<<"$pem" >/dev/null 2>&1 || return 1
	openssl x509 -noout -checkhost "$HOST" <<<"$pem" 2>/dev/null | grep -q "does match"
}
if [ -n "${CERT_FILE:-}" ]; then
	save_certificate "$CERT_FILE" "$KEY_FILE"
elif ! certificate_is_good; then
	folder="$(mktemp -d)"
	trap 'rm -rf "$folder"' EXIT
	# 825 days is the most that Apple devices accept
	openssl req -x509 -newkey rsa:2048 -nodes -days 825 -subj "/CN=Formuvia" \
		-addext "subjectAltName=DNS:$HOST" -addext "extendedKeyUsage=serverAuth" \
		-keyout "$folder/tls.key" -out "$folder/tls.crt" 2>/dev/null || fail "openssl could not make the certificate."
	save_certificate "$folder/tls.crt" "$folder/tls.key"
fi

# ---------------------------------------------------------------- everything else
render | apply

$KUBECTL -n "$NAMESPACE" rollout status deploy/formuvia-db --timeout=5m
$KUBECTL -n "$NAMESPACE" rollout status deploy/formuvia --timeout=10m
echo "Formuvia is at $APP_URL/ - sign in as admin."
