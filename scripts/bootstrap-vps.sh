#!/usr/bin/env bash
set -euo pipefail

DEPLOY_USER="${DEPLOY_USER:-mtlsdiag}"
DEPLOY_HOME="/home/${DEPLOY_USER}"
DEPLOY_PUBLIC_KEY_FILE="${DEPLOY_PUBLIC_KEY_FILE:-}"

if [[ "$(id -u)" -ne 0 ]]; then
    echo "Execute este script como root."
    exit 1
fi

export DEBIAN_FRONTEND=noninteractive

apt-get update
apt-get install -y ca-certificates curl git gnupg lsb-release openssl ufw

install -m 0755 -d /etc/apt/keyrings
if [[ ! -f /etc/apt/keyrings/docker.asc ]]; then
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
fi

ARCH="$(dpkg --print-architecture)"
CODENAME="$(. /etc/os-release && echo "$VERSION_CODENAME")"

cat > /etc/apt/sources.list.d/docker.list <<EOF
deb [arch=${ARCH} signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu ${CODENAME} stable
EOF

apt-get update
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

if ! id "$DEPLOY_USER" >/dev/null 2>&1; then
    adduser --disabled-password --gecos "" "$DEPLOY_USER"
fi

usermod -aG docker "$DEPLOY_USER"

if [[ -n "$DEPLOY_PUBLIC_KEY_FILE" && -f "$DEPLOY_PUBLIC_KEY_FILE" ]]; then
    install -d -m 0700 -o "$DEPLOY_USER" -g "$DEPLOY_USER" "$DEPLOY_HOME/.ssh"
    install -m 0600 -o "$DEPLOY_USER" -g "$DEPLOY_USER" "$DEPLOY_PUBLIC_KEY_FILE" "$DEPLOY_HOME/.ssh/authorized_keys"
fi

install -d -m 0755 -o "$DEPLOY_USER" -g "$DEPLOY_USER" /opt/mtls-webhook-diagnostic

ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable

systemctl enable docker
systemctl restart docker

echo "Bootstrap concluído."
echo "Usuário de deploy: $DEPLOY_USER"
echo "Diretório sugerido para o projeto: /opt/mtls-webhook-diagnostic"
