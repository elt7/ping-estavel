# Ping Estável

Aplicativo Android nativo, ultraleve e sem anúncios, que mantém a latência de dados móveis e Wi-Fi estável com um keep-alive periódico de baixo overhead.

**Versão:** 1.0.0 (`versionCode` 1)

## Recursos

- Painel One UI com ping atual, média, mín/máx, jitter, perda e sparkline
- Serviço em primeiro plano (`specialUse`) compatível com Android 8–15
- Sonda TCP (porta 443, fallback 53) — sem root e sem ICMP
- Pausa automática no Wi-Fi quando o modo **Somente dados móveis** está ativo
- Reenvio imediato quando o ping ultrapassa o limiar de pico
- Tile de Configurações rápidas para iniciar/parar
- Tema Sistema / Claro / Escuro
- Interface em português (padrão) e inglês

## Permissões

Somente `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` e `POST_NOTIFICATIONS`.

## Compilar

Requisitos: JDK 17 e Android SDK 34.

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

O APK de release fica em `app/build/outputs/apk/release/`.

Assinatura opcional via variáveis:

- `PING_ESTAVEL_STORE_FILE`
- `PING_ESTAVEL_KEYSTORE_PASSWORD`
- `PING_ESTAVEL_KEY_ALIAS`
- `PING_ESTAVEL_KEY_PASSWORD`

Sem essas variáveis, o build de release local usa a chave de debug.

## CI

O workflow `.github/workflows/build-release.yml` executa testes, gera APKs, verifica a assinatura e, em `main`, publica a release `v1.0.0` se a tag ainda não existir.
