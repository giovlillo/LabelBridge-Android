# Installazione e primo avvio

1. Installa **LabelBridge-1.5.0.apk** sul Lenovo. Se è già presente una versione precedente, installa l'aggiornamento senza disinstallarla: la configurazione viene conservata.
2. Apri **Mostra impostazioni** e inserisci l'**IP della Zebra ZD421**; lascia la porta **9100** se è quella configurata sulla stampante. Alla prima configurazione i campi sono già aperti.
3. Premi **Salva e avvia**, poi **Verifica collegamento LAN**.
4. Premi **Stampa un'etichetta di prova**.
5. Premi **Apri GLS nell'app** e accedi a WebLabeling.
6. Nel sito scegli **Etichettatrici ZPL → Usa LAN**, inserisci l'IP della Zebra e premi **Utilizza dispositivo**.
7. Stampa una spedizione e verifica dimensioni e leggibilità dei codici a barre.

La stampante può essere collegata via cavo e il tablet via Wi-Fi, purché il tablet raggiunga la rete della Zebra.

## Uso quotidiano e uscita (1.4.0)

I pulsanti **Apri GLS nell’app** e **Apri GLS nel browser esterno** si trovano in cima, prima delle impostazioni. Usano la configurazione già salvata: per cambiare IP o formato apri **Mostra impostazioni**, modifica i campi e premi **Salva e avvia**. Sui tablet già configurati i campi restano chiusi per evitare modifiche involontarie.

Il browser integrato ha un pulsante **Esci** sempre visibile: chiude direttamente l'interfaccia dell'app senza ripercorrere la cronologia GLS. Il servizio di stampa rimane attivo e i lavori già ricevuti non vengono annullati. **⋮ → Impostazioni stampante** torna alla configurazione. La zona dei comandi Android ha uno sfondo scuro con icone chiare, anche nei layout edge-to-edge.

## Formato etichette Zebra

La sezione **Formato etichette Zebra** contiene **Larghezza etichetta (mm)**, **Altezza etichetta (mm)** e **Risoluzione della Zebra**. I valori iniziali sono **100 × 150 mm, 203 dpi**, come confermato per questa stampante. Restano modificabili e vengono conservati dopo la chiusura dell'app e gli aggiornamenti.

Con **Applica dimensioni allo ZPL** attivo, l'app imposta larghezza e altezza nei comandi ZPL di ogni nuova etichetta. A 203 dpi, 100 × 150 mm corrispondono a 800 × 1200 punti Zebra. Premi **Salva e avvia** dopo le modifiche. I lavori già accodati mantengono i valori con cui sono stati ricevuti.

## Correzione del taglio a destra con privacy nella posizione originale (1.3.2)

Il file operativo fornito contiene riquadri che arrivano al punto 808, oltre i 800 punti disponibili sui 100 mm. È diverso dalla demo: contiene testi, barcode e Data Matrix nativi ZPL, oltre a un piccolo logo.

Per provare la correzione:

1. Mantieni **100 × 150 mm** e **203 dpi**.
2. Lascia attivo **Applica dimensioni allo ZPL** e attiva **Adatta il contenuto all'etichetta**.
3. Imposta **Margine di sicurezza: 2 mm** e premi **Salva e avvia**.
4. Ristampa una singola etichetta operativa dal sito GLS, usando lo stesso comando che presentava il taglio.
5. Controlla bordo destro, data, indirizzo e leggibilità del codice a barre e del Data Matrix con il lettore usato per le spedizioni.

Con il campione acquisito l'adattamento è orizzontale: non serve ridurre l'altezza del layout. I riquadri vengono fatti rientrare fino al punto 784, lasciando margini sul supporto da 800 punti. Testi, posizioni e logo vengono adattati; i campi con i dati restano invariati. I barcode nativi sono generati dalla Zebra con moduli interi. Nella 1.3.2 il Data Matrix del campione mantiene i moduli originali da 4 punti: la piccola riduzione del layout non lo riduce più a 3 punti. La dicitura privacy GLS riconosciuta resta nella sua posizione nel modello, sulla stessa riga prima del codice. Viene ridimensionata con un font scalabile per lasciare spazio libero prima del Data Matrix, senza spostamenti o ritorni a capo. Il testo completo e i dati dei barcode restano invariati. La lettura reale deve essere verificata prima dell'uso operativo.

L'aggiornamento conserva le impostazioni esistenti: se **Adatta il contenuto all'etichetta** era disattivato, occorre attivarlo e premere **Salva e avvia**.

Per la demo bitmap l'intera immagine viene invece ridotta mantenendo le proporzioni. L'etichetta di prova interna dell'app misura il supporto fisico e non passa per questo adattamento: per verificare il problema risolto occorre ristampare l'etichetta operativa.

Se il portale invia un formato ZPL non gestito dall'adattamento, il lavoro viene fermato con un messaggio. Disattiva **Adatta il contenuto all'etichetta** per tornare al comportamento 1.2.1. Per inviare integralmente lo ZPL originale, disattiva **Applica dimensioni allo ZPL**.

Il margine è modificabile. L'app non misura fisicamente il rotolo né esegue la calibrazione. Se cambi rotolo, carica il supporto corrispondente e calibra i sensori della Zebra. Su etichette con spazio o tacca, l'avanzamento dipende anche dalla calibrazione.

**Stampa un'etichetta di prova** usa le misure salvate e disegna un bordo a circa 2 mm dai margini, oltre a misure e codice a barre. Verifica il risultato e la scansione del codice prima dell'uso operativo. Un formato molto piccolo può non contenere tutti gli elementi della prova.

Per mantenere integralmente il formato inviato da GLS, disattiva **Applica dimensioni allo ZPL** e salva. Questa opzione è utile anche se il portale invia uno ZPL con sintassi particolare non gestita dal formato personalizzato: l'app segnala il problema prima di inviare il lavoro. I file EPL mantengono i propri comandi di formato.

Le distinte restano A4: queste misure riguardano soltanto la Zebra.

Se il sito richiede un driver Windows, ricontrolla di aver scelto **Usa LAN** e di aver aperto GLS con il pulsante dell'app. Il browser integrato non richiede l'installazione di certificati locali.

La sezione **Attività di stampa** mostra i lavori ricevuti. Se un invio non riesce, controlla prima cosa ha ricevuto la Zebra, poi ripeti manualmente se necessario.

La sezione **Diagnosi stampa** e i relativi comandi di acquisizione/esportazione sono stati rimossi.

## Distinte di spedizione A4

Usa **Apri GLS nell'app** per etichette e distinte nella stessa sessione.

1. Attendi la ricerca automatica delle stampanti di rete, oppure premi **Mostra impostazioni → Stampanti per le distinte A4 → Aggiorna stampanti di rete**. La ricerca dura 8 secondi.
2. Riapri la **Configurazione Distinta spedizioni** in GLS per ricaricare l'elenco. Sono mostrati l'alias Zebra e i nomi effettivamente annunciati dai dispositivi via DNS-SD. Non viene aggiunto alcun modello o produttore fisso.
3. Per la distinta scegli il nome della stampante desiderata, se rilevato, oppure **Scegli stampante A4…**. Questa voce è un'azione per aprire la scelta Android, non un modello di stampante.
4. Genera la distinta PDF con il comando GLS. Una singola richiesta PDF apre il pannello di stampa Android; per più documenti usa **⋮ → Documenti A4 ricevuti** e confermali separatamente. Il percorso GLS **Stampa in PDF** resta disponibile.
5. Nel pannello Android scegli la stampante fisica disponibile e verifica **A4**, copie e orientamento. Se compare il dialogo del documento nell'app, premi **Scegli stampante…**.
6. Al termine torna al sito nell'app: non occorre un secondo accesso.

La scelta finale avviene sempre nel pannello Android, anche quando in GLS hai selezionato un nome rilevato. L'app non può preselezionare quel dispositivo nel pannello di sistema. Il PDF originale viene passato al servizio Android senza modificarlo e senza inviarlo alla Zebra.

La ricerca DNS-SD trova i dispositivi che annunciano i servizi IPP, IPPS o printer sulla rete raggiungibile dal tablet. Non è l'elenco completo dei servizi di stampa Android e non verifica disponibilità fisica o capacità A4. Alcuni dispositivi, reti con isolamento o stampanti aggiunte manualmente/USB possono non apparire in GLS: usa **Scegli stampante A4…**, poi il selettore Android. Non vengono richiesti indirizzi IP per le stampanti A4.

Se il dispositivo manca anche **nel pannello Android**, apri **Mostra impostazioni → Stampanti per le distinte A4 → Impostazioni stampa Android** e verifica che il relativo servizio sia installato/attivo e che il tablet raggiunga la stampante. Sostituire la stampante non richiede modifiche al codice dell'app.

I nomi rilevati sono mantenuti solo in memoria e aggiornati a ogni ricerca. Se GLS conserva la vecchia scelta della versione 1.4.0, riseleziona la destinazione: il precedente nome fisso non viene più proposto. Le rotte termiche accettano soltanto l'alias o l'host della Zebra configurata, oltre alle richieste legacy prive di nome.

Nel menu **⋮** trovi **Documenti A4 ricevuti** per riaprire i PDF in cache e **Condividi**. Android può cancellare la cache: in quel caso rigenera la distinta dal sito. **Stampa pagina visualizzata…** stampa solo la pagina web attuale e non genera la distinta PDF. Il percorso nativo A4 richiede il browser integrato; il listener esterno `/PrintPdf` rimane non supportato.

## Browser da usare

Il percorso consigliato per etichette e distinte insieme è **il browser integrato**. Il browser esterno resta una funzione avanzata per la compatibilità WLCS: richiede verifiche del certificato locale e della raggiungibilità del servizio dal browser, e non è necessario per le distinte A4.

## Verifica sul tablet

Questa versione include test automatici del trasferimento PDF senza modifica dei byte e dell'annullamento. Non è ancora stata verificata una distinta reale generata da GLS né una stampa fisica su una stampante A4. Prima dell'uso operativo prova una distinta e un'etichetta nello stesso accesso dal Lenovo. Se il PDF non compare, annota quale comando GLS è stato usato e l'eventuale messaggio del sito, senza cambiare la configurazione della Zebra.
