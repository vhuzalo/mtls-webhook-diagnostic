# Arquitetura do Diagnóstico mTLS

## Visão Geral

O projeto foi desenhado para responder uma pergunta objetiva:

`o cliente remoto enviou ou não um certificado de cliente no handshake TLS?`

Para manter essa resposta auditável, o TLS termina no Nginx operado por você. O backend Spring Boot não recebe TLS diretamente. Ele recebe apenas HTTP interno com headers internos gerados pelo próprio Nginx.

## Componentes

### Cliente Externo

Pode ser qualquer integrador HTTPS, como Santander, outro banco, gateway ou sistema parceiro.

### Nginx

Papel:

- escutar `80` e `443`
- redirecionar `80` para `443`
- negociar TLS
- opcionalmente solicitar certificado cliente
- registrar evidências do handshake
- repassar ao backend um conjunto controlado de headers internos

### Backend Spring Boot

Papel:

- receber as chamadas já terminadas pelo Nginx
- responder JSON simples para facilitar teste
- consolidar no log a visão da requisição
- expor `health`, `webhook` e `inspect`

### Docker Compose

Papel:

- subir os serviços juntos
- isolar o backend atrás da rede interna
- montar certificados e logs em caminhos previsíveis

## Fluxo Técnico

1. O cliente abre conexão TLS com o Nginx.
2. O Nginx solicita certificado de cliente conforme `ssl_verify_client`.
3. O Nginx classifica o resultado em `PRESENT`, `ABSENT` ou `INVALID`.
4. O Nginx grava um access log JSON contendo:
   - horário
   - IP de origem
   - método
   - URI
   - resultado da verificação
   - subject
   - issuer
   - serial
   - validade
   - fingerprint
5. O Nginx faz proxy HTTP para o backend.
6. O backend gera ou reaproveita `requestId`.
7. O backend responde JSON com resumo do certificado.
8. O backend grava uma linha de auditoria por requisição.

## Fronteiras de Confiança

### Fronteira 1: internet para Nginx

Aqui ocorre o handshake TLS real que você quer inspecionar.

### Fronteira 2: Nginx para backend

Aqui não existe mais handshake TLS do cliente. Existem apenas headers internos gerados pelo Nginx.

Implicação:

- a verdade sobre o certificado cliente nasce no Nginx
- o backend apenas replica e organiza a evidência

## Decisão de Modos mTLS

### `optional_no_ca`

Mais útil para investigação inicial.

Vantagens:

- não bloqueia ausência de certificado
- permite observar subject, issuer, serial e fingerprint mesmo quando você ainda não tem a CA exata

Trade-off:

- não prova confiança contra uma cadeia específica

### `optional`

Bom para etapa intermediária.

Vantagens:

- ainda mantém o endpoint acessível sem certificado
- já tenta validar contra a CA configurada

Trade-off:

- depende de você conhecer e configurar a cadeia correta

### `on`

Modo de enforcement.

Vantagens:

- garante que somente clientes com certificado válido passem

Trade-off:

- requisições sem certificado ou com certificado fora da cadeia não chegam ao backend

## Por que Spring Boot

A escolha foi manter Java 17 + Spring Boot porque:

- atende sua preferência
- é simples de empacotar em container
- deixa o backend explícito, testável e fácil de manter
- evita uma mudança de stack desnecessária para este escopo

Para este diagnóstico, Node.js não traria ganho material suficiente para justificar troca.

## Observabilidade

### Nginx

Fonte principal de evidência do handshake.

Arquivo:

- `nginx/logs/mtls_access.log`

### Backend

Fonte secundária de correlação e resposta de aplicação.

Características:

- `requestId` no MDC
- log por requisição
- resumo do certificado
- headers principais

## Segurança Operacional

- não existem segredos hardcoded no código
- chaves privadas reais não são versionadas
- `.env` concentra a parametrização
- o backend não deve ser publicado fora da rede interna
- confiar em `X-Client-Cert-*` só é seguro se o Nginx continuar sendo o único gerador desses headers

## Arquivos-Chave

- `docker-compose.yml`: orquestra os serviços
- `nginx/templates/default.conf.template`: define TLS, mTLS, logs e proxy
- `scripts/gen-self-signed-cert.sh`: gera certificado do servidor
- `scripts/gen-demo-client-cert.sh`: gera cliente local de teste
- `src/main/java/.../DiagnosticController.java`: endpoints
- `src/main/java/.../AuditLoggingFilter.java`: auditoria no backend
- `src/main/java/.../ClientCertificateEvidenceResolver.java`: resolve o resumo do certificado propagado pelo Nginx
