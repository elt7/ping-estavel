# Ping Estável

Aplicativo Android nativo, ultraleve e sem anúncios, que mantém a latência de dados móveis e Wi-Fi estável com um keep-alive periódico de baixo overhead.

**Versão:** 1.0.2 (`versionCode` 3)

## Recursos

- Painel One UI com ping atual, média, mín/máx, jitter, perda e sparkline
- Serviço em primeiro plano (`specialUse`) compatível com Android 8–15
- Sonda TCP (porta 443, fallback 53) — sem root e sem ICMP
- Pausa automática no Wi-Fi quando o modo **Somente dados móveis** está ativo
- Reenvio imediato em picos durante a medição normal
- Tile de Configurações rápidas para iniciar/parar
- Tema Sistema / Claro / Escuro
- Interface em português (padrão) e inglês

## Medição adaptativa

A adaptação é automática. O intervalo escolhido no painel fica salvo e volta a valer assim que a tela estiver ativa, a economia de bateria estiver desativada e a rede estiver disponível.

| Condição | Comportamento |
|---|---|
| Tela ativa e sem economia | Intervalo escolhido, de 1 a 15 segundos |
| Tela apagada | 30 segundos |
| Economia de bateria, inclusive com a tela apagada | 60 segundos |
| Sem internet validada pelo Android | Sem sondas TCP. Verificação local após 30, 60, 120, 240 e depois a cada 300 segundos |
| Wi-Fi em “Somente dados móveis” | Sondas pausadas |

O serviço acompanha os eventos do Android para antecipar a retomada sem esperar o próximo temporizador. A espera progressiva recomeça a cada desconexão. Enquanto a tela está apagada ou a economia está ativa, os picos não geram uma segunda conexão. Períodos sem sonda não entram como perda de pacotes.

Os intervalos contam a partir do fim da medição. O Android pode adiar tarefas durante o repouso. Redes locais sem validação de internet e portais de acesso ainda não liberados ficam em espera.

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

O workflow `.github/workflows/build-release.yml` executa testes, gera APKs temporários para validação e verifica pacote, versão e assinatura. Pushes e pull requests não publicam releases nem usam a chave de produção. Uma release oficial exige acionamento manual a partir de `main` com `publish=true`, segredos de assinatura configurados, certificado correspondente e uma nova tag. O workflow recusa tags ou releases existentes e não substitui APKs publicados.

## Histórico de versões

- **1.0.2:** preparação da publicação com validação de identidade e assinatura do APK; publicação manual protegida, sem substituição de releases anteriores. Sem alteração de interface.
