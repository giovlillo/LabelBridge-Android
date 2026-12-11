<p align="center">
  <img src="immagini/icona.jpg" alt="Icona di LabelBridge" width="230">
</p>

# LabelBridge per Android

**Etichette GLS su Zebra in rete e distinte A4, direttamente dal tablet.**

> [!IMPORTANT]
> **LabelBridge è un progetto indipendente e non è un prodotto ufficiale GLS o Zebra.**

Autore: **Giovanni Lillo** · Versione **1.5.0** · Android **8.0 o successivo**

## Perché nasce LabelBridge

L'utilizzo di GLS WebLabeling da tablet Android presenta un'esigenza concreta: stampare le etichette delle spedizioni su una stampante termica nel formato corretto e continuare a stampare le distinte su una normale stampante A4. Il collegamento WLCS per Windows non è direttamente utilizzabile su Android; il solo servizio di stampa del tablet non sostituisce l'invio dei comandi necessari alla stampante termica.

LabelBridge nasce per portare questo flusso di lavoro sul tablet. L'app collega il portale GLS a una Zebra raggiungibile in rete, invia le etichette in ZPL/EPL e affida le distinte PDF ai servizi di stampa Android. L'operatore può gestire entrambe le attività nella stessa sessione del browser integrato, senza mantenere un PC Windows acceso per la stampa.

## Funzioni principali

- Accesso a GLS WebLabeling dal browser integrato nell'app.
- Stampa di etichette ZPL/EPL sulla Zebra configurata, tramite LAN e porta TCP.
- Formato etichetta, risoluzione e margine configurabili; profilo iniziale **100 × 150 mm a 203 dpi**.
- Adattamento dei modelli ZPL GLS supportati per correggere il taglio ai bordi, conservando i dati e i codici nativi della stampante.
- Stampa delle distinte PDF originali in A4 tramite i servizi Android e la stampante scelta dall'operatore.
- Ricerca dei nomi annunciati dalle stampanti di rete, con accesso al selettore Android per gli altri dispositivi disponibili.
- Coda di stampa, attività dei lavori, prova LAN ed etichetta di test.
- Impostazioni richiudibili, accesso rapido al portale e uscita diretta dal browser.

## Installazione e primo utilizzo

Scaricare **LabelBridge-1.5.0.apk** dalla [release v1.5.0](https://github.com/giovlillo/LabelBridge-Android/releases/tag/v1.5.0). La repository e i relativi download sono privati e richiedono un account autorizzato.

1. Installare l'APK sul dispositivo Android. Per aggiornare un'installazione esistente, installarlo sopra la versione precedente senza disinstallare l'app.
2. Collegare il tablet a una rete che raggiunga la stampante Zebra.
3. Aprire **Mostra impostazioni**, configurare indirizzo della Zebra, nome e porta, normalmente **9100**, quindi premere **Salva e avvia**.
4. Verificare la connessione ed eseguire un'etichetta di prova.
5. Aprire **GLS nell'app**. Per le etichette selezionare nel portale **Etichettatrici ZPL → Usa LAN** e indicare la Zebra configurata.
6. Per le distinte generare il PDF e scegliere la stampante nel pannello Android, verificando il formato **A4**.

Le istruzioni complete sono nella [guida operativa](documentation/GUIDA_OPERATIVA.md).

## Schermate dell'app

<table>
  <tr>
    <th>Schermata principale</th>
    <th>Configurazione Zebra ed etichette</th>
    <th>Stampanti A4 e strumenti</th>
  </tr>
  <tr>
    <td><img src="immagini/home.jpg" alt="Accesso GLS e attività di stampa" width="260"></td>
    <td><img src="immagini/setting_1.jpg" alt="Indirizzo Zebra e formato delle etichette" width="260"></td>
    <td><img src="immagini/setting_3.jpg" alt="Scelta delle stampanti A4 e prova di connessione" width="260"></td>
  </tr>
</table>

Ulteriori schermate: [formato e adattamento](immagini/setting_2.jpg), [servizio e attività](immagini/setting_4.jpg). Le immagini documentano l'interfaccia della versione 1.5.0; l'APK distribuito riporta anche il nome dell'autore.

## Come funziona

Il modulo **core** implementa il contratto delle API locali WLCS, la preparazione dei comandi, il formato delle etichette e l'invio TCP. Il modulo **app** fornisce l'interfaccia Android, il browser integrato, il servizio di stampa e la gestione dei PDF A4.

Nel browser integrato, le richieste WLCS del portale GLS vengono inoltrate al codice nativo dell'app. Le etichette passano alla coda Zebra; le distinte PDF vengono consegnate al framework di stampa Android. Per il percorso Zebra in LAN non servono driver Windows o un driver di stampa Android.

La ricerca di rete mostra i nomi annunciati via DNS-SD. Il pannello Android rimane il punto di conferma della stampante fisica e del formato A4: alcuni dispositivi disponibili nei servizi di stampa possono non annunciarsi in rete. Il rilevamento del nome non certifica che la stampante sia pronta o supporti A4.

Il [manuale tecnico](documentation/MANUALE_TECNICO.md) descrive architettura, protocollo, adattamento, certificati e limiti dell'implementazione.

## Compilazione e verifiche

Il progetto utilizza **Java 17**, **Gradle 8.13** e **Android SDK 36**. Il wrapper Gradle è incluso.

```bash
cd android-port
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
node tests/bridge-js.test.cjs
```

Su Windows utilizzare `gradlew.bat`. Configurare il percorso dell'SDK con `ANDROID_HOME` oppure con un file `local.properties` locale. Il progetto include anche gli script per predisporre una toolchain Windows nella cartella esclusa dal versionamento `.toolchain`.

La firma release usa un'identità locale conservata separatamente dai sorgenti. Per aggiornare gli APK installati è necessario usare la stessa chiave di firma. Dettagli nel [README del progetto Android](android-port/README.md).

La release è accompagnata dai risultati dei test automatici, dalla verifica della firma e dagli hash SHA-256. La prova finale di una spedizione e di una distinta va eseguita sul dispositivo e sulle stampanti effettivamente utilizzati.

## Stato e compatibilità

Il browser integrato è il percorso consigliato per etichette e distinte nella stessa sessione. L'integrazione con browser esterni resta una modalità avanzata: il percorso PDF A4 nativo è disponibile nel browser integrato e il comportamento intermittente della stampa esterna richiede ulteriori verifiche.

L'adattamento delle etichette supporta i comandi e i modelli GLS analizzati. Non sostituisce la calibrazione del supporto o il controllo di leggibilità dei codici con il lettore operativo.

## Documentazione

| Documento | Contenuto |
| --- | --- |
| [Guida operativa](documentation/GUIDA_OPERATIVA.md) | Installazione, impostazioni, etichette e distinte |
| [Manuale tecnico](documentation/MANUALE_TECNICO.md) | Architettura, API, stampa, certificati e compilazione |
| [Changelog](CHANGELOG.md) | Evoluzione e modifiche tra le versioni |
| [Autore](AUTHORS.md) | Attribuzione del progetto |
| [Contributi](CONTRIBUTING.md) | Modalità di lavoro sul codice |
| [Segnalazioni riservate](SECURITY.md) | Gestione di problemi e dati sensibili |

© 2026 Giovanni Lillo. Progetto indipendente. GLS, Zebra e gli altri marchi citati appartengono ai rispettivi titolari; vedere [NOTICE.md](NOTICE.md).
