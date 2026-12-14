# Controle remoto

**Controle TV** — aplicativo Android **criado para controlar Smart TVs Samsung** pela rede local.

## Sobre

Este aplicativo foi **criado especificamente para televisores Samsung**. Ele implementa os protocolos próprios da marca: WebSocket na porta 8002 (`samsung.remote.control`) e API REST na porta 8001, descobre a TV na rede por SSDP/UDP e reproduz os comandos do controle remoto Samsung — incluindo a abertura dos aplicativos instalados no aparelho.

> **Compatibilidade:** Smart TVs **Samsung** na mesma rede Wi-Fi, com o recurso de controle remoto via rede habilitado. Outros fabricantes não são suportados, pois os protocolos e portas são específicos da Samsung.

## Funcionalidades

- **Descoberta da TV:** busca automática na rede via SSDP/UDP e opção de informar o IP manualmente; último IP e token ficam salvos no dispositivo.
- **Controle remoto:** conexão via WebSocket (`wss://<ip>:8002`) com envio de teclas: ligar/desligar, entrada, sair, volume, canal, OK, voltar, home e menu.
- **Abrir aplicativos:** consulta a lista de apps instalados na TV, resolve o app pelo nome (com código padrão como fallback) e abre via WebSocket ou API REST (`http://<ip>:8001`).
- **Interface:** status da conexão, feedback recebido da TV e resultado da API exibidos na tela, com feedback háptico nos botões.

## Tecnologias

- Kotlin + Jetpack Compose (Material 3)
- OkHttp 4.12 para WebSocket e chamadas REST
- Coroutines, ViewModel e ciclo de vida AndroidX
- Gradle com Kotlin DSL e Version Catalog (`gradle/libs.versions.toml`)
- `minSdk 24`, `targetSdk` / `compileSdk 35`, Java 11
- JUnit 4 para testes unitários (protocolo, descoberta SSDP e ViewModel) e AndroidX Test para testes instrumentados
- Pacote: `com.example.comexempletvremote` · versão 1.0 (code 1)

## Estrutura

```
app/src/main/java/com/example/comexempletvremote/
├── MainActivity.kt
├── data/     # cliente Samsung, protocolo, descoberta SSDP e preferências
├── model/    # modelos de TV, teclas e aplicativos
└── ui/       # RemoteScreen, ViewModel e tema Compose
```

## Como compilar

Requisitos: Android Studio (ou SDK Android instalado) e JDK 11.

1. Abra o projeto no Android Studio. Ele criará um `local.properties` apontando para o seu SDK (esse arquivo não é versionado).
2. Use a TV Samsung na mesma rede Wi-Fi, com o controle remoto via rede habilitado.

```bash
./gradlew assembleDebug
```

Outros comandos úteis:

```bash
./gradlew test                  # testes unitários
./gradlew connectedAndroidTest  # testes instrumentados (dispositivo/emulador)
```
