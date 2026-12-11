# LabelBridge 1.5.0 — manuale tecnico

Autore: **Giovanni Lillo**.

Revisione: **11 dicembre 2026**. Riferimento: Android applicationId `it.labelbridge.android`, versionCode **9**. Questo documento descrive l'implementazione presente, distinguendola dalle funzionalità possibili ma non realizzate.

## 1. Obiettivo e contesto operativo

LabelBridge consente al portale `https://weblabeling.gls-italy.com/` di inviare etichette ZPL/EPL a una Zebra ZD421 in LAN attraverso un tablet Lenovo. Il profilo confermato è **100 × 150 mm, 203 dpi**. Le distinte di spedizione sono documenti A4 destinati a una stampante A4 disponibile tramite i servizi di stampa Android.

L'app è autonoma: non richiede un servizio Windows attivo, un account LabelBridge o un servizio cloud di stampa. Non integra l'SDK Intune. Eventuali valori Android gestiti vengono letti come valori iniziali facoltativi; le impostazioni salvate nell'app hanno precedenza. Le configurazioni del dispositivo e della rete restano esterne all'app.

Per la Zebra si usa il linguaggio della stampante su TCP, senza driver Windows, senza passare dal servizio A4 Android e senza conversione di PDF. Zebra Browser Print e Link-OS SDK non sono dipendenze dell'implementazione.

## 2. Analisi del programma Windows e lavoro svolto

Il punto di partenza è `wlcs.exe`, WLCS 1.5.0 di GLS Italy: un launcher Windows x86 Launch4j con applicazione Java 8 incorporata. Il pacchetto comprendeva Java 8u392; il servizio usava Jooby/Undertow, Gson, componenti Swing/AWT, librerie di stampa desktop e seriali.

Sono stati eseguiti:

1. Inventario del pacchetto, estrazione dell'archivio Java e ricostruzione delle API dal bytecode.
2. Decompilazione con CFR 0.152: 70 classi applicative ricondotte a 53 file Java.
3. Studio di rilevamento del servizio, elenco stampanti, strutture JSON, comandi LAN e API sui file.
4. Verifica isolata del renderer Gson originale: la risposta delle rotte di stampa è la stringa JSON vuota `""`, non un corpo HTTP vuoto.
5. Confronto del metodo TCP recuperato con il trasporto del port: stessi byte per ASCII, caratteri non ASCII, comando vuoto e comando da 800.000 byte, usando solo loopback.
6. Sostituzione dei componenti desktop con interfaccia, servizio, WebView, archiviazione e stampa PDF Android.
7. Analisi locale dei campioni di stampa forniti e introduzione dell'adattamento del layout operativo, seguito dalle correzioni dei codici e della privacy.

Non è stata convertita direttamente l'interfaccia Windows. È stata realizzata un'app Android che riproduce il contratto WLCS utile al portale e sostituisce le parti dipendenti dal sistema operativo.

Gli script e le evidenze sono in `analysis/inspect_wlcs.py`, `analysis/decompile_wlcs.py`, `analysis/decompilation-provenance.json`, `analysis/RendererProbe.java` e `analysis/ZPL_LAN_PROTOCOL.md`. Il programma originale non è stato avviato come servizio per inviare lavori alla stampante durante questi controlli. I materiali di analisi e il programma Windows sono conservati separatamente e non fanno parte della repository GitHub del port Android.

## 3. Architettura

Il progetto `android-port/` ha due moduli:

| Modulo | Responsabilità |
| --- | --- |
| `core` | API WLCS, listener HTTP, controlli delle origini, file privati, formato etichette, adattamento ZPL, trasporto TCP |
| `app` | Configurazione, ciclo di vita Android, browser integrato, coda di stampa, identità TLS, PDF A4 e condivisione |

### Percorso etichette dal browser integrato

```text
Portale GLS nella WebView
    → wlcs-bridge.js intercetta le API WLCS locali
    → onJsPrompt verifica l'origine GLS e la richiesta
    → BridgeApi interpreta il comando
    → PrinterQueue riceve il lavoro
    → LabelFormat / ZplFit applicano il profilo salvato
    → coda sequenziale dei comandi preparati
    → TcpTransport invia i byte alla Zebra LAN
```

La preparazione del lavoro avviene nella chiamata `commands`, prima dell'inserimento in coda. Tutte le etichette della richiesta vengono preparate prima di inviarne una: una sintassi non supportata non deve produrre una stampa parziale della richiesta.

### Percorso etichette dal browser esterno

```text
Portale GLS nel browser esterno
    → richiesta HTTP o HTTPS verso il tablet stesso
    → listener locale 127.0.0.1:1412 oppure 127.0.0.1:1443
    → LocalHttpServer → BridgeApi → stessa coda e stesso trasporto Zebra
```

Questo percorso richiede che i listener siano disponibili e che il browser consenta la richiesta locale. Il browser integrato chiama invece il codice nativo: il successo interno non prova la raggiungibilità dei listener dal browser esterno.

### Percorso distinte A4

```text
Distinta GLS PDF nel browser integrato
    → acquisizione del documento originale
    → dialogo Documento GLS · stampa A4
    → A4PdfAdapter / PrintManager
    → servizio di stampa Android scelto dall'operatore
    → stampante disponibile in A4
```

Il PDF non passa nella coda TCP della Zebra. La stampante fisica viene selezionata nel dialogo Android; nessun produttore è imposto.

## 4. Componenti principali

| Componente | Funzione |
| --- | --- |
| `MainActivity` | IP, alias, porte, formato, DPI, margine, avvio/arresto, prove, import ZPL/EPL e attività |
| `SettingsStore` | Preferenze persistenti e lettura facoltativa di valori Android gestiti |
| `AppRuntime` | Istanza condivisa di configurazione, API, coda, listener e ultimi 80 eventi di attività in memoria |
| `BridgeService` | Servizio foreground `connectedDevice`, notifica e avvio dei listener; ritorna `START_STICKY` |
| `BrowserActivity` | WebView desktop, finestre del portale, canale nativo, documenti A4, upload e menu |
| `wlcs-bridge.js` | Intercettazione mirata di fetch/XHR, window.print e PDF blob/data nel browser integrato |
| `BridgeApi` | Contratto JSON e adattamento delle rotte WLCS |
| `LocalHttpServer` | HTTP/1.1 su socket locale fornito dall'app, con CORS e limiti di richiesta |
| `OriginPolicy` | Origine GLS autorizzata e insieme delle API locali ammesse |
| `PrinterQueue` | Preparazione integrale, invio sequenziale, limiti, annullamento e stato dei lavori |
| `LabelFormat` | Dimensioni fisiche e riscrittura controllata di PW/LL |
| `ZplFit` | Adattamento dei comandi ZPL osservati, immagini e specifico campo privacy GLS |
| `TcpTransport` | Invio cancellabile con timeout e chiusura del socket |
| `TlsIdentity` | CA e certificato server locali per i listener HTTPS esterni |
| `PrivateFiles` | API file circoscritte alla directory privata e al percorso virtuale `/LabelBridge` |
| `A4PdfAdapter` | Passaggio dei byte originali del PDF al sistema di stampa Android |
| `A4PrintRequest` | Validazione integrale dei PDF e selezione del percorso diretto Android per ogni singolo documento |
| `NetworkPrinters` | Ricerca limitata DNS-SD dei nomi annunciati in rete |
| `PrinterNames` | Composizione e deduplicazione della lista GLS, senza produttori fissi |
| `SystemBars` | Sfondo scuro dietro la navigazione Android, icone chiare e insets condivisi tra schermata principale e browser |

`PrintCapture` non è presente nella 1.3.2. Il metodo di migrazione `discardLegacyDiagnostics` rimuove solo i precedenti file privati noti di acquisizione; non offre una funzione di diagnosi e non cancella gli ZIP esportati dall'utente.

## 5. Protocollo e API

Le porte predefinite sono **HTTP 1412**, **HTTPS 1443** e **TCP Zebra 9100**. I listener Android sono associati a **127.0.0.1**, non a tutte le interfacce della LAN. La policy riconosce anche nomi localhost/IPv6, ma l'app corrente non apre un listener dedicato su `::1`: un percorso esterno che usasse soltanto IPv6 richiederebbe verifica.

Le rotte seguenti sono POST; `/` e `/GetInfo` ammettono anche GET. Per un controllo manuale tramite barra indirizzi usare quindi `/GetInfo`, non `/IsRunning`.

| Rotta | Dati principali e comportamento |
| --- | --- |
| `/` | Risposta JSON `"WLCS"` |
| `/IsRunning` | Restituisce il flag di disponibilità del servizio API |
| `/GetInfo` | Metadati costanti di compatibilità WLCS 1.5.0; indipendenti dalla versione Android (ora anch’essa 1.5.0) |
| `/GetMachineName` | Produttore/modello del tablet |
| `/GetPrintersList` | Alias Zebra, nomi DNS-SD rilevati e azione generica Scegli stampante A4… |
| `/PrintGlsViaNetwork` | `Command`, con convenzione originale dei byte bassi dei caratteri |
| `/PrintGlsViaSerialPort` | `Command`, adattato alla Zebra LAN configurata |
| `/PrintZplViaDriver` | `ZplCommandList`, `PauseBetweenPrints`; trasporto LAN con codifica Windows-1252 |
| `/PrintZplViaSerialPort` | Lista ZPL adattata alla LAN, con codifica Windows-1252 |
| `/PrintEpl` | `EplCommandList`, inviata alla LAN; il linguaggio non viene convertito |
| `/PrintPdf` | Integrato: intercettazione nativa per A4; listener esterno: HTTP 501 con indicazione del percorso supportato |
| `/SelectDirectory` | Directory virtuale privata `/LabelBridge` |
| `/GetOneFileFromDirectory` | Lettura filtrata dei file nella directory autorizzata |
| `/WriteFile` | Salvataggio privato del contenuto Base64 |
| `/DeleteFile` | Cancellazione di un file nel percorso privato autorizzato |
| `/WriteBarcodeFile` | File testuale compatibile con i dati di spedizione e colli |
| `/WriteLog` | Scrittura compatibile richiesta dal portale nella directory privata |

I campi `PrinterName` o `Port` delle richieste non consentono al sito di scegliere una destinazione di rete arbitraria: l'invio usa host e porta salvati nell'app. Il riconoscimento dell'alias nel sito non è una conferma di connessione fisica o di stato della Zebra.

La 1.5.0 non espone più il nome fisso della 1.4.0. `PrinterNames` filtra caratteri di controllo, nomi riservati e duplicati, limita la lista e aggiunge sempre l'azione **Scegli stampante A4…**. Il vecchio alias resta riconosciuto solo per compatibilità delle preferenze GLS. Le rotte termiche accettano nomi corrispondenti all'alias o all'host Zebra salvati, o richieste senza nome; altri nomi e PDF grezzi sono rifiutati prima della coda.

`NetworkPrinters` usa `NsdManager` per una ricerca di 8 secondi dei servizi `_ipp._tcp.`, `_ipps._tcp.` e `_printer._tcp.`; mantiene nomi annunciati in memoria, deduplicati senza distinzione maiuscole/minuscole. All'apertura e all'avvio si applica un intervallo minimo di 30 secondi; **Aggiorna stampanti di rete** forza una nuova ricerca. Le ricerche precedenti vengono fermate e i callback tardivi ignorati tramite generazione. Non vengono risolti indirizzi né inviati dati ai dispositivi scoperti. Non si effettua alcuna verifica IPP di disponibilità o formato A4.

Il catalogo di tutti gli altri servizi di stampa Android non è accessibile a una normale app tramite le API pubbliche. I dispositivi non annunciati, aggiunti manualmente o su altre reti possono quindi mancare nell'elenco GLS. **Scegli stampante A4…** apre il percorso di scelta Android: la stampante fisica va sempre confermata nel pannello, anche se il nome è già stato selezionato in GLS, perché `PrintManager.print()` non accetta un ID di stampante da preselezionare. Non sono richiesti IP A4 né è implementato un trasporto PDF diretto IPP. [API PrintManager](https://developer.android.com/reference/android/print/PrintManager), [ricerca NSD](https://developer.android.com/develop/connectivity/wifi/use-nsd).

Nel browser integrato ogni singola `/PrintPdf` apre il pannello Android in A4 a prescindere dal nome scelto. I lotti rimangono nell'elenco documenti per evitare dialoghi concorrenti. La validazione integrale precede il salvataggio di qualsiasi elemento. Il listener esterno continua a restituire 501 a `/PrintPdf`.

Le risposte mantengono i nomi originali e i campi null del contratto. Alcuni corpi file sono supportati anche come JSON codificato Base64 e invertito. La risposta di stampa `""` conferma l'accettazione per l'accodamento, non la stampa fisica.

## 6. Formato etichette e adattamento

### Impostazioni e modalità

| Impostazione | Valore iniziale Android |
| --- | --- |
| Larghezza / altezza | 100 / 150 mm |
| DPI | 203 |
| Applica dimensioni allo ZPL | Attivo |
| Adatta il contenuto all'etichetta | Attivo per le preferenze mancanti; conserva il valore se già salvato |
| Margine | 2 mm |

A 203 dpi la testina è trattata come 8 punti/mm: **800 × 1200 punti**. A 300 dpi si usano 12 punti/mm. Cambiare il valore DPI nell'app non modifica la testina né trasforma automaticamente un modello sorgente generato per un'altra risoluzione.

- **Applica dimensioni disattivo:** invia lo ZPL originale senza riscrittura del profilo.
- **Applica dimensioni attivo, adattamento disattivo:** inserisce/sostituisce PW e LL; non riduce gli oggetti. Portare solo la larghezza a 98 mm non restringe testi o barcode.
- **Entrambe attive:** esegue prima l'adattamento del contenuto supportato e poi imposta l'area fisica.

La larghezza è validata tra 1 e 104 mm, l'altezza tra 1 e 991 mm. Il margine è tra 0 e 10 mm e deve essere inferiore a metà del lato minore. Sono limiti del profilo software: il supporto e la calibrazione reali restano da verificare sulla stampante. L'app non esegue calibrazione, reset o salvataggi permanenti della configurazione Zebra.

### Campione GLS operativo

Il modello ricevuto contiene riquadri che raggiungono il punto **808**, oltre gli 800 disponibili. Con margini di 16 punti per lato, la larghezza utile è 768 e il fattore orizzontale è **768/808 ≈ 0,950495**. Sul campione l'altezza non richiede riduzione; il bordo destro dei riquadri preparati arriva a **784**.

L'adattamento preserva integralmente i campi dati FD/FV. Trasforma posizioni, riquadri, dimensioni dei font gestiti e logo; i barcode restano comandi nativi. BY e BX sono arrotondati a moduli interi. Nel profilo confermato BY rimane 3, il Code 128 mantiene altezza 235 e il Data Matrix mantiene modulo 4. Non si applica interpolazione grigia ai barcode nativi.

La 1.3.2 riduce lo specifico campo privacy GLS **nella sua posizione nel modello**, senza footer, riordino o ritorno a capo. Per questo campo usa il font scalabile nativo 0 al posto di AQ: sul campione `FO4,185` diventa, come per gli altri oggetti, `FO20,201`, con `A0N,18,8`. La larghezza massima conservativa del testo termina a x=508, prima dell'origine del Data Matrix a x=572. Il testo pubblico completo resta invariato. Il riconoscimento richiede testo, coordinate, font e Data Matrix del modello osservato: non è una regola universale per qualsiasi etichetta GLS futura.

Per la demo, costituita da una sola immagine, il ridimensionamento è proporzionale. GFA supporta esadecimale, RLE Zebra, B64 e Z64 con controllo CRC e limite dei byte espansi. L'uscita grafica è esadecimale e può essere più grande dell'originale compresso.

Comandi, rotazioni o trasformazioni non gestiti vengono rifiutati prima della trasmissione; riduzioni superiori al 50% e moduli troppo piccoli non vengono accettati. L'algoritmo misura riquadri, raster e alcune altezze testuali: non è un renderer completo del firmware Zebra e non garantisce l'assenza di sovrapposizioni per qualsiasi contenuto variabile.

L'etichetta di prova interna bypassa l'adattamento per misurare il supporto fisico. Per collaudare la correzione GLS occorre una vera etichetta del portale e il lettore operativo.

## 7. Coda, trasporto ed esito della stampa

La coda è sequenziale, con capacità di 32 lavori in attesa e budget complessivo di memoria riservata di 32 MiB. Una lista può contenere fino a 500 comandi; la pausa opzionale tra elementi è limitata a 60 secondi. Le configurazioni e i comandi preparati rimangono associati al lavoro accodato anche se l'operatore cambia successivamente il profilo.

Il trasporto apre un socket alla Zebra, scrive i byte, esegue flush e chiude. Il timeout di connessione è al massimo 5 secondi; un watchdog chiude il socket dopo 30 secondi complessivi di invio. L'annullamento chiude il socket attivo e invalida i lavori precedenti ancora in attesa.

| Messaggio | Significato |
| --- | --- |
| In coda | Richiesta accettata dalla coda |
| Invio in corso | Esecuzione del trasferimento |
| Inviato alla Zebra | Scrittura dei byte completata senza errore rilevato; nessun riscontro fisico dalla stampante |
| Invio non riuscito (esito da verificare) | Errore; non è garantito che la stampante non abbia già ricevuto parte o tutto il lavoro |
| Annullato / Interrotto | Cancellazione software; non può ritirare etichette già ricevute dalla stampante |

Non sono presenti conferme hardware, interrogazione carta/testina, scoperta automatica, persistenza della coda dopo la morte del processo o reinvio automatico. Prima di ristampare dopo un errore occorre controllare le etichette già uscite.

## 8. Browser integrato, browser esterno e servizio

Dalla 1.4.0 i due pulsanti di accesso GLS precedono le impostazioni. I campi sono chiusi sui tablet configurati e si aprono con **Mostra impostazioni**; aprire GLS usa le preferenze salvate e non registra modifiche accidentali non confermate. Il browser ha **Esci**, che chiude il task dell'interfaccia mantenendo il servizio di stampa. Il menu delle impostazioni torna alla schermata principale riutilizzandola. `SystemBars` disegna una protezione scura dietro le icone chiare della navigazione Android anche se il sistema forza l'edge-to-edge, mantenendo contenuti fuori da barre e tastiera. [Riferimento Android insets](https://developer.android.com/develop/ui/views/layout/edge-to-edge).

La WebView richiede il supporto `DOCUMENT_START_SCRIPT`. Lo script è installato solo sull'origine HTTPS GLS autorizzata; il canale nativo controlla anche l'origine comunicata dal framework. Le altre chiamate fetch/XHR non vengono riscritte. Gli errori TLS del sito vengono rifiutati. Non viene installato un `addJavascriptInterface` generico.

Il servizio foreground mantiene la notifica e usa `START_STICKY`, che prevede un tentativo di riavvio del servizio dopo determinate terminazioni del processo: non equivale a disponibilità continua garantita. Non sono implementati avvio automatico al boot, monitor periodico dei listener o blocchi permanenti di CPU/Wi-Fi. [Riferimento Android Service](https://developer.android.com/reference/android/app/Service).

Ogni avvio del runtime chiude e ricrea i listener; l'apertura del browser esterno viene richiesta subito dopo l'avvio asincrono del servizio. Esiste quindi un intervallo iniziale prima della disponibilità effettiva: non prova la causa del blocco segnalato dopo alcune stampe. I listener hanno timeout di lettura di 15 secondi e un pool limitato; non vengono archiviati dettagli di ogni richiesta HTTP rifiutata.

Chrome può richiedere un'autorizzazione del sito per accedere a destinazioni locali, compreso loopback. La presenza delle intestazioni CORS e Private Network Access nel server non sostituisce tale autorizzazione. La versione e le impostazioni del browser effettivamente usato devono essere verificate sul tablet. [Documentazione Chrome](https://developer.chrome.com/blog/local-network-access).

Il problema intermittente segnalato resta aperto: al momento non ci sono evidenze che identifichino un guasto di driver, una scadenza del certificato o un arresto del servizio. La guida operativa descrive i controlli necessari senza reintrodurre la funzione Diagnosi stampa.

## 9. Certificati e sicurezza locale

Esistono tre identità distinte:

| Identità | Utilizzo |
| --- | --- |
| Certificato HTTPS del sito GLS | Validazione della connessione al portale; gestita normalmente dal browser |
| CA e certificato HTTPS locali LabelBridge | Listener HTTPS sul tablet, per browser esterno |
| Certificato di firma APK | Identità dell'app e compatibilità degli aggiornamenti Android |

`TlsIdentity` genera una CA e un certificato server RSA 2048 con SHA256withRSA per ciascuna installazione. I nomi includono localhost, 127.0.0.1 e ::1; ciò non implica l'apertura di un listener IPv6. La validità finale è impostata a **5 × 365 giorni dalla generazione**, con inizio retrodatato di un giorno. La data dipende dall'orologio del tablet al primo avvio che genera l'identità.

Il keystore `local-tls.p12` e la relativa password rimangono nei dati privati dell'app. Il comando Esporta certificato locale salva solo la CA pubblica `LabelBridge-CA.cer` tramite selettore documenti: **non installa il certificato nel sistema Android** e non esporta le chiavi private.

Il browser integrato non dipende da quel certificato per il canale WLCS. Nel browser esterno, l'eventuale fiducia HTTPS va verificata nel browser/dispositivo; non viene garantita dal solo export. Nella 1.5.0 non esistono rinnovo automatico o pulsante di rigenerazione. Prima della scadenza andrà introdotta una gestione del rinnovo; eventuali certificati pubblici installati manualmente andranno aggiornati quando l'identità cambia. Non è una funzionalità già disponibile.

Il server applica una allowlist dell'origine GLS, controlla Host, struttura e dimensioni HTTP. La dimensione massima del corpo è 10 MiB; intestazioni e concorrenza sono limitate. Le API file rifiutano percorsi fuori dalla directory privata. Non c'è autenticazione mediante segreto tra browser e listener: i controlli delle origini sono controlli del contesto web, non un'autenticazione forte per altre app locali.

## 10. Dati, permessi e distribuzione

L'app richiede Internet, stato/cambio della rete, foreground service per dispositivo connesso e notifiche nelle versioni Android che le prevedono. Non richiede accesso generale a tutta la memoria del tablet. Manifest `allowBackup=false`; file condivisi tramite FileProvider e accessi limitati.

Le preferenze contengono configurazione e password del keystore locale. Cookie e DOM storage sono quelli della WebView; l'app non possiede un archivio separato di password GLS. Documenti delle API WLCS sono privati; i PDF A4 possono essere conservati nella cache ed essere rimossi dal sistema. Gli ultimi documenti vengono elencati fino a 30 elementi. Gli eventi di attività sono in memoria e non sono un archivio persistente completo delle stampe.

La rimozione di Diagnosi stampa non elimina le API file compatibili WLCS, compresa `/WriteLog`: questa è una funzionalità del protocollo distinta dall'acquisizione ZPL rimossa.

Le etichette e i documenti possono contenere dati delle spedizioni. I campioni dell'utente non sono inseriti nello ZIP sorgenti né in questa documentazione; l'analisi dei campioni è stata locale. L'app non implementa un upload diagnostico automatico a servizi terzi.

## 11. Compilazione, firma e manutenzione

| Elemento | Valore nel progetto |
| --- | --- |
| Android minimo | API 26 / Android 8.0 |
| compileSdk / targetSdk | 36 / 36 |
| Linguaggio applicativo | Java, compatibilità sorgente 8 |
| JDK di compilazione | 17 |
| Gradle / plugin Android | 8.13 / 8.13.2 |
| Dipendenze principali | Gson 2.11.0, AndroidX WebKit 1.14.0, Core 1.15.0, Activity 1.10.1, Bouncy Castle 1.80 |
| Test | JUnit 4.13.2, Robolectric 4.14.1 |

Da `android-port/`, con toolchain locale già preparata:

```text
python build_app.py --no-watch-fs :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
node tests/bridge-js.test.cjs
python package_app.py
```

`setup_local_sdk.py` prepara la toolchain locale; `setup_signing.py` configura l'identità di firma quando manca. Per aggiornare installazioni esistenti va conservata la stessa identità: non rigenerare o sostituire le chiavi di produzione. Le chiavi e le password sono in `.local/`, non nella documentazione o nei sorgenti distribuiti.

`package_app.py` controlla test, lint, versione, firma, allineamento APK, SDK, asset JavaScript e presenza/assenza dei componenti previsti. Esclude toolchain, cache, build e chiavi private dallo ZIP sorgenti. La firma APK corrente è RSA 3072, schema v2; l'APK release non è debuggabile.

L'aggiornamento si installa sopra la versione precedente e conserva i dati. Non sono implementati distribuzione automatica, aggiornamenti OTA o pubblicazione sul Play Store. Una disinstallazione o cancellazione dei dati rimuove le impostazioni e può cambiare l'identità TLS alla successiva generazione.

## 12. Verifiche e lavoro ancora aperto

La 1.5.0 ha **49 test automatici superati**, zero errori Android lint e verifica JavaScript superata. Aggiunge controlli sull'elenco Zebra/A4, separazione delle destinazioni, PDF diretti, accesso con configurazione salvata e protezione delle barre su Android 9 e 15 con grafica nativa. Sono aggiunti test su nomi dinamici, filtraggio, perdita degli annunci, timeout/aggiornamento e isolamento dei callback, oltre ai PDF di qualsiasi destinazione. I risultati correnti di test, lint e firma sono allegati in `dist/VERIFICHE.json`. Restano i controlli su conservazione dei dati, origini dei campi, privacy, moduli barcode, protocolli, trasporto loopback, preferenze e rimozione della diagnosi.

Il registro `STORICO_RELEASE.json` riporta gli hash dei nove APK e ZIP sorgenti disponibili. I risultati fisici riferiti dall'utente non vengono confusi con i test automatici: stampa di etichette e rientro del layout sono stati confermati; resa corrente sul tablet, scansione operativa, distinta A4 e ricerca di rete richiedono un collaudo specifico registrato.

Restano aperti: causa del blocco nel browser esterno, comportamento dopo standby/cambio rete/riavvio, flussi multi-collo, layout GLS diversi e gestione futura della scadenza TLS. Non sono introdotte correzioni speculative del browser esterno in questa consegna documentale.
