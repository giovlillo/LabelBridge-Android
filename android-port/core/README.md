# Modulo core di LabelBridge

Autore del progetto: **Giovanni Lillo**.

Il modulo Java contiene il contratto delle API WLCS usate da LabelBridge, i listener HTTP locali, la validazione delle origini, la gestione dei file privati, il formato delle etichette, l'adattamento ZPL e il trasporto TCP.

Non dipende dall'interfaccia Android. Il modulo `app` fornisce la configurazione, il ciclo di vita, la coda e il collegamento al portale GLS.

## Verifica

Dalla cartella `android-port`:

```bash
./gradlew :core:test
```

Su Windows utilizzare `gradlew.bat`. I test ordinari usano dati sintetici e connessioni di loopback; non inviano lavori alle stampanti operative.

I confronti storici con il metodo di trasporto originale sono stati eseguiti durante l'analisi locale. Il programma Windows e gli strumenti che ne richiedono il binario rimangono separati dalla distribuzione del progetto Android.

Il comportamento corrente e i limiti sono descritti nel [manuale tecnico](../../documentation/MANUALE_TECNICO.md).
