SHELL := /bin/bash

.PHONY: test build up down restart logs cert-self-signed cert-client-demo

test:
	mvn test

build:
	docker compose --env-file .env build

up:
	./scripts/deploy.sh

down:
	docker compose --env-file .env down

restart:
	./scripts/redeploy.sh

logs:
	./scripts/logs.sh

cert-self-signed:
	./scripts/gen-self-signed-cert.sh

cert-client-demo:
	./scripts/gen-demo-client-cert.sh
