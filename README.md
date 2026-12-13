<p align="center">
  <img src="art/vortex.png" width="128" alt="Ícone do Vortex">
</p>

<h1 align="center">Vortex</h1>

<p align="center">
  Baixador de torrents bonito, rápido e de código aberto para <b>Windows</b> e <b>Android</b>.<br>
  Feito 100% em Kotlin com Compose e o motor <a href="https://www.libtorrent.org/">libtorrent</a>.
</p>

<p align="center">
  <a href="https://github.com/Ald3b4r4n/Vortex/releases/latest"><b>⬇ Baixar a última versão</b></a>
</p>

<p align="center">
  <img src="docs/desktop.png" width="640" alt="Vortex no Windows">
  <img src="docs/compacto.png" width="200" alt="Vortex em tela estreita">
</p>

## Recursos

- **Links magnet e arquivos `.torrent`** — cole, arraste para a janela, abra pelo navegador ou compartilhe com o app.
- **Escolha de arquivos** antes e durante o download (marque só o que quer baixar).
- **Download sequencial** para assistir vídeos enquanto baixam.
- **Retomada automática**: os downloads continuam de onde pararam ao reabrir o app.
- Limites de velocidade, downloads simultâneos, porta de escuta, semear ou não após concluir.
- **Interface responsiva**: barra inferior no celular, trilho lateral em telas médias e painel de detalhes lateral em telas largas.
- Tema escuro, claro ou do sistema.
- **Atualização automática** pelo GitHub Releases: avisa quando há versão nova, baixa, confere o SHA-256 (e, no Android, pacote e assinatura) e abre o instalador.
- Tela **Sobre** com o desenvolvedor e os links do projeto.
- **Windows**: instalador, ícone na bandeja com notificações, associação de arquivos `.torrent` e de links magnet, instância única.
- **Android**: serviço em segundo plano com progresso na notificação, abre links `magnet:` e arquivos `.torrent` de outros apps.

## Downloads

Cada [release](https://github.com/Ald3b4r4n/Vortex/releases) traz:

| Arquivo | Plataforma |
|---|---|
| `Vortex-x.y.z-android.apk` | Android 8.0+ (arm64, armv7, x86_64) |
| `Vortex-x.y.z-windows-setup.exe` | Instalador para Windows 10/11 (64 bits) |
| `Vortex-x.y.z-windows.msi` | Pacote MSI para Windows |
| `Vortex-x.y.z-windows-portable.zip` | Versão portátil (sem instalação) |

Os pacotes do Windows já incluem o Java; não é preciso instalar nada além do Vortex.

## Estrutura

```
core/      Motor de torrents (libtorrent4j), modelos e configurações — Kotlin/JVM
ui/        Interface Compose compartilhada pelo desktop e pelo Android
desktop/   App Windows/Linux (Compose Multiplatform)
android/   App Android (Jetpack Compose, serviço em primeiro plano)
art/       Ícone e o script que gera todas as variações
scripts/   Build, limpeza e publicação
```

## Compilar

Requisitos: JDK 17+ e Android SDK (variável `ANDROID_HOME` ou `local.properties` com `sdk.dir`).
Não é preciso Android Studio nem emulador: tudo é feito pelo Gradle.

```powershell
# Todas as plataformas; deixa só os pacotes em dist\ e apaga os resíduos de build
.\scripts\build.ps1

# Partes isoladas
.\gradlew.bat :android:assembleRelease
.\gradlew.bat :desktop:run
.\gradlew.bat :desktop:packageExe
```

O APK de release é assinado com a chave indicada em `keystore.properties` (fora do Git):

```properties
storeFile=keystore/vortex-release.jks
storePassword=...
keyAlias=vortex
keyPassword=...
```

Para publicar uma nova versão: ajuste `vortex.version` em `gradle.properties`, rode `.\scripts\build.ps1` e depois `.\scripts\release.ps1`.

## Licença

[MIT](LICENSE). O libtorrent4j e o libtorrent são distribuídos sob suas próprias licenças (MIT/BSD).

> Use o Vortex apenas para baixar e compartilhar conteúdo que você tem direito de distribuir.
