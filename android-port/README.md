# LabelBridge per Android

Autore: **Giovanni Lillo**.

Release corrente **1.5.0**. Cronologia completa: [CHANGELOG.md](CHANGELOG.md).

App Android indipendente per stampare le etichette GLS sulla Zebra ZD421 collegata via LAN. Non richiede iscrizione a Intune, account aggiuntivi, un PC Windows acceso o un servizio cloud di stampa.

La stampa sulla Zebra usa esclusivamente **comandi ZPL/EPL inviati tramite TCP**. Non è presente una conversione dei PDF e non viene inviato un PDF alla stampante. Dalla versione 1.2.0 sono configurabili larghezza, altezza e risoluzione delle etichette: valori iniziali **100 × 150 mm a 203 dpi**, confermati dall'utente.

## Uso sul tablet

1. Installare l'APK firmato `LabelBridge-1.5.0.apk` su Android 8.0 o successivo.
2. Collegare il tablet a una rete che possa raggiungere l'indirizzo LAN della Zebra.
3. Aprire **Mostra impostazioni** e inserire l'IP della Zebra, il nome che si vuole visualizzare nel portale e la porta di stampa (normalmente 9100).
4. Premere **Salva e avvia** e attendere lo stato **Pronto**. Consentire le notifiche per vedere lo stato del servizio.
5. Eseguire **Verifica collegamento LAN**, poi **Stampa un'etichetta di prova**.
6. Premere **Apri GLS nell'app**, accedere al proprio account e aprire le impostazioni stampante del sito.
7. Nel sito scegliere **Etichettatrici ZPL → Usa LAN**, indicare l'IP della Zebra e confermare con **Utilizza dispositivo**.
8. Eseguire una stampa di spedizione. La sezione **Attività di stampa** mostra ricezione, invio ed eventuali errori.

Il browser integrato presenta il sito in modalità desktop e gestisce direttamente le chiamate locali WLCS. Non occorre installare un certificato sul tablet per questa modalità. Le credenziali GLS vengono inserite nel sito; l'app non implementa un archivio separato di password.

## Aggiornamento 1.5.0: nomi delle stampanti e scelta A4

I due pulsanti GLS sono in cima; le impostazioni sono sotto, richiudibili e inizialmente chiuse sui dispositivi configurati. Aprire GLS usa i valori salvati, senza salvare un IP modificato accidentalmente. Il browser ha **Esci**, che termina direttamente l'interfaccia lasciando attivo il servizio. `SystemBars` protegge l'area dei comandi Android con uno sfondo scuro e icone chiare, gestendo insets, tastiera e barre laterali.

`/GetPrintersList` espone l'alias Zebra, i nomi reali annunciati dalle stampanti di rete rilevate e **Scegli stampante A4…**. `NetworkPrinters` cerca i servizi DNS-SD `_ipp._tcp.`, `_ipps._tcp.` e `_printer._tcp.` per 8 secondi, all'avvio/apertura della schermata e con aggiornamento manuale; le ricerche automatiche sono distanziate di almeno 30 secondi. I nomi sono sanitizzati, deduplicati e mantenuti solo in memoria. Non vengono inseriti produttori fissi. Il precedente nome A4 resta riconosciuto solo per compatibilità, senza essere proposto.

Android non espone a una normale app la lista di tutte le stampanti gestite dagli altri servizi di stampa. La ricerca di rete non sostituisce quel catalogo, non verifica la capacità A4 e non garantisce che il dispositivo sia pronto. La scelta fisica finale avviene sempre nel pannello Android, anche se il nome era già selezionato nel portale: le API pubbliche non permettono all'app di preselezionarlo. **Scegli stampante A4…** copre anche i dispositivi non annunciati in rete. [API PrintManager](https://developer.android.com/reference/android/print/PrintManager), [ricerca NSD](https://developer.android.com/develop/connectivity/wifi/use-nsd).

`A4PrintRequest` valida tutti i documenti prima dell'invio. Ogni singola `/PrintPdf` nel browser integrato apre il pannello Android con il PDF originale e il formato A4; i lotti restano nell'elenco documenti per evitare dialoghi concorrenti. Qualsiasi nome diverso dalla Zebra configurata viene rifiutato sulle rotte termiche, evitando l'inoltro accidentale alla Zebra.

L'integrazione A4 nativa riguarda il browser integrato. Il listener per browser esterni continua a restituire 501 a `/PrintPdf`: la comparsa della destinazione nell'elenco non modifica questa limitazione. Il precedente problema intermittente del browser esterno non viene dichiarato risolto in questa versione.

Le dimensioni del rotolo e la calibrazione devono corrispondere al formato termico selezionato in GLS. Dalla 1.3.0 **Adatta il contenuto all'etichetta** riduce i formati GLS verificati nell'area disponibile con un margine configurabile, inizialmente 2 mm. La scansione dei barcode dell'etichetta reale fa parte del collaudo sulla stampante.

## Adattamento dei formati GLS acquisiti (1.3.2)

È stato ricevuto il file operativo: contiene ZPL nativo (`A0/AD/AQ`, `GB`, `FB`, `BY/BC`, `BX ECC200`) con un logo `GFA` compresso RLE. Diversamente dalla demo, non è un'unica immagine. I riquadri hanno un'estensione certa fino a **808 punti**: per esempio `FO4,417` + `GB804,378,4`. Questo supera di 8 punti (1 mm) l'area di 800 punti del supporto 100 mm a 203 dpi. Altri elementi, inclusi font e barcode, devono comunque essere verificati nella stampa fisica.

`ZplFit` calcola l'ingombro dei riquadri/raster e applica fattori di riduzione indipendenti per larghezza e altezza, senza ingrandire. Sul campione nativo: larghezza disponibile 800−32=768 punti; fattore X 768/808≈0,950495; fattore Y=1. Il bordo destro dei riquadri preparati risulta 784. I 20 campi `FD/FV` del file originale sono conservati esattamente, inclusi contenuti dei due barcode. La verifica sui due ZIP è locale con `analysis/LabelFitProbe.java`; non invia dati o lavori alla Zebra.

I testi mantengono il font nativo con dimensioni adattate, salvo il campo privacy riconosciuto descritto sotto; le immagini sono ricampionate in bianco/nero senza antialias, i barcode BC/BX restano comandi nativi. I moduli dei barcode vengono quantizzati a punti interi: nel campione BY resta 3, BC resta alto 235 punti, BX mantiene il modulo originale da 4 punti nella 1.3.2 (arrotondamento al punto più vicino, senza ingrandire il modulo originale). Il Data Matrix mantiene moduli quadrati. Non viene rasterizzato l'intero layout nativo né riscritta l'informazione codificata. Non si tratta di una validazione di qualità o conformità dei barcode: serve il lettore effettivo.

La 1.3.2 riconosce lo specifico campo privacy GLS (`FO4,185`, `AQN,10,10` e testo pubblico completo noto) insieme al Data Matrix `FO585,195` / `BXN,4,200`. Mantiene la stessa origine trasformata del layout, senza spostamenti autonomi, ritorni a capo o cambi dei dati FD/FV. Il testo resta su una sola riga: viene usato il font scalabile nativo 0, con altezza 18 punti e larghezza massima calcolata conservativamente per ogni carattere, lasciando 4 punti liberi prima del Data Matrix. Sul campione 100 x 150 / 203 dpi risulta `FO20,201` e `A0N,18,8`; il Data Matrix resta in `FO572,211` con modulo 4. La larghezza massima teorica del testo termina a x=508, prima dell'area del codice a x=572. Non viene introdotto alcun footer. La correzione riguarda il modello GLS osservato.

Per una singola immagine completa, come la demo, viene applicato un unico fattore proporzionale. Il parser grafico supporta GFA esadecimale/RLE, B64 e Z64 con CRC verificato, controllo delle dimensioni e limite di decompressione. Il bitmap viene emesso come GFA esadecimale. Le dimensioni dei dati di rete possono quindi crescere rispetto all'originale compresso.

La posizione base viene normalizzata a `LH0,0`, `LS0`, `LT0` nel formato, senza salvare una configurazione permanente con JUS né eseguire un reset della stampante. L'ingombro automatico usa riquadri e raster: non è un renderer completo dei font della Zebra e non può certificare l'assenza di sovrapposizioni per qualsiasi contenuto variabile. Comandi sconosciuti, font/rotazioni non gestiti, riduzioni superiori al 50% o moduli troppo piccoli sono rifiutati prima dell'invio. Il controllo **Adatta il contenuto** può essere disattivato per usare la modalità precedente; disattivando **Applica dimensioni** si mantiene l'originale.

L'adattamento è inizialmente attivo nella configurazione Android, con margine 2 mm. L'etichetta di prova interna lo bypassa perché deve misurare il supporto fisico. I lavori già accodati mantengono il profilo precedente. Le distinte A4 non passano da questo codice. L'utente ha confermato il rientro del layout con la 1.3.0; la 1.3.2 con Data Matrix e privacy corretti resta da collaudare fisicamente sul Lenovo/Zebra.

La sezione Diagnosi stampa e la funzione di acquisizione/esportazione ZPL sono state rimosse nella 1.3.2. All'avvio vengono eliminati esclusivamente i vecchi file privati di tale funzione; i file esportati manualmente restano nelle cartelle scelte dall'utente.

## Dimensioni delle etichette (1.2.0)

**Formato etichette Zebra** permette di salvare larghezza e altezza in millimetri, anche decimali, e risoluzione 203/300 dpi. La testina Zebra da 203 dpi usa 8 punti/mm, quella da 300 dpi 12 punti/mm: **100 × 150 mm → 800 × 1200 punti a 203 dpi**. La larghezza ammessa per l'area di stampa della ZD421 è 1–104 mm, l'altezza 1–991 mm; i limiti fisici del supporto effettivo restano quelli della stampante. La risoluzione selezionata deve corrispondere alla testina: selezionare 300 dpi non aggiorna né scala automaticamente un layout GLS generato per 203 dpi.

Con **Applica dimensioni allo ZPL** attivo (valore iniziale), `LabelFormat` inserisce `^PW`/`^LL` subito dopo ogni `^XA` e sostituisce i corrispondenti comandi di area all'interno del formato. Se il sito include il parametro facoltativo Y/N di `^LL`, il parametro viene conservato e viene modificata solo la lunghezza. Questo dà precedenza alle misure salvate, mantenendo il contenuto delle etichette. L'intero lavoro viene preparato prima dell'accodamento; ogni lavoro mantiene una copia immutabile del profilo ricevuto, anche se le preferenze vengono modificate durante l'invio.

Il parser conserva i campi `^FD`/`^FV`/`^SN`, i commenti `^FX`, le immagini ASCII `^GFA` e i payload binari `^GFB`/`^GFC` delimitati dalla lunghezza dichiarata. Non usa sostituzioni regex sui byte delle immagini. I lavori EPL vengono inoltrati originali. Sintassi con prefissi/delimitatori modificati, unità o densità alternative, formati memorizzati/richiamati e download binari diversi da GF non sono riscritti: il lavoro viene rifiutato con indicazione di disattivare il formato personalizzato. Con l'opzione disattivata, i comandi originali passano senza questa elaborazione.

Il comando standard `^LL` non cambia il tipo di supporto né la configurazione del sensore. Con supporti a spazio/tacca, il passo fisico resta determinato anche dalla calibrazione della stampante. L'app non avvia una calibrazione automatica. La modalità 1.2.0, disponibile disattivando l'adattamento, cambia soltanto PW/LL. Le distinte PDF A4 restano separate dal profilo Zebra.

L'etichetta di prova include il profilo scelto e un bordo a circa 2 mm dai margini. Riferimenti: [specifiche ZD421: risoluzione e punti/mm](https://www.zebra.com/us/en/products/printers/desktop/zd400-series/zd421.html), [comando grafico GF](https://docs.zebra.com/content/tcm/us/en/printers/software/zpl-pg/zpl-commands/%5Egf.html), [guida programmazione ZPL](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/zpl-zbi2-pg-en.pdf).

## Funzioni disponibili

- Collegamento GLS dentro l'app e servizio locale compatibile WLCS su HTTP/HTTPS.
- Invio ZPL/EPL alla Zebra configurata, indipendente dalle code e dai driver Windows.
- Coda sequenziale con notifiche, annullamento e timeout sulle operazioni di rete.
- Prova di connessione, etichetta di test e importazione manuale di file ZPL/EPL.
- File di compatibilità WLCS nella cartella privata virtuale `/LabelBridge`.
- Distinte PDF A4 tramite il framework di stampa Android e un servizio di stampa attivo sul tablet, nella stessa sessione GLS delle etichette.
- Menu compatto ⋮ con documenti PDF ricevuti, stampa della pagina visualizzata e impostazioni.

Tutte le rotte di stampa termica vengono indirizzate alla Zebra configurata nell'app. Il campo `PrinterName` del sito non viene usato per aprire connessioni verso stampanti arbitrarie. Le rotte con nome “ViaDriver” o “ViaSerialPort” sono adattate al trasporto LAN: non installano driver Windows e non utilizzano una seriale Android.

Il browser integrato gestisce i PDF ricevuti come download HTTPS GLS, URL `blob:`/`data:application/pdf`, richiesta WLCS `/PrintPdf` (`PdfItems[].PdfData`) o salvataggio PDF tramite `/WriteFile`. Il documento propone **Scegli stampante…**, che apre il dialogo Android con A4 come formato iniziale. L'utente sceglie la stampante disponibile e conferma. Le copie e l'orientamento si scelgono nel dialogo Android, senza applicare automaticamente le opzioni Windows di `PrintPdfSettings`.

`A4PdfAdapter` trasferisce il **PDF originale senza rasterizzarlo o modificarlo** allo spooler Android, fornendo tutte le pagine e dichiarando `ALL_PAGES`, come il `PrintFileDocumentAdapter` di AOSP. Il sistema gestisce la selezione delle pagine. Il trasferimento avviene fuori dal thread UI e rispetta l'annullamento. Il riconoscimento iniziale verifica l'intestazione `%PDF-`; validazione strutturale, anteprima e stampa sono affidate al sistema Android. Limite per documento/richiesta: 10 MB. Non viene aperta una connessione alla Zebra.

Il menu **Documenti A4 ricevuti** recupera fino a 30 PDF dalla cache dopo la riapertura. La cache non è un archivio permanente. **Stampa pagina visualizzata…** è una voce distinta e richiede conferma, così non viene scambiata per la generazione della distinta. Le chiamate GLS `window.print()` vengono collegate a questa stampa della pagina. La chiusura automatica JavaScript dei popup dopo `print()` è sospesa per mantenere il documento disponibile.

Le rotte HTTP/HTTPS del servizio per browser esterni non possono aprire il dialogo Android in background: `/PrintPdf` lì restituisce HTTP 501 e invita a usare il browser integrato. Nessun percorso PDF viene instradato alla Zebra. Restano da collaudare i documenti reali prodotti dal sito autenticato, in particolare eventuali download che richiedano un POST non ripetibile.

Le risposte positive delle API di stampa preservano la stringa JSON vuota `""` del renderer originale e indicano che il lavoro è stato accodato. **Inviato alla Zebra** conferma l'invio dei byte, non il completamento fisico della stampa. Dopo un errore di esito incerto l'app non reinvia automaticamente, per evitare etichette duplicate.

## Browser esterno: opzione avanzata

Le porte predefinite sono `http://127.0.0.1:1412` e `https://127.0.0.1:1443`. I listener sono limitati al loopback del tablet. Sono accettate richieste del sito `https://weblabeling.gls-italy.com` e richieste native locali senza header Origin.

L'app crea una propria identità TLS per ciascuna installazione. **Esporta certificato locale** esporta la sola CA pubblica. La chiave privata resta nella memoria privata dell'app. Per usare HTTPS da un browser esterno può essere necessario distribuire/attendere il certificato e consentire l'accesso al loopback nel browser. Non si devono ignorare gli errori TLS del sito GLS.

Questa configurazione non è richiesta dal browser integrato. La sua integrazione usa uno script all'avvio delle sole pagine dell'origine GLS e un canale `onJsPrompt` con controllo nativo dell'URL sorgente. Non usa un'interfaccia JavaScript esposta a tutte le origini e non disabilita la verifica dei certificati HTTPS.

Il supporto `DOCUMENT_START_SCRIPT` deve essere disponibile in Android System WebView. Se manca, l'app richiede l'aggiornamento del componente WebView.

## Intune

L'APK è autonomo: non contiene l'Intune SDK, un controllo di enrollment, licenze MDM o funzionalità bloccate in assenza di Intune. Può essere distribuito anche come normale app aziendale. Eventuali restrizioni di installazione, rete o accesso al sito imposte dal dispositivo gestito restano di competenza dell'amministratore: l'app non le rimuove.

Le eventuali configurazioni Android già fornite dall'amministratore vengono usate solo come valori iniziali. Sono supportate le chiavi `printer_host`, `printer_alias`, `port`, `httpPort` e `httpsPort`; i parametri salvati localmente hanno precedenza. Nessun valore gestito è obbligatorio.

## Progetto e compilazione

- Java 8 per il codice applicativo, JDK 17 per la compilazione.
- Android `minSdk 26`, `compileSdk 36`, `targetSdk 36`.
- Android Gradle Plugin 8.13.2 e Gradle 8.13.
- Modulo `core`: protocollo WLCS, server HTTP, file privati, trasporto TCP.
- Modulo `app`: interfaccia, servizio Android, browser GLS, coda e TLS.

Con Android Studio, aprire questa cartella e impostare l'SDK locale. Con la toolchain preparata nella sessione:

```text
python setup_signing.py
python build_app.py :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
node tests/bridge-js.test.cjs
```

Il keystore di firma e le password sono in `.local/`, esclusa dal controllo versione e dall'archivio sorgenti distribuito. **Conservare una copia privata di `.local/signing.properties` e `.local/signing/labelbridge.p12`**: servono per firmare gli aggiornamenti con la stessa identità. Non pubblicarli insieme al codice.

Gli strumenti scaricati e le cache restano in `.toolchain/`; non sono inclusi nell'APK o nell'archivio sorgenti. Su un'altra macchina si possono usare JDK, Gradle e Android SDK già installati, oppure Android Studio. Per una build di sviluppo usare `:app:assembleDebug`; la build release richiede una configurazione di firma locale.

## Verifiche

I test coprono il protocollo, i nomi dei campi, null JSON, instradamento dei comandi, rifiuto dei PDF, CORS, richieste HTTP chunked e isolamento dei file. I test JavaScript verificano `fetch`, XHR sincrono/asincrono, risposte JSON, abort e conservazione delle richieste web esterne.

I test Robolectric coprono apertura dell'interfaccia senza Intune, identità TLS con nomi localhost, conservazione dei byte PDF, annullamento prima della scrittura e rifiuto di dati non PDF/oltre il limite. I test JavaScript includono `window.print()`, acquisizione PDF blob e conservazione dei collegamenti esterni. Il confronto differenziale con il metodo compilato originale è ripetibile con `python core/verify.py` dalla cartella del progetto originale WLCS; usa solo loopback e richiede il binario di riferimento originale.

I test del profilo etichetta verificano mm/punti a 203/300 dpi, sostituzione delle misure su più etichette, conservazione di campi/commenti/grafica ASCII e binaria, modalità originale ed EPL, dati non supportati e limiti delle dimensioni. I test Android verificano la migrazione dalle preferenze precedenti, la persistenza e l'invio effettivo della coda a un ricevitore TCP loopback, con e senza formato personalizzato. Questi test non inviano nulla a stampanti fisiche.

I test Android verificano anche la rimozione dei controlli di diagnosi e la pulizia mirata dei vecchi file privati, conservando gli altri documenti.

I test di adattamento verificano il rientro dei riquadri, la conservazione dei dati e dei comandi barcode nativi, grafica RLE e Z64/CRC, riduzione dei bitmap con padding bianco, etichette multiple e rifiuto dei formati non gestiti. I dati dei campioni dell'utente non sono inclusi nei test distribuiti o nello ZIP sorgenti.

La compilazione e i test automatici non sostituiscono una prova autenticata sul portale GLS dal Lenovo, una stampa fisica sulla ZD421 e una distinta A4 su una stampante disponibile. L'app non è un prodotto ufficiale GLS o Zebra: i valori identificativi WLCS restituiti dalle API preservano il contratto del programma recuperato.

Riferimenti di implementazione: [stampa HTML WebView e limiti](https://developer.android.com/training/printing/html-docs), [adattatore PDF AOSP](https://github.com/aosp-mirror/platform_frameworks_base/blob/master/core/java/android/print/PrintFileDocumentAdapter.java). La UI non mostra la precedente dicitura sull'indipendenza da Intune.

## Dipendenze

Gson (Apache 2.0), AndroidX Core/WebKit (Apache 2.0), Bouncy Castle (licenza Bouncy Castle/MIT). JUnit e Robolectric sono dipendenze di test. Le risorse del sito GLS vengono caricate dal sito durante l'uso, non ridistribuite nell'APK.
