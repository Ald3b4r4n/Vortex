<p align="center">
  <img src="docs/icon.png" width="128" alt="Vortex" />
</p>

<h1 align="center">Vortex</h1>
<p align="center"><b>Baixador de torrents rápido, bonito e livre — para Windows, Linux e Android.</b><br/>
Feito 100% em Kotlin com Jetpack Compose / Compose Multiplatform e o motor <a href="https://github.com/arvidn/libtorrent">libtorrent</a>.</p>

<p align="center">
  <a href="https://github.com/Ald3b4r4n/Vortex/releases/latest"><img src="https://img.shields.io/github/v/release/Ald3b4r4n/Vortex?label=download&color=7C5CFF" /></a>
  <a href="https://github.com/Ald3b4r4n/Vortex/actions"><img src="https://github.com/Ald3b4r4n/Vortex/actions/workflows/build.yml/badge.svg" /></a>
  <img src="https://img.shields.io/badge/kotlin-2.1-22D3EE" />
  <img src="https://img.shields.io/badge/licen%C3%A7a-MIT-F472B6" />
</p>

## Downloads

Todas as versões ficam em **[Releases](https://github.com/Ald3b4r4n/Vortex/releases)**:

| Plataforma | Arquivo |
|---|---|
| Android 8.0+ | `Vortex-x.y.z-android.apk` |
| Windows (instalador) | `Vortex-x.y.z-windows-setup.exe` |
| Windows (MSI) | `Vortex-x.y.z-windows.msi` |
| Windows (portátil) | `Vortex-x.y.z-windows-portable.zip` |
| Linux (Debian/Ubuntu) | `Vortex-x.y.z-linux-amd64.deb` |

## Recursos

- Links **magnet** e arquivos **.torrent** (inclusive abrindo direto de outros apps no Android)
- Pausar, retomar, verificar e remover (com ou sem apagar os arquivos)
- **Download sequencial** para assistir enquanto baixa
- Retomada automática após fechar o app (fast resume)
- Limites de download/upload e fila de downloads simultâneos
- Interface **responsiva**: barra inferior no celular, navegação lateral + painel de detalhes em telas grandes
- Tema escuro e claro, notificações de download concluído, ícone na bandeja (desktop)
- Downloads em segundo plano no Android (serviço em primeiro plano)

## Estrutura

```
shared/    Código comum (motor torrent + UI em Compose) usado pelos dois apps
desktop/   App de computador (Compose for Desktop) — Windows, Linux, macOS
android/   App Android (Jetpack Compose)
```

## Compilar (somente Gradle — sem Android Studio, sem emulador)

Requisitos: JDK 17 e, para Android, o Android SDK (variável `ANDROID_HOME`).

```bash
./gradlew :android:assembleRelease        # APK em android/build/outputs/apk/release
./gradlew :desktop:run                    # roda o app de computador
./gradlew :desktop:packageExe             # instalador Windows (rodar no Windows)
./gradlew clean                           # apaga os resíduos de build
```

As releases são geradas automaticamente pelo GitHub Actions ao criar uma tag `vX.Y.Z`.

## Aviso

Use o Vortex apenas para baixar e compartilhar conteúdo que você tem o direito de distribuir.

> A chave de assinatura do APK (`android/vortex-release.jks`) está no repositório para builds reproduzíveis.
> Para distribuição séria, mova-a para os *Secrets* do GitHub (`VORTEX_KEYSTORE`, `VORTEX_KEYSTORE_PASSWORD`, `VORTEX_KEY_ALIAS`, `VORTEX_KEY_PASSWORD`).
