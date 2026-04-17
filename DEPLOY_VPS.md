# Deploy em VPS Ubuntu 24.04 LTS

## Objetivo

Publicar a stack `Nginx + Spring Boot + Docker Compose` em uma VPS Ubuntu nova, sem depender de Azure.

## Pré-requisitos

- VPS Ubuntu 24.04 LTS
- acesso SSH com usuário root ou sudo
- portas `22`, `80` e `443` liberadas
- domínio apontando para a VPS se você quiser usar Let's Encrypt

## Passo 1: bootstrap inicial da VPS

Copie o projeto para a máquina ou apenas o script de bootstrap e execute como `root`:

```bash
chmod +x scripts/bootstrap-vps.sh
DEPLOY_USER=mtlsdiag ./scripts/bootstrap-vps.sh
```

O script:

- instala `git`, `openssl`, `ufw` e pré-requisitos
- instala Docker Engine
- instala Docker Compose plugin
- cria o usuário de deploy
- adiciona o usuário ao grupo `docker`
- libera `22`, `80` e `443` no UFW
- cria `/opt/mtls-webhook-diagnostic`

Se quiser já instalar a chave pública SSH do usuário de deploy:

```bash
DEPLOY_USER=mtlsdiag \
DEPLOY_PUBLIC_KEY_FILE=/root/sua-chave.pub \
./scripts/bootstrap-vps.sh
```

## Passo 2: clonar o repositório

Entre com o usuário de deploy:

```bash
sudo su - mtlsdiag
cd /opt/mtls-webhook-diagnostic
git clone <URL_DO_REPOSITORIO> .
```

## Passo 3: criar o `.env`

```bash
cp .env.example .env
```

Ajuste pelo menos:

```dotenv
SERVER_NAME=webhook.example.com
MTLS_VERIFY_CLIENT=optional_no_ca
```

## Passo 4: escolher estratégia de certificado do servidor

## Opção A: autoassinado

Use quando o objetivo é apenas uma prova técnica rápida.

```bash
./scripts/gen-self-signed-cert.sh webhook.example.com
./scripts/deploy.sh
```

Valide:

```bash
curl -k https://webhook.example.com/health
```

## Opção B: Let's Encrypt

Use quando o cliente remoto precisa confiar no certificado publicamente.

### 4.1 Ajuste o `.env`

```dotenv
SERVER_NAME=webhook.example.com
LETSENCRYPT_EMAIL=seu-email@example.com
```

### 4.2 Suba a stack base

```bash
./scripts/deploy.sh
```

### 4.3 Solicite o certificado

```bash
docker compose --env-file .env --profile letsencrypt run --rm certbot \
  certonly --webroot -w /var/www/certbot \
  -d webhook.example.com \
  --email seu-email@example.com \
  --agree-tos \
  --no-eff-email
```

### 4.4 Troque os caminhos do certificado no `.env`

```dotenv
TLS_CERT_PATH=/etc/letsencrypt/live/webhook.example.com/fullchain.pem
TLS_KEY_PATH=/etc/letsencrypt/live/webhook.example.com/privkey.pem
```

### 4.5 Reaplique

```bash
./scripts/redeploy.sh
```

### 4.6 Valide sem `-k`

```bash
curl https://webhook.example.com/health
```

## Passo 5: validar a publicação

### Verificar containers

```bash
docker compose --env-file .env ps
```

### Verificar logs

```bash
./scripts/logs.sh
./scripts/logs.sh nginx
./scripts/logs.sh backend
```

### Testar endpoint de inspeção

```bash
curl -k https://webhook.example.com/inspect
```

Se usar Let's Encrypt válido:

```bash
curl https://webhook.example.com/inspect
```

## Passo 6: testar cliente mTLS localmente na própria VPS

Gere um cliente de teste:

```bash
./scripts/gen-demo-client-cert.sh
```

Altere o `.env`:

```dotenv
MTLS_CLIENT_CA_PATH=/etc/nginx/client-ca/dev-local-client-ca.crt
MTLS_VERIFY_CLIENT=optional
```

Reaplique:

```bash
./scripts/redeploy.sh
```

Teste:

```bash
curl -k \
  --cert examples/dev-client/client.crt \
  --key examples/dev-client/client.key \
  https://webhook.example.com/inspect
```

## Passo 7: alternar para modo estrito

No `.env`:

```dotenv
MTLS_VERIFY_CLIENT=on
MTLS_CLIENT_CA_PATH=/etc/nginx/client-ca/dev-local-client-ca.crt
```

Reaplique:

```bash
./scripts/redeploy.sh
```

Sem certificado:

```bash
curl -k -i https://webhook.example.com/webhook
```

Com certificado:

```bash
curl -k -i \
  --cert examples/dev-client/client.crt \
  --key examples/dev-client/client.key \
  https://webhook.example.com/webhook
```

## Checklist Operacional

- DNS apontando para a VPS, quando aplicável
- UFW com `22`, `80` e `443` liberadas
- `.env` criado e revisado
- certificado do servidor existente
- Nginx escutando em `443`
- `/health` respondendo
- logs do Nginx gravando `clientCertStatus`
- logs do backend gravando `requestId` e resumo do certificado
- backend não exposto publicamente fora do Compose

## Comandos de Rotina

Atualizar stack:

```bash
git pull --ff-only
./scripts/redeploy.sh
```

Ver logs:

```bash
./scripts/logs.sh
```

Parar stack:

```bash
docker compose --env-file .env down
```

## Renovação de Let's Encrypt

Exemplo manual:

```bash
docker compose --env-file .env --profile letsencrypt run --rm certbot renew --webroot -w /var/www/certbot
./scripts/redeploy.sh
```

Em ambiente real, vale colocar isso em `cron` ou `systemd timer`.
