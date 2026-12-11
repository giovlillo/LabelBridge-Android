# LabelBridge — changelog completo

Aggiornato all'**11 dicembre 2026**. Cronologia ricostruita dalle richieste, dalle evidenze di lavoro e dal confronto dei **nove archivi sorgenti distribuiti**. Il registro JSON allegato contiene gli hash effettivi dei pacchetti e l'elenco dei file aggiunti, modificati o rimossi tra release.

Le date di creazione/modifica dei file non sono state considerate date ufficiali di rilascio. La versione di compatibilità restituita a GLS resta **WLCS 1.5.0**: non è la versione dell'app Android.

## Quadro delle versioni

| Versione | versionCode | Cambiamento principale | Stato rispetto alla consegna attuale |
| --- | ---: | --- | --- |
| 1.0.0 | 1 | Prima app Android, browser GLS e stampa ZPL/EPL LAN | Superata |
| 1.1.0 | 2 | Distinte A4/UTAX nel browser integrato e revisione della barra | Superata |
| 1.2.0 | 3 | Dimensioni etichette e DPI modificabili; area PW/LL | Superata |
| 1.2.1 | 4 | Acquisizione manuale dei lavori per analizzare il taglio | Superata; acquisizione poi rimossa |
| 1.3.0 | 5 | Adattamento reale del layout e margine configurabile | Superata; riduceva eccessivamente BX da 4 a 3 punti |
| 1.3.1 | 6 | Correzione dei moduli BX e privacy sotto il riquadro | Superata: posizione della privacy non conforme alla richiesta successiva |
| 1.3.2 | 7 | Privacy ridotta nella posizione originale; rimozione della diagnosi | Superata |
| 1.4.0 | 8 | Accesso operatore, contrasto navigazione, uscita diretta e destinazione UTAX A4 nel portale | Superata |
| **1.5.0** | **9** | **Stampanti A4 senza produttore fisso, nomi reali di rete e scelta Android** | **Ultima release applicativa disponibile** |

## 1.5.0 — 8 novembre 2026: stampanti A4 indipendenti dal produttore

Pubblicazione iniziale su GitHub: **11 dicembre 2026**, repository privata. Autore: **Giovanni Lillo**, riportato anche nell’app. Aggiunti README di presentazione, schermate selezionate, indicazioni per i contributi e workflow di verifica; allineato il wrapper alla toolchain Gradle 8.13.

- Rimosso il nome UTAX dalle azioni visibili e dall'elenco proposto a GLS. Era un riferimento fisso, non il risultato del rilevamento.
- Aggiunta ricerca DNS-SD dei servizi IPP, IPPS e printer per mostrare i nomi realmente annunciati in rete. Nessun produttore predefinito e nessun IP A4 richiesto.
- Ricerca limitata a 8 secondi, aggiornamento automatico distanziato di 30 secondi, aggiornamento manuale e annullamento dei callback obsoleti. Nomi filtrati, deduplicati e mantenuti solo in memoria.
- Aggiunta azione generica **Scegli stampante A4…** e rinominata la sezione **Stampanti per le distinte A4**. Il pannello Android resta disponibile per i dispositivi non annunciati in rete.
- Ogni singola `/PrintPdf` nel browser integrato apre la scelta Android con PDF originale e A4, indipendentemente dal nome. I lotti restano accessibili da Documenti A4 ricevuti. Il precedente alias fisso viene tollerato per le preferenze salvate, senza essere mostrato.
- Rafforzata la separazione: nomi A4 o obsoleti nelle rotte termiche non possono essere inoltrati alla Zebra.

Android non permette alle normali app di enumerare le stampanti degli altri servizi o di preselezionare il dispositivo nel proprio pannello. I nomi DNS-SD non attestano capacità A4 o stato pronto: l'utente sceglie e conferma sempre la stampante fisica nel pannello Android. Nessun invio PDF diretto ai dispositivi scoperti.

Verifica automatica: **49 test superati**, zero errori Android lint e verifica JavaScript superata. Rilevamento sulla LAN del Lenovo e distinta reale restano da collaudare sul dispositivo. Il supporto nativo A4 è nel browser integrato; `/PrintPdf` esterno e il precedente problema intermittente esterno restano invariati.

## 1.4.0 — 8 novembre 2026: navigazione e destinazione A4

- Aggiunto `SystemBars`, condiviso tra schermata principale e browser: sfondo scuro dietro i comandi Android, icone chiare e gestione degli insets anche con edge-to-edge e barra laterale.
- Spostati in cima **Apri GLS nell’app** e **Apri GLS nel browser esterno**.
- Impostazioni sotto le azioni principali, espandibili e inizialmente chiuse quando è già presente una configurazione. I pulsanti di apertura usano i valori salvati; un IP modificato senza Salva non viene applicato.
- Aggiunto **Esci** nella barra del browser e nel menu: chiusura diretta dell'interfaccia senza percorrere la cronologia, mantenendo il servizio e i lavori ricevuti. Il ritorno alle impostazioni riusa la schermata principale.
- Corretto l'elenco WLCS `/GetPrintersList`, che prima conteneva solo la Zebra: aggiunta **UTAX A4 (stampa Android)**, destinazione per le distinte PDF. Non è un rilevamento automatico della UTAX di rete.
- Aggiunto `A4PrintRequest`: validazione dell'intera richiesta prima della stampa e apertura diretta del pannello Android per un singolo PDF indirizzato alla destinazione A4 nel browser integrato. PDF generici e multipli restano accessibili dal percorso documenti A4.
- Aggiunto collegamento alle impostazioni di stampa Android per la selezione/configurazione del servizio UTAX.
- Impedito l'invio alla Zebra di lavori termici con destinazione UTAX A4 e di contenuti PDF grezzi sulle rotte termiche; riservato il nome A4 per evitare collisioni con l'alias Zebra.
- Aggiornati test, verifica del pacchetto e documentazione. Algoritmo di adattamento delle etichette e posizione della privacy della 1.3.2 conservati.

Il nome UTAX ora è fornito al portale; la stampante fisica si seleziona nel dialogo Android. Il collaudo autenticato di una distinta reale sulla UTAX resta sul tablet. Il supporto nativo A4 rimane nel browser integrato; il listener esterno `/PrintPdf` continua a restituire 501 e l'intermittenza esterna segnalata in precedenza resta da accertare.

Verifica automatica: **43 test superati**, zero errori Android lint e test JavaScript superato. I controlli grafici coprono Android 9 e 15; la verifica fisica del contrasto sul Lenovo e della distinta UTAX resta da eseguire.

## 1.3.2 — privacy nella posizione originale e rimozione della diagnosi

### Modifiche rispetto alla 1.3.1

- Eliminato lo spostamento della dicitura privacy sotto il riquadro e lo spazio aggiuntivo che veniva riservato al footer.
- Conservata l'origine della privacy nella trasformazione comune del modello GLS; nessuno spostamento autonomo, nessuna nuova riga e nessun ritorno a capo.
- Ridotto il campo pubblico GLS riconosciuto con un font Zebra scalabile nativo 0, per farlo rientrare prima del Data Matrix. Sul profilo 100 × 150 mm / 203 dpi: `FO20,201`, `A0N,18,8`.
- Riconoscimento circoscritto al testo e alla geometria osservati, compresa la presenza del Data Matrix `FO585,195` / `BXN,4,200` nel sorgente.
- Conservati testo completo, ordine e byte dei campi FD/FV, oltre alla correzione dei moduli BX introdotta nella 1.3.1.
- Rimossa la sezione **Diagnosi stampa** con stato, acquisizione, esportazione e cancellazione.
- Rimossi `PrintCapture`, i collegamenti dalla coda e i test della funzione ormai ritirata.
- Aggiunta pulizia dei vecchi file privati noti di acquisizione all'avvio. Gli ZIP esportati nelle cartelle scelte dall'utente non vengono rimossi.
- Aggiornati controlli di confezionamento e istruzioni: il pacchetto viene rifiutato se contiene ancora la classe o le diciture dei controlli rimossi.

### Verifiche

33 test superati, zero errori Android lint, APK firmato e verificato. I test delle origini dimostrano che la privacy segue lo stesso adattamento degli altri campi su più profili. I due campioni operativi conservano rispettivamente 20 e 19 campi FD/FV; BY=3, BC alto 235 e BX=4 sul profilo confermato. Il bordo destro dei riquadri è 784 punti.

La leggibilità fisica finale del testo ridotto e la scansione dei codici devono essere confermate sulla Zebra. Il comportamento intermittente del browser esterno è un problema segnalato, non una correzione già realizzata.

## 1.3.1 — moduli Data Matrix e primo intervento sulla privacy

### Modifiche rispetto alla 1.3.0

- Sostituito l'arrotondamento sempre verso il basso dei moduli BX con l'arrotondamento al punto intero più vicino.
- Una riduzione del layout di circa il 5% non fa più diventare un modulo da 4 punti un modulo da 3, con perdita del 25% della dimensione del codice.
- Mantenuti moduli quadrati e comandi barcode nativi; i dati codificati non vengono riscritti.
- Aggiunta la rilevazione delle altezze richieste di alcuni testi per stimare il limite inferiore del contenuto.
- Riconosciuto il campo privacy GLS e spostato sotto il riquadro principale, con font scalabile e blocco di testo fino a tre righe.
- Riservati 72 punti verticali per distacco e testo; sul campione il nuovo campo era in `FO16,832`.
- Aggiunti test specifici di arrotondamento, conservazione dei campi e gestione della privacy.

### Superamento della soluzione

Questa disposizione della privacy è stata successivamente esclusa dall'utente: il testo deve restare nella posizione originale, con sola riduzione. La **1.3.2 annulla il trasferimento nel footer** e mantiene la correzione dei moduli BX. La 1.3.1 rimane negli artefatti storici e non è la versione da installare per il requisito corrente.

## 1.3.0 — adattamento del contenuto operativo GLS

### Modifiche rispetto alla 1.2.1

- Introdotto `ZplFit` per ridurre realmente coordinate, riquadri, font gestiti e immagini, anziché cambiare solo l'area di stampa.
- Aggiunte l'opzione **Adatta il contenuto all'etichetta** e l'impostazione **Margine di sicurezza**, inizialmente 2 mm nelle preferenze mancanti.
- Calcolo separato del fattore X/Y per il layout nativo e fattore proporzionale unico per una singola immagine completa.
- Gestione dei comandi osservati nei campioni: FO, GB, A0/AD/AQ, FB, BY/BC, BX ECC200 e altri comandi di controllo consentiti.
- Gestione GFA ASCII, compressione RLE Zebra, B64 e Z64 con verifica CRC e limiti di decompressione.
- Normalizzazione dell'origine del formato con LH0,0 / LS0 / LT0, senza reset, calibrazione o salvataggio permanente sulla stampante.
- Conservazione opaca dei dati FD/FV e rifiuto preventivo di sintassi, rotazioni o trasformazioni non gestite.
- Rifiuto delle riduzioni oltre il 50% e dei moduli troppo piccoli.
- L'etichetta di prova interna bypassa l'adattamento per misurare il supporto fisico.
- Estesi i metadati di acquisizione con stato di adattamento e margine.

### Evidenze e limite emerso

La demo del portale era un raster di 792 × 1181 punti; l'etichetta operativa era ZPL nativo con riquadri fino a 808 punti. Sul supporto da 800 punti il nuovo adattamento porta i riquadri entro 784.

L'utente ha confermato che il ridimensionamento corregge il taglio. È stato poi segnalato un Data Matrix troppo piccolo: in questa release il calcolo verso il basso portava BX da modulo 4 a 3. Inoltre la dicitura privacy poteva sovrapporsi al codice. I due aspetti sono stati affrontati nelle release successive.

## 1.2.1 — acquisizione esplicita per l'analisi del taglio

### Modifiche rispetto alla 1.2.0

- Aggiunta la sezione **Diagnosi stampa**.
- Aggiunta l'acquisizione, attivata esplicitamente, del primo comando del prossimo lavoro di stampa.
- Memorizzazione privata di uno ZIP con `originale.zpl`, `preparato-per-invio.zpl` e `informazioni.json`.
- Conservazione dei byte secondo la codifica realmente usata dalla coda e dei metadati del profilo.
- Possibilità di esportare lo ZIP tramite selettore documenti Android e di annullare/eliminare la copia privata.
- Una nuova acquisizione sostituiva la precedente; i lavori ordinari non venivano acquisiti senza attivazione.
- Gestita la cancellazione delle scritture pendenti e l'esportazione senza trattenere il lock durante operazioni lente del provider di documenti.
- Acquisizione dell'originale anche quando la preparazione rifiutava lo ZPL, prima della trasmissione TCP.

### Scopo e stato attuale

La funzione serviva a distinguere il taglio dovuto al layout da altri aspetti della configurazione. Non introduceva ancora la riduzione del contenuto e non certificava una stampa fisica riuscita. Non inviava dati a servizi esterni.

La funzione è stata **rimossa nella 1.3.2 su richiesta dell'utente**. La normale sezione Attività di stampa resta presente.

## 1.2.0 — dimensioni e DPI configurabili

### Modifiche rispetto alla 1.1.0

- Aggiunta la sezione **Formato etichette Zebra**: larghezza e altezza in millimetri, anche decimali, e selezione 203/300 dpi.
- Impostati i valori iniziali confermati dall'utente: **100 × 150 mm, 203 dpi**.
- Conversione in punti Zebra: 8 punti/mm a 203 dpi, 12 punti/mm a 300 dpi.
- Aggiunti `LabelFormat` e il profilo immutabile associato a `BridgeConfig`.
- Aggiunta l'opzione **Applica dimensioni allo ZPL**: inserimento/sostituzione PW/LL per ogni formato XA/XZ.
- Conservazione del flag facoltativo Y/N di LL e dei campi, commenti e payload grafici gestiti.
- Rifiuto preventivo della sintassi incompatibile con la riscrittura; disattivando l'opzione si conserva il comando originale.
- Preparazione integrale della richiesta prima dell'accodamento e conservazione del profilo associato al lavoro.
- Aggiornata l'etichetta di prova con dimensioni, DPI e bordo a circa 2 mm dai margini.
- Aggiornati preferenze, interfaccia, test e controlli sul pacchetto.

### Limite della release

PW/LL impostavano solo l'area: non riducevano coordinate o contenuti. Per questo impostare 98 mm non poteva risolvere un modello GLS più largo della carta. La riduzione reale viene introdotta nella 1.3.0. Le distinte UTAX restavano sul percorso A4.

## 1.1.0 — distinte A4 nella stessa sessione GLS

### Modifiche rispetto alla 1.0.0

- Aggiunto `A4PdfAdapter` per trasferire il PDF originale allo spooler Android senza conversione in ZPL.
- Gestione nel browser integrato di `/PrintPdf`, download HTTPS GLS, PDF blob/data e PDF salvati tramite `/WriteFile`.
- Aggiunti dialogo **Documento GLS · stampa A4**, comando **Stampa su UTAX…**, condivisione e elenco dei documenti A4 ricevuti.
- Proposta A4 nel dialogo Android; la stampante viene scelta dall'operatore nel servizio di stampa.
- Gestite le chiamate `window.print()` tramite conferma della pagina e preservate le finestre di stampa aperte dal sito.
- Sostituito il pulsante prominente **Stampa A4** con il menu **⋮**. La funzione di stampa della pagina resta come **Stampa pagina visualizzata…**: non genera una distinta né sostituisce la creazione del PDF GLS.
- Rimossa dall'interfaccia la dicitura **App indipendente: utilizzabile senza Intune**.
- Aggiunti test sul PDF, annullamento e rifiuto dei dati non validi.

### Distinzione tra browser

Il supporto nativo A4 riguarda il browser integrato. Il listener HTTP/HTTPS per il browser esterno continua a rispondere HTTP 501 a `/PrintPdf`. Un browser esterno può avere proprie funzioni PDF/stampa, ma non riceve automaticamente la stessa integrazione Android dell'app.

## 1.0.0 — prima release Android

### Funzionalità iniziali

- App Android autonoma con configurazione di IP/nome host, alias della Zebra e porta TCP.
- Browser GLS integrato in modalità desktop con intercettazione delle API WLCS su localhost.
- Supporto fetch e XMLHttpRequest sincrono/asincrono, preservando le richieste web non locali.
- Riproduzione delle API di rilevamento, elenco stampanti, stampa termica e file privati.
- Listener locali HTTP/HTTPS configurabili, inizialmente 1412 e 1443.
- CA e certificato server generati per installazione; esportazione della sola CA pubblica per l'uso esterno facoltativo.
- Servizio foreground con notifica e comandi di apertura/arresto.
- Coda sequenziale con limiti, timeout, annullamento e attività dei lavori.
- Verifica della connessione LAN, etichetta di prova e importazione manuale ZPL/EPL.
- Instradamento delle rotte storiche ViaDriver/ViaSerialPort verso la Zebra LAN configurata.
- Archiviazione delle API WLCS in directory privata e risposta di stampa compatibile `""`.
- Firma release stabile, controlli del pacchetto, test core/Android/JavaScript e confronto differenziale del trasporto originale.

### Perimetro iniziale

Nessun driver Windows, nessun SDK Intune richiesto, nessun servizio cloud di stampa e nessuna conversione PDF verso la Zebra. La gestione nativa delle distinte A4 arriva con la 1.1.0; le dimensioni configurabili arrivano con la 1.2.0.

## Revisione documentale del 20 ottobre 2026

Aggiunti manuale tecnico, changelog completo, guida operativa con caso browser esterno, registro degli hash e copia HTML consultabile offline. **Nessun nuovo versionCode e nessuna modifica all'APK 1.3.2.**

Il caso browser esterno è registrato come problema aperto: stampe iniziali riuscite, poi mancata uscita senza errore visibile sul sito, browser integrato funzionante. Non sono disponibili i corrispondenti eventi di Attività di stampa. Non vengono attribuite cause o dichiarate correzioni senza evidenza.
