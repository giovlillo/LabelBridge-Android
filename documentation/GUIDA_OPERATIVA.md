# LabelBridge — guida operativa e browser esterno

Autore: **Giovanni Lillo**.

Versione descritta: **1.5.0**. Revisione: **11 dicembre 2026**.

## Configurazione consigliata

Il browser integrato è il percorso attualmente preferibile per usare etichette Zebra e distinte A4 nella stessa sessione GLS. Nel test riferito dall'utente continua a stampare anche quando il browser esterno non produce etichette.

1. Installa l'APK 1.5.0 sopra la versione precedente, senza disinstallare.
2. Apri **Mostra impostazioni** e imposta IP della Zebra e porta, normalmente 9100. I pulsanti GLS sono ora in cima; usano la configurazione salvata e non salvano modifiche accidentali dei campi.
3. Imposta **100 × 150 mm**, **203 dpi**, **margine 2 mm**.
4. Attiva **Applica dimensioni allo ZPL** e **Adatta il contenuto all'etichetta**. L'aggiornamento conserva le opzioni già salvate: verifica il loro stato.
5. Premi **Salva e avvia** e attendi lo stato.
6. Esegui **Verifica collegamento LAN** e una prova se la configurazione è cambiata.
7. Apri GLS nell'app; per le etichette scegli nel portale **Etichettatrici ZPL → Usa LAN** e conferma il dispositivo.

La stampante riconosciuta nel portale corrisponde all'alias fornito da LabelBridge: questo non sostituisce la verifica della connessione LAN. Non serve installare un driver Zebra per il percorso ZPL/LAN dell'app.

## Etichette e distinte

Per le etichette usa il normale comando GLS. La privacy resta nella riga prevista dal modello e viene ridotta per liberare lo spazio prima del Data Matrix. Controlla una stampa reale e leggi entrambi i codici con il lettore usato per le spedizioni.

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

Il pulsante **Esci** nella barra del browser chiude direttamente l'interfaccia senza percorrere la cronologia. Il servizio rimane attivo. I comandi Android hanno uno sfondo scuro con icone chiare.

Nel menu **⋮ → Documenti A4 ricevuti** puoi riaprire i documenti disponibili in cache. **Stampa pagina visualizzata…** stampa la pagina web corrente: non genera la distinta GLS. Per recuperare un PDF cancellato dalla cache, rigeneralo dal sito.

## Cosa è stato osservato sul browser esterno

L'utente riferisce che inizialmente la stampa funziona; in seguito il sito conclude la procedura senza errori visibili ma non esce nulla dalla Zebra. Dal browser integrato, nello stesso contesto riferito, la stampa funziona. Non è stato controllato se comparissero nuovi lavori nell'app al momento del mancato invio. Browser/versione, messaggi locali e condizioni di standby non sono disponibili.

Questo indirizza l'indagine al percorso esterno, ma **non consente di stabilire la causa**. Non è dimostrato un problema di driver o della stampante. Non è dimostrato neppure che il comando non sia arrivato all'app: serve osservare Attività di stampa durante il problema.

## Quando succede di nuovo: controlli in ordine

1. Prima di riprovare, controlla se è già uscita qualche etichetta, per evitare duplicati.
2. Apri LabelBridge e leggi **stato del servizio** e **Attività di stampa**. Annota l'orario del tentativo e l'eventuale identificativo del nuovo lavoro; non occorrono dati dei destinatari.
3. Confronta il risultato con la tabella seguente.
4. Per ripristinare il collegamento esterno, premi **Salva e avvia**, attendi **Pronto · HTTP … / HTTPS …**, poi torna al sito e ricarica la pagina. La prima pagina può aver verificato il servizio prima che fosse pronto.
5. Se la produzione deve proseguire, usa il browser integrato, verificando prima eventuali lavori già in coda o etichette già stampate. Le sessioni di accesso dei due browser sono distinte: può essere necessario accedere nuovamente al sito.

| Cosa compare nell'app | Interpretazione e passo successivo |
| --- | --- |
| Nessun nuovo lavoro | Non risulta un'accettazione nella coda: verificare sito, chiamata locale, listener, autorizzazione del browser o rifiuto prima dell'accodamento |
| In coda, senza seguito | Verificare lavori precedenti e stato del servizio; non inviare ripetutamente la stessa spedizione |
| Invio non riuscito | Verificare collegamento LAN e stato della Zebra; controllare se l'etichetta è già uscita prima del reinvio |
| Inviato alla Zebra | I byte sono stati scritti; controllare stampante, supporto, linguaggio e lavoro effettivo. Non è una conferma fisica |
| Servizio arrestato | Avviare da LabelBridge e attendere lo stato prima di ricaricare GLS |
| Portale integrato pronto con errore HTTP o HTTPS | Il canale interno può funzionare mentre il listener esterno indicato non è disponibile; annotare l'errore e la porta |

La notifica LabelBridge attivo, da sola, non certifica che entrambi i listener siano partiti correttamente. Gli eventi sono mantenuti in memoria e possono essere persi quando il processo termina: annotali al momento del problema.

## Controlli specifici del browser esterno

### Disponibilità HTTP locale

Con il servizio avviato, apri nello **stesso browser esterno del tablet**:

```text
http://127.0.0.1:1412/GetInfo
```

Se hai cambiato la porta HTTP usa quella salvata. Una risposta JSON con WLCS indica che il listener HTTP risponde alla navigazione diretta. Il valore 1.5.0 identifica il protocollo emulato, non la versione dell'app.

Questa prova non stampa nulla e **non prova** che il sito possa effettuare la richiesta cross-origin, che HTTPS funzioni o che una richiesta stampa venga accettata. Se non risponde, riavvia il servizio dall'app e ricontrolla lo stato; non è necessario modificare la Zebra.

### HTTPS e certificato

Se il portale usa HTTPS locale, va verificata separatamente la raggiungibilità di `https://127.0.0.1:1443/GetInfo`, usando la porta effettiva. Se il browser mostra un errore di fiducia del certificato, annotalo: la risposta HTTP sulla 1412 non risolve quel problema. Non usare l'esclusione indiscriminata dei controlli TLS come configurazione operativa.

L'app non installa automaticamente la CA nel tablet. Il certificato locale dura circa cinque anni dalla generazione, non viene rinnovato automaticamente e non viene rigenerato a ogni stampa. Per un'installazione appena creata non ci sono elementi per attribuire il guasto riferito alla sua scadenza. Un orologio errato del tablet o un'identità cambiata sono verifiche diverse dalla normale scadenza.

### Autorizzazione alle destinazioni locali

Nelle versioni del browser che la prevedono, verifica l'autorizzazione del sito GLS per l'accesso alla rete locale o al dispositivo locale. Il nome del controllo dipende dal browser/versione. Questa autorizzazione è distinta dal certificato HTTPS e dal riconoscimento della stampante nel portale. [Riferimento ufficiale Chrome](https://developer.chrome.com/blog/local-network-access).

Non è possibile indicare quale controllo sia intervenuto nel caso segnalato senza conoscere il browser e osservare il tentativo fallito. Non modificare opzioni sperimentali del browser per tentativi.

### Servizio, standby e rete

Se il problema si presenta dopo il blocco dello schermo, una lunga inattività o una chiusura dell'app, annota questa sequenza e controlla lo stato di LabelBridge. Android può differire attività di rete/CPU durante Doze; ciò è un'ipotesi da verificare nelle relative condizioni, non una spiegazione accertata di un guasto mentre il browser è in uso. [Documentazione Android](https://developer.android.com/training/monitoring-device-state/doze-standby).

La versione attuale non ha un ripristino periodico dei listener o un avvio automatico al riavvio del tablet. Apri LabelBridge e avvia il servizio prima del lavoro dal browser esterno. Se usi il pulsante esterno dell'app, attendere prima lo stato Pronto rende la prova più controllata.

## Prova comparativa breve

Usa inizialmente un comando di prova del portale, se disponibile, per non duplicare spedizioni operative. A ogni tentativo verifica l'etichetta e il nuovo evento nell'app.

| Passaggio | Browser | Condizione da annotare |
| --- | --- | --- |
| 1 | Integrato | App avviata e Zebra raggiungibile |
| 2 | Esterno | Stessa rete, servizio già Pronto, nome/versione browser |
| 3 | Esterno | Dopo l'intervallo o la sequenza che ha provocato il blocco |
| 4 | Integrato | Confronto dopo il mancato invio esterno, controllando prima la coda |

Per l'assistenza sono sufficienti: versione LabelBridge, browser/versione, Android, orario, eventuale standby o cambio rete, stato dei listener e nuove righe di Attività di stampa. Non occorre reintrodurre la sezione Diagnosi stampa, che rimane rimossa.

## Manutenzione ordinaria

Conserva un IP stabile o una prenotazione DHCP per la Zebra se disponibili nella rete. Caricamento e calibrazione del supporto si eseguono sulla stampante; l'app non li automatizza. Aggiorna senza disinstallare per mantenere impostazioni e identità locali.

L'app non ha ancora una funzione di rinnovo TLS. Per l'eventuale uso HTTPS da browser esterno andrà pianificata una versione con rinnovo prima della scadenza. Il browser integrato non richiede quell'installazione di certificato e resta il percorso più semplice per etichette e distinte insieme.
