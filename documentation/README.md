# Documentazione LabelBridge

Autore: **Giovanni Lillo**.

Revisione documentale: **11 dicembre 2026**. Versione applicativa descritta: **1.5.0**, versionCode **9**.

| Documento | Contenuto | Destinatari |
| --- | --- | --- |
| [Manuale tecnico](MANUALE_TECNICO.md) | Lavoro di analisi, architettura, protocollo, stampa, certificati, dati, compilazione e verifiche | Sviluppatori e manutentori |
| [Changelog](CHANGELOG.md) | Tutte le release distribuite, dalla 1.0.0 alla 1.5.0, con modifiche e limiti storici | Referenti e manutentori |
| [Guida operativa e browser esterno](GUIDA_OPERATIVA.md) | Configurazione, uso quotidiano, gestione dei mancati invii e prova comparativa | Operatori e assistenza |
| [Registro degli artefatti](STORICO_RELEASE.json) | Hash dei pacchetti effettivamente presenti, versionCode e differenze tra archivi sorgenti | Verifica della distribuzione |
| [Edizione consultabile dal browser](LabelBridge-documentazione.html) | I documenti raccolti in una pagina HTML autonoma, leggibile offline e stampabile | Tutti |

I documenti descrivono il codice e gli archivi disponibili nel progetto. La cronologia delle versioni è stata confrontata con i nove ZIP sorgenti pubblicati. Dove mancano date di rilascio formalmente registrate si usa l'ordine delle versioni, senza attribuire date ricavate dagli orari dei file.

## Stato del collaudo

L'utente ha confermato accesso GLS, riconoscimento della stampante e stampa fisica di etichette. Ha inoltre confermato che il ridimensionamento corregge il taglio e segnalato la successiva riduzione eccessiva del Data Matrix. La 1.3.2 corregge il ridimensionamento del codice e mantiene la privacy nella posizione del modello originale, riducendone il testo.

La 1.5.0 elimina il produttore fisso dalle azioni A4 e dall'elenco GLS: cerca i nomi realmente annunciati dalle stampanti di rete e mantiene **Scegli stampante A4…** per accedere alla scelta Android. Android non permette di importare l'intero elenco degli altri servizi nel portale o di preselezionare la stampante nel pannello di sistema; l'operatore conferma sempre dispositivo e A4 nel pannello Android. La ricerca di rete non certifica la capacità A4. Il percorso nativo PDF riguarda il browser integrato. Sono conservati i miglioramenti operatore, uscita e contrasto della 1.4.0. Rilevamento sulla LAN e distinta reale richiedono conferma sul tablet; i risultati automatici sono nel registro di verifica del pacchetto.

Il 20 ottobre 2026 è stato segnalato un comportamento intermittente dal browser esterno: inizialmente stampa, poi il sito non mostra errori ma la Zebra non produce etichette; dal browser integrato la stampa funziona. Non è stato controllato se, durante il mancato invio, comparissero lavori in Attività di stampa. Browser/versione e condizioni temporali del blocco non sono disponibili. **Causa non accertata; nessuna correzione del browser esterno viene dichiarata in questa revisione.**

Il problema intermittente del browser esterno resta da accertare: la 1.5.0 non viene presentata come sua correzione. La sezione Diagnosi stampa rimane rimossa.

## Consegna

La copia pronta per la consultazione è in `dist/Documentazione-LabelBridge-1.5.0/`; il pacchetto completo è `dist/LabelBridge-1.5.0-documentazione.zip`. Il codice e l'APK sono distribuiti separatamente. Il pacchetto documentale non contiene credenziali, chiavi private, foto o ZPL delle spedizioni.
