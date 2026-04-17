# mtls-webhook-diagnostic

## Visão Geral

Este projeto expõe um endpoint HTTPS sob controle direto do seu Nginx para diagnosticar se um cliente externo envia ou não certificado de cliente em uma chamada HTTPS.

Arquitetura:

`Cliente externo -> Nginx HTTPS/mTLS -> Backend Spring Boot HTTP interno`

Objetivos principais:

- provar se o chamador remoto apresentou certificado de cliente
- registrar evidências claras em log
- manter o TLS terminando no Nginx, sem intermediários
- permitir modo inicial de diagnóstico sem bloquear ausência de certificado
- permitir troca posterior para modo estrito de mTLS
- simplificar execução local e deploy em VPS Ubuntu com Docker Compose

## O que o projeto entrega

- endpoint `https://<host>/webhook`
- endpoint `https://<host>/inspect`
- endpoint `https://<host>/health`
- backend em Java 17 + Spring Boot
- Nginx como terminador TLS/mTLS
- `docker-compose.yml`
- `Dockerfile`
- scripts de bootstrap, deploy, redeploy, logs e geração de certificados
- documentação operacional completa

## Estrutura do Repositório

```text
mtls-webhook-diagnostic/
├── .dockerignore
├── .env.example
├── .gitignore
├── ARCHITECTURE.md
├── DEPLOY_VPS.md
├── Dockerfile
├── Makefile
├── README.md
├── docker-compose.yml
├── nginx/
│   ├── certs/
│   ├── client-ca/
│   ├── letsencrypt/
│   ├── logs/
│   ├── templates/
│   │   └── default.conf.template
│   └── www/
├── scripts/
│   ├── bootstrap-vps.sh
│   ├── deploy.sh
│   ├── gen-demo-client-cert.sh
│   ├── gen-self-signed-cert.sh
│   ├── logs.sh
│   └── redeploy.sh
├── src/
│   ├── main/
│   │   ├── java/com/example/mtlsdiagnostic/
│   │   └── resources/
│   └── test/
└── pom.xml
```

## Componentes

### Nginx

Responsabilidades:

- terminar TLS
- solicitar certificado de cliente
- registrar variáveis do handshake e do certificado
- propagar headers internos e confiáveis para o backend
- alternar entre modo diagnóstico e estrito por variável de ambiente

### Backend Spring Boot

Responsabilidades:

- responder `200 OK` em `/webhook` e `/inspect` no modo diagnóstico
- devolver JSON simples com `requestId` e resumo do certificado
- registrar log de auditoria por requisição
- expor `GET /health`

### Docker Compose

Responsabilidades:

- subir `backend`, `nginx` e perfil opcional `certbot`
- facilitar execução local e em VPS
- padronizar montagem de certificados, logs e templates

## Fluxo da Requisição

1. O cliente externo estabelece a sessão TLS com o Nginx.
2. O Nginx solicita certificado de cliente conforme `MTLS_VERIFY_CLIENT`.
3. O Nginx registra no access log o resultado do handshake e os metadados do certificado.
4. O Nginx sobrescreve headers internos como `X-Client-Cert-Verify` e `X-Request-Id`.
5. O backend recebe apenas HTTP interno na rede Docker.
6. O backend devolve JSON com resumo do certificado e registra log de auditoria.

## Endpoints

### `GET /health`

Resposta esperada:

```json
{
  "status": "UP",
  "service": "mtls-webhook-diagnostic",
  "timestamp": "2026-04-17T15:40:00Z"
}
```

### `GET|POST|PUT|PATCH|DELETE|OPTIONS /webhook`

Resposta esperada:

```json
{
  "status": "ok",
  "timestamp": "2026-04-17T15:40:00Z",
  "requestId": "7c9e98d5-91a3-4f7e-8f06-89c3d9f120ac",
  "clientCertDetected": true,
  "clientCertSummary": {
    "status": "PRESENT",
    "present": true,
    "verifyResult": "SUCCESS",
    "subjectDn": "CN=Santander Client,O=Banco",
    "issuerDn": "CN=Santander CA,O=Banco",
    "serialNumber": "0123456789ABCDEF",
    "validFrom": "Apr 17 00:00:00 2026 GMT",
    "validTo": "Apr 17 23:59:59 2027 GMT",
    "fingerprint": "AA:BB:CC:DD"
  }
}
```

### `GET|POST|PUT|PATCH|DELETE|OPTIONS /inspect`

Mesmo contrato de `/webhook`, mas com informações adicionais úteis para teste:

- método
- path
- query string
- IP resolvido
- `X-Forwarded-For`
- host
- headers recebidos pelo backend

## Estratégia de Logs

## Evidência no Nginx

Arquivo:

- `nginx/logs/mtls_access.log`

Formato:

- JSON em uma linha por requisição

Campos principais:

- horário
- IP de origem
- método
- URI
- host
- `requestId`
- `clientCertStatus`
- `clientCertPresent`
- `clientCertVerify`
- `clientCertSubject`
- `clientCertIssuer`
- `clientCertSerial`
- `clientCertValidFrom`
- `clientCertValidTo`
- `clientCertFingerprint`

Exemplo:

```json
{"time":"2026-04-17T12:30:11-03:00","requestId":"662af8f9d0ab1d91fdbd9d480d1e8d31","remoteAddr":"203.0.113.10","forwardedFor":"","method":"POST","uri":"/webhook","status":200,"host":"webhook.example.com","requestLength":512,"bodyBytesSent":324,"requestTime":"0.011","userAgent":"curl/8.5.0","contentType":"application/json","sslProtocol":"TLSv1.3","sslCipher":"TLS_AES_256_GCM_SHA384","clientCertStatus":"PRESENT","clientCertPresent":"true","clientCertVerify":"SUCCESS","clientCertSubject":"CN=Santander Client,O=Banco","clientCertIssuer":"CN=Santander CA,O=Banco","clientCertSerial":"0123456789ABCDEF","clientCertValidFrom":"Apr 17 00:00:00 2026 GMT","clientCertValidTo":"Apr 17 23:59:59 2027 GMT","clientCertFingerprint":"AA:BB:CC:DD"}
```

## Evidência no Backend

Saída em `docker compose logs backend`:

```text
2026-04-17T12:30:11.127-03:00 level=INFO  requestId=662af8f9d0ab1d91fdbd9d480d1e8d31 logger=c.e.m.filter.AuditLoggingFilter - audit requestId=662af8f9d0ab1d91fdbd9d480d1e8d31 method=POST path=/webhook status=200 remoteIp=203.0.113.10 forwardedFor=203.0.113.10 host=webhook.example.com certStatus=PRESENT certPresent=true certVerify=SUCCESS certSubject="CN=Santander Client,O=Banco" certIssuer="CN=Santander CA,O=Banco" certSerial=0123456789ABCDEF certValidFrom="Apr 17 00:00:00 2026 GMT" certValidTo="Apr 17 23:59:59 2027 GMT" certFingerprint=AA:BB:CC:DD durationMs=11 headers={"Content-Type":"application/json","Host":"webhook.example.com","User-Agent":"curl/8.5.0","X-Client-Cert-Status":"PRESENT","X-Client-Cert-Verify":"SUCCESS","X-Forwarded-For":"203.0.113.10","X-Forwarded-Proto":"https","X-Request-Id":"662af8f9d0ab1d91fdbd9d480d1e8d31"}
```

## Classificação de Certificado

### `PRESENT`

O Nginx viu um certificado de cliente e o resultado reportado foi `SUCCESS`.

### `ABSENT`

O handshake prosseguiu sem certificado de cliente.

### `INVALID`

O Nginx recebeu certificado, mas o resultado de verificação não foi `SUCCESS`.

Observação importante:

- no modo `optional_no_ca`, você consegue comprovar a presença do certificado e seus metadados mesmo sem exigir cadeia confiável
- no modo `optional` ou `on`, a classificação depende da CA configurada em `MTLS_CLIENT_CA_PATH`

## Headers Internos Propagados pelo Nginx

O backend confia apenas nos headers sobrescritos pelo próprio Nginx:

- `X-Request-Id`
- `X-Forwarded-For`
- `X-Real-IP`
- `X-Forwarded-Proto`
- `X-Client-Cert-Present`
- `X-Client-Cert-Status`
- `X-Client-Cert-Verify`
- `X-Client-Cert-Subject`
- `X-Client-Cert-Issuer`
- `X-Client-Cert-Serial`
- `X-Client-Cert-Valid-From`
- `X-Client-Cert-Valid-To`
- `X-Client-Cert-Fingerprint`

Esses headers são confiáveis somente porque:

- o backend não deve ser exposto diretamente à internet
- o Nginx termina o TLS e sobrescreve esses valores
- a comunicação backend ocorre apenas na rede interna do Compose

Se o backend for exposto diretamente ou colocado atrás de outro proxy fora do seu controle, essa suposição deixa de ser segura.

## Modos de mTLS

### Modo diagnóstico padrão

`MTLS_VERIFY_CLIENT=optional_no_ca`

Comportamento:

- o Nginx solicita certificado de cliente
- a ausência de certificado não bloqueia a requisição
- o objetivo é diagnosticar presença, subject, issuer, serial e fingerprint
- útil quando você ainda não tem a cadeia de confiança do emissor remoto

### Modo diagnóstico com validação por CA

`MTLS_VERIFY_CLIENT=optional`

Comportamento:

- o Nginx solicita certificado de cliente
- a ausência de certificado não bloqueia a requisição
- a verificação usa a CA apontada por `MTLS_CLIENT_CA_PATH`
- útil quando você quer manter o endpoint acessível, mas já quer avaliar validade/trust

### Modo estrito

`MTLS_VERIFY_CLIENT=on`

Comportamento:

- o Nginx exige certificado de cliente válido
- requisições sem certificado ou com certificado inválido não chegam ao backend
- o Nginx retorna erro e registra a tentativa nos logs

## Preparação Rápida para Rodar Localmente

### 1. Copiar variáveis de ambiente

```bash
cp .env.example .env
```

### 2. Gerar certificado HTTPS self-signed do servidor

```bash
./scripts/gen-self-signed-cert.sh localhost
```

Arquivos gerados:

- `nginx/certs/tls.crt`
- `nginx/certs/tls.key`

### 3. Subir a stack

```bash
./scripts/deploy.sh
```

Ou:

```bash
make up
```

### 4. Verificar saúde

```bash
curl -k https://localhost/health
```

## Testes com curl

### Teste 1: sem certificado cliente

```bash
curl -k https://localhost/inspect
```

Resultado esperado:

- `clientCertDetected=false`
- `clientCertSummary.status=ABSENT`

### Teste 2: webhook simples sem certificado

```bash
curl -k \
  -X POST https://localhost/webhook \
  -H 'Content-Type: application/json' \
  -d '{"event":"diagnostic-ping"}'
```

Resultado esperado:

- HTTP `200`
- log no Nginx indicando `ABSENT`
- log no backend com `certStatus=ABSENT`

### Teste 3: gerar cliente local de teste

```bash
./scripts/gen-demo-client-cert.sh
```

Depois ajuste o `.env`:

```dotenv
MTLS_CLIENT_CA_PATH=/etc/nginx/client-ca/dev-local-client-ca.crt
MTLS_VERIFY_CLIENT=optional
```

Reaplique:

```bash
./scripts/redeploy.sh
```

### Teste 4: chamar com certificado cliente local

```bash
curl -k \
  --cert examples/dev-client/client.crt \
  --key examples/dev-client/client.key \
  https://localhost/inspect
```

Resultado esperado:

- `clientCertDetected=true`
- `clientCertSummary.status=PRESENT`
- subject/issuer/serial preenchidos

### Teste 5: modo estrito

Ajuste o `.env`:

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
curl -k -i https://localhost/webhook
```

Com certificado válido:

```bash
curl -k -i \
  --cert examples/dev-client/client.crt \
  --key examples/dev-client/client.key \
  https://localhost/webhook
```

## Comandos Operacionais

### Build e testes

```bash
mvn test
```

### Subir ou atualizar

```bash
./scripts/deploy.sh
./scripts/redeploy.sh
```

### Acompanhar logs

```bash
./scripts/logs.sh
./scripts/logs.sh nginx
./scripts/logs.sh backend
```

### Derrubar stack

```bash
docker compose --env-file .env down
```

## Publicação em VPS Ubuntu

O fluxo completo está em [DEPLOY_VPS.md](DEPLOY_VPS.md), mas o resumo operacional é:

1. Subir uma VPS Ubuntu 24.04 LTS.
2. Apontar DNS, se houver domínio público.
3. Executar `scripts/bootstrap-vps.sh` como root.
4. Fazer login com o usuário de deploy.
5. Clonar o repositório em `/opt/mtls-webhook-diagnostic`.
6. Criar `.env`.
7. Escolher entre certificado self-signed ou Let's Encrypt.
8. Executar `./scripts/deploy.sh`.
9. Validar `https://<host>/health`.
10. Apontar a URL ao sistema externo.

## Caminho 1: certificado autoassinado

Mais rápido para prova técnica inicial.

Passos:

```bash
cp .env.example .env
./scripts/gen-self-signed-cert.sh webhook.example.com
./scripts/deploy.sh
```

Vantagens:

- rápido
- sem depender de domínio público
- suficiente para diagnosticar se o chamador enviou certificado

Limites:

- clientes externos podem rejeitar certificado autoassinado
- não é o melhor caminho para integração produtiva

## Caminho 2: Let's Encrypt

Mais próximo do cenário real.

Pré-requisitos:

- domínio apontando para a VPS
- portas `80` e `443` abertas

Passos:

1. Suba a stack inicialmente com `.env` configurado para o domínio.
2. Solicite o certificado:

```bash
docker compose --env-file .env up -d nginx backend
docker compose --env-file .env --profile letsencrypt run --rm certbot \
  certonly --webroot -w /var/www/certbot \
  -d webhook.example.com \
  --email seu-email@example.com \
  --agree-tos \
  --no-eff-email
```

3. Atualize o `.env`:

```dotenv
SERVER_NAME=webhook.example.com
TLS_CERT_PATH=/etc/letsencrypt/live/webhook.example.com/fullchain.pem
TLS_KEY_PATH=/etc/letsencrypt/live/webhook.example.com/privkey.pem
```

4. Reaplique:

```bash
./scripts/redeploy.sh
```

## Exemplo de Resposta para Diagnóstico

Sem certificado:

```json
{
  "status": "ok",
  "timestamp": "2026-04-17T15:40:00Z",
  "requestId": "req-no-cert",
  "clientCertDetected": false,
  "clientCertSummary": {
    "status": "ABSENT",
    "present": false,
    "verifyResult": "NONE",
    "subjectDn": null,
    "issuerDn": null,
    "serialNumber": null,
    "validFrom": null,
    "validTo": null,
    "fingerprint": null
  }
}
```

Com certificado:

```json
{
  "status": "ok",
  "timestamp": "2026-04-17T15:40:00Z",
  "requestId": "req-present-cert",
  "clientCertDetected": true,
  "clientCertSummary": {
    "status": "PRESENT",
    "present": true,
    "verifyResult": "SUCCESS",
    "subjectDn": "CN=Santander Client,O=Banco",
    "issuerDn": "CN=Santander CA,O=Banco",
    "serialNumber": "0123456789ABCDEF",
    "validFrom": "Apr 17 00:00:00 2026 GMT",
    "validTo": "Apr 17 23:59:59 2027 GMT",
    "fingerprint": "AA:BB:CC:DD"
  }
}
```

## Limites e Considerações de Segurança

- o backend não verifica diretamente o certificado; ele consome evidências propagadas pelo Nginx controlado por você
- se o emissor remoto usar cadeia privada e você não a configurar, o modo `optional_no_ca` ainda ajuda a provar presença, mas não confiança
- em modo estrito, certificados ausentes ou inválidos podem ser barrados no Nginx antes de qualquer lógica de aplicação
- não comite `.env`, chaves privadas ou certificados reais
- se a VPS estiver atrás de outro balanceador TLS, você perde visibilidade do handshake original

## Troubleshooting

### Nginx não sobe

Verifique:

- existência de `nginx/certs/tls.crt` e `nginx/certs/tls.key`
- valor correto de `TLS_CERT_PATH`
- valor correto de `MTLS_CLIENT_CA_PATH`

Comando:

```bash
docker compose --env-file .env logs nginx
```

### Backend não recebe requisição

Verifique:

- `docker compose --env-file .env ps`
- `docker compose --env-file .env logs backend`
- se o Nginx está proxyando para `backend:8080`

### Certificado aparece como `INVALID`

Possíveis motivos:

- você está em `optional_no_ca` e não configurou a CA real do cliente
- a cadeia emissora não bate com `MTLS_CLIENT_CA_PATH`
- o certificado está expirado ou incompleto

### Certificado continua `ABSENT`

Possíveis motivos:

- o cliente remoto realmente não envia certificado
- o chamador está passando por um intermediário que termina TLS antes de chegar à sua VPS
- o cliente só envia certificado para um hostname específico ou para uma cadeia confiável

## Referências Adicionais

- [ARCHITECTURE.md](ARCHITECTURE.md)
- [DEPLOY_VPS.md](DEPLOY_VPS.md)
