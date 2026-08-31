# Meta Quest External Battery Watcher

App Android simples para o Meta Quest 2 (e outros headsets baseados em Android/Horizon OS)
que avisa quando uma bateria externa (power bank) conectada via USB-C para de alimentar o
aparelho.

## Problema que resolve

Quem usa um grip com bateria externa (ex: BOBOVR B2) para prolongar a autonomia do Quest
sabe que, quando a bateria externa acaba, o headset simplesmente para de ser carregado sem
nenhum aviso — você só percebe quando a bateria interna também acaba e o jogo trava. Este
app escuta o evento do sistema `ACTION_POWER_DISCONNECTED` e dispara uma notificação de
alta prioridade com som assim que a alimentação externa cai, para você trocar ou recarregar
a bateria a tempo.

## Como funciona

- Um `Foreground Service` (`PowerMonitorService`) fica ativo em segundo plano e registra um
  `BroadcastReceiver` para os eventos `ACTION_POWER_CONNECTED` / `ACTION_POWER_DISCONNECTED`.
- Quando o sistema informa que a alimentação foi desconectada, o app mostra uma notificação
  de alta prioridade com som (`NotificationHelper`).
- Um `BroadcastReceiver` separado (`PowerReceiver`) reinicia o serviço automaticamente após o
  boot do dispositivo.
- O app **não** faz polling contínuo do nível de bateria — ele só reage ao evento do sistema,
  então o consumo de recursos é mínimo.

## Instalação rápida (APK pronto)

Você **não precisa compilar nada**. Baixe o `.apk` mais recente na
[página de Releases](https://github.com/DaniloBertolini/meta-quest-external-battery-watcher/releases/latest)
e pule direto para a seção [Instalar no Meta Quest](#instalar-no-meta-quest).

O APK é gerado automaticamente pelo GitHub Actions a partir do código deste repositório, e é
assinado com a chave de debug padrão do Android (o app é distribuído por sideload, não pela
loja da Meta).

> **Atualizando de uma versão anterior?** Desinstale antes:
>
> ```bash
> adb uninstall com.danilo.bobovrnotifier
> ```
>
> Cada build do CI gera sua própria chave de debug, então versões diferentes têm assinaturas
> diferentes e o Android recusa a atualização por cima
> (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Desinstalar apaga as configurações do alerta.

## Personalizando o alerta

A tela principal do app permite ajustar:

- **Volume do alerta** — de 0% (mudo) a 100%, independente do volume do headset.
- **Duração** — de 1 a 5 segundos. O alerta é cortado com um _fade_ curto no fim do tempo
  escolhido, para não estalar no meio do tom.
- **Som do alerta** — quatro opções: *Sirene* (padrão, o mais chamativo), *Bipes*, *Grave*
  e *Sino* (o mais suave). Ao selecionar um som, ele toca na hora para você ouvir.
- **Vibração** — pode ser desligada. Acompanha a duração escolhida.

As mudanças valem imediatamente para o próximo alerta, sem precisar reabrir o app.

> **Por que o volume é ajustado dentro do app?** No Horizon OS o `STREAM_ALARM` é *aliased*
> para o `STREAM_MUSIC` — ou seja, o alerta sai exatamente no mesmo nível do jogo e os botões
> de volume do headset mexem nos dois juntos. Por isso o app aplica o volume no seu próprio
> player, que é o único ponto onde dá para separar um do outro.

Os sons são gerados por [`scripts/gen_alert_wav.js`](scripts/gen_alert_wav.js) (Node, sem
dependências). Para mexer neles ou adicionar novos, edite o script e rode `node
scripts/gen_alert_wav.js`.

## Requisitos

- Android 6.0 (API 23) ou superior no headset.
- `adb` (Android Debug Bridge), incluso no Android Studio ou instalável separadamente via
  [platform-tools](https://developer.android.com/tools/releases/platform-tools).
- Modo desenvolvedor + depuração USB habilitados no Quest.

## Compilar o APK (opcional)

Só é necessário se você quiser modificar o app. Requer o
[Android Studio](https://developer.android.com/studio) instalado.

1. Instale o [Android Studio](https://developer.android.com/studio).
2. Clone este repositório e abra a pasta no Android Studio.
3. Aguarde a sincronização do Gradle (o Android Studio baixa as dependências automaticamente).
4. Vá em `Build > Build Bundle(s) / APK(s) > Build APK(s)`.
5. O APK gerado ficará em `app/build/outputs/apk/debug/app-debug.apk`.

Alternativamente, pela linha de comando (dentro da pasta do projeto):

```bash
./gradlew assembleDebug
```

## Instalar no Meta Quest

1. Habilite o **Modo desenvolvedor** no app oficial do Meta Quest (associado à sua conta) e
   ative a **Depuração USB** nas configurações do headset.
2. Conecte o Quest ao computador via USB-C e autorize a depuração quando aparecer o prompt
   dentro do headset.
3. Confirme que o dispositivo foi reconhecido:
   ```bash
   adb devices
   ```
4. Instale o APK:
   ```bash
   adb install -r "caminho/para/meta-quest-external-battery-watcher-1.2.apk"
   ```
5. No Quest, vá em **Apps > Unknown Sources** (fontes desconhecidas) e abra o
   **Meta Quest External Battery Watcher**.
6. Toque em **Testar alerta** para confirmar que a notificação e o som funcionam.
7. Conceda a permissão de notificações quando solicitado.

## Testando o cenário real

1. Deixe a bateria externa alimentando o Quest normalmente.
2. Inicie um jogo ou app qualquer para simular uso normal.
3. Desconecte ou deixe a bateria externa acabar.
4. Verifique se a notificação sonora é disparada.

## Observações e limitações

- Esta é uma primeira versão e **precisa ser validada em uso real**, headset por headset —
  o comportamento de `ACTION_POWER_DISCONNECTED` em segundo plano pode variar conforme a
  versão do Horizon OS.
- Testado originalmente com o grip BOBOVR B2, mas deve funcionar com qualquer bateria externa
  que alimente o headset via USB-C, já que o app reage a um evento genérico do Android.
- Não há garantia de que o Horizon OS não aplique políticas próprias de economia de energia
  que atrasem ou suprimam o evento — se isso acontecer no seu headset, abra uma issue.

## Contribuindo

Sinta-se à vontade para abrir issues relatando o comportamento em outros headsets/baterias,
ou enviar pull requests com melhorias (por exemplo, configurações de som/vibração, ou testes
em outros dispositivos Android com bateria externa).

## Publicando uma nova versão

O workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) builda e publica
o APK sozinho. Basta subir uma tag:

```bash
git tag v1.1
git push origin v1.1
```

O Actions compila o `assembleRelease`, renomeia o APK com a versão e cria a Release já com o
arquivo anexado. Também é possível rodá-lo manualmente pela aba **Actions** (`Run workflow`)
— nesse caso o APK fica disponível como artefato do build, sem criar Release.

## Licença

MIT — use, modifique e distribua livremente.
